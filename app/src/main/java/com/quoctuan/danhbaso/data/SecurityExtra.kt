package com.quoctuan.danhbaso.data

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/** Một app được nhắc tới trong cảnh báo (bấm vào để mở trang Cài đặt của app đó). */
data class SecApp(val pkg: String, val label: String)

/**
 * Các kiểm tra bảo mật thêm (v1.4.7). Tách riêng khỏi SecurityCheck.kt vì file đó có mã con dấu của bạn.
 *
 * Luồng dữ liệu: [run] gọi SecurityCheck.run (4 mục cũ) rồi nối thêm 4 mục mới ở đây.
 * Danh sách app của từng mục được giữ trong [appsFor] để màn hình vẽ thành nút bấm.
 * Mọi thứ chạy trên máy, KHÔNG dùng mạng. App chỉ phát hiện và mở đúng trang Cài đặt;
 * Android không cho app này tự tắt quyền của app khác.
 */
object SecurityExtra {

    /** Mã mục → các app liên quan (để vẽ nút). */
    private val apps = HashMap<String, List<SecApp>>()

    fun appsFor(id: String): List<SecApp> = apps[id].orEmpty()

    /** Kiểm tra đầy đủ: 4 mục cũ + 4 mục mới. */
    fun run(ctx: Context): SecReport {
        val base = SecurityCheck.run(ctx)
        val extra = runCatching { extra(ctx) }.getOrDefault(emptyList())
        return base.copy(items = base.items + extra)
    }

    /** App mặc định được tin (không cảnh báo). */
    private val TRUSTED_INSTALLERS = setOf(
        "com.android.vending",                     // CH Play
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
    )

    private fun extra(ctx: Context): List<SecItem> {
        apps.clear()
        val pm = ctx.packageManager
        val items = ArrayList<SecItem>()
        val launchable = launchableApps(ctx)

        // 1) App (không phải của hệ thống) đang được đọc danh bạ
        val readers = launchable.filter { (pkg, info) ->
            !isSystem(info) && pm.checkPermission(Manifest.permission.READ_CONTACTS, pkg) == PackageManager.PERMISSION_GRANTED
        }.map { SecApp(it.first, label(pm, it.second)) }.sortedBy { it.label.lowercase() }
        items += if (readers.isEmpty()) SecItem("contacts", SecLevel.OK, "Không có app lạ đọc danh bạ", "")
        else {
            val id = "contacts:" + readers.joinToString(",") { it.pkg }.hashCode()
            apps[id] = readers
            SecItem(
                id, SecLevel.WARN, "${readers.size} app đang được đọc danh bạ",
                "Các app này tự đọc danh bạ của máy, không qua Danh bạ số. App nào không cần thì bấm vào để tắt quyền Danh bạ."
            )
        }

        // 2) App được vẽ đè lên màn hình (hiển thị trên ứng dụng khác)
        val overlays = launchable.filter { (pkg, info) ->
            !isSystem(info) && requests(pm, pkg, Manifest.permission.SYSTEM_ALERT_WINDOW) &&
                opAllowed(ctx, AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, info.uid, pkg)
        }.map { SecApp(it.first, label(pm, it.second)) }.sortedBy { it.label.lowercase() }
        items += if (overlays.isEmpty()) SecItem("overlay", SecLevel.OK, "Không có app vẽ đè lên màn hình", "")
        else {
            val id = "overlay:" + overlays.joinToString(",") { it.pkg }.hashCode()
            apps[id] = overlays
            SecItem(
                id, SecLevel.WARN, "${overlays.size} app được vẽ đè lên màn hình",
                "App lạ có thể phủ lớp trong suốt để lừa bấm nhầm. Danh bạ số đã tự ẩn lớp phủ khi đang mở."
            )
        }

        // 3) Gỡ lỗi USB
        val adb = runCatching { Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1 }.getOrDefault(false)
        items += if (adb) SecItem(
            "adb", SecLevel.WARN, "Đang bật Gỡ lỗi USB",
            "Cắm cáp vào máy tính lạ có thể chép dữ liệu ra. Không lập trình thì nên tắt Tùy chọn nhà phát triển.",
            Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        ) else SecItem("adb", SecLevel.OK, "Gỡ lỗi USB đang tắt", "")

        // 4) App được phép cài ứng dụng ngoài CH Play
        val installers = launchable.filter { (pkg, info) ->
            pkg !in TRUSTED_INSTALLERS && requests(pm, pkg, Manifest.permission.REQUEST_INSTALL_PACKAGES) &&
                opAllowed(ctx, "android:request_install_packages", info.uid, pkg)
        }.map { SecApp(it.first, label(pm, it.second)) }.sortedBy { it.label.lowercase() }
        val samsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true) && Build.VERSION.SDK_INT >= 34
        items += if (installers.isEmpty()) SecItem("install", SecLevel.OK, "Không app nào được cài ứng dụng lạ", "")
        else {
            val id = "install:" + installers.joinToString(",") { it.pkg }.hashCode()
            apps[id] = installers
            SecItem(
                id, SecLevel.WARN, "${installers.size} app được cài ứng dụng lạ",
                "Kẻ gian hay gửi file .apk qua tin nhắn để lừa cài app giả. Không cần cài thêm app thì nên tắt." +
                    if (samsung) " Máy Samsung: nên bật Trình chặn tự động (Cài đặt → Bảo mật và quyền riêng tư)." else "",
                if (samsung) Settings.ACTION_SECURITY_SETTINGS else null
            )
        }
        return items
    }

    /** Các app có biểu tượng trên màn hình (cần <queries> trong AndroidManifest để thấy được). */
    private fun launchableApps(ctx: Context): List<Pair<String, ApplicationInfo>> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val list = pm.queryIntentActivities(intent, 0)
        return list.mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != ctx.packageName }
            .map { it.packageName to it }
    }

    private fun isSystem(info: ApplicationInfo) =
        info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

    private fun label(pm: PackageManager, info: ApplicationInfo): String =
        runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)

    /** App có khai báo xin quyền [perm] trong AndroidManifest của nó không. */
    private fun requests(pm: PackageManager, pkg: String, perm: String): Boolean = runCatching {
        @Suppress("DEPRECATION")
        val info = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        info.requestedPermissions?.contains(perm) == true
    }.getOrDefault(false)

    /** Quyền đặc biệt (AppOps) của app khác đang được bật không. */
    private fun opAllowed(ctx: Context, op: String, uid: Int, pkg: String): Boolean = runCatching {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        modeOf(ops, op, uid, pkg) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun modeOf(ops: AppOpsManager, op: String, uid: Int, pkg: String): Int =
        if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(op, uid, pkg) else ops.checkOpNoThrow(op, uid, pkg)

    /** Màn Cài đặt để tắt quyền của một app, tùy loại cảnh báo. */
    fun settingsIntent(itemId: String, pkg: String): Intent {
        val uri = android.net.Uri.fromParts("package", pkg, null)
        return when {
            itemId.startsWith("overlay:") -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri)
            itemId.startsWith("install:") -> Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
