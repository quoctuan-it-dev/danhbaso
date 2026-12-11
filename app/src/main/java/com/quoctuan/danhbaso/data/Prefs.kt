package com.quoctuan.danhbaso.data

import android.content.Context
import androidx.core.content.edit

/** Cài đặt nhỏ của app (không chứa mật khẩu hay danh bạ). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Tài khoản Gmail đang chọn ở vòng tròn góc trên. */
    var account: String?
        get() = sp.getString("account", null)
        set(v) = sp.edit { putString("account", v) }

    /** Thời điểm sao lưu gần nhất (mili giây), 0 = chưa sao lưu. */
    var lastBackup: Long
        get() = sp.getLong("last_backup", 0L)
        set(v) = sp.edit { putLong("last_backup", v) }

    /** Cỡ bàn phím: 0 = Nhỏ, 1 = Vừa, 2 = Lớn. */
    var keypadSize: Int
        get() = sp.getInt("keypad_size", 1)
        set(v) = sp.edit { putInt("keypad_size", v) }

    /** Bộ màu giao diện: 0 Navy biển, 1 Xanh lá rừng, 2 Xanh ngọc, 3 Than chì. */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit { putInt("theme", v) }

    /** Các cảnh báo bảo mật người dùng chọn "Không hỏi lại". */
    var ignoredSecurity: Set<String>
        get() = sp.getStringSet("sec_ignored", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit { putStringSet("sec_ignored", v) }

    /** Các nhóm ở "Dọn danh bạ trùng" người dùng đã bấm "Không trùng, bỏ qua". */
    var ignoredDupes: Set<String>
        get() = sp.getStringSet("dup_ignored", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit { putStringSet("dup_ignored", v) }

    /** Sáng / Tối: 0 Tự động theo điện thoại, 1 Luôn sáng, 2 Luôn tối. */
    var darkMode: Int
        get() = sp.getInt("dark_mode", 0)
        set(v) = sp.edit { putInt("dark_mode", v) }

    /** Cỡ chữ toàn app: 0 Nhỏ, 1 Vừa, 2 Lớn, 3 Rất lớn. */
    var fontSize: Int
        get() = sp.getInt("font_size", 1)
        set(v) = sp.edit { putInt("font_size", v) }

    var lastBackupName: String?
        get() = sp.getString("last_backup_name", null)
        set(v) = sp.edit { putString("last_backup_name", v) }

    /** Cỡ hiển thị trong app: 0 Tự động, 1 Nhỏ hơn, 2 Nhỏ, 3 Vừa (như máy), 4 Lớn. */
    var displayScale: Int
        get() = sp.getInt("display_scale", 0)
        set(v) = sp.edit { putInt("display_scale", v) }

    /** Tên hiển thị trong Danh bạ: false = theo Gmail (có dấu), true = theo SIM. */
    var nameFromSim: Boolean
        get() = sp.getBoolean("name_from_sim", false)
        set(v) = sp.edit { putBoolean("name_from_sim", v) }

    /** Ô tìm kiếm dùng bàn phím của app (true) hay của điện thoại (false). */
    var kbSearchApp: Boolean
        get() = sp.getBoolean("kb_search_app", true)
        set(v) = sp.edit { putBoolean("kb_search_app", v) }

    /** Ô lưu số (Thêm số, Sửa liên hệ) dùng bàn phím của app (true) hay của điện thoại (false). */
    var kbSaveApp: Boolean
        get() = sp.getBoolean("kb_save_app", true)
        set(v) = sp.edit { putBoolean("kb_save_app", v) }

    /** Cỡ bàn phím của app: 0 = nhỏ nhất … 1 = to nhất. */
    var kbScale: Float
        get() = sp.getFloat("kb_scale", 0.45f)
        set(v) = sp.edit { putFloat("kb_scale", v) }

    /** Kiểu bàn phím app: 0 = Như điện thoại, 1 = Chữ to. */
    var kbLayout: Int
        get() = sp.getInt("kb_layout", 0)
        set(v) = sp.edit { putInt("kb_layout", v) }

    /** Màu phím: 0 = Viền xanh, 1 = Trắng xám, 2 = Phím đậm. */
    var kbColor: Int
        get() = sp.getInt("kb_color", 0)
        set(v) = sp.edit { putInt("kb_color", v) }
}
