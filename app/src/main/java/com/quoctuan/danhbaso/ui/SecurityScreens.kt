package com.quoctuan.danhbaso.ui

import android.content.Intent
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.GppBad as GppBadOutlined
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MobileFriendly
import androidx.compose.material.icons.outlined.PhonelinkErase
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.quoctuan.danhbaso.R
import com.quoctuan.danhbaso.data.AppData
import com.quoctuan.danhbaso.data.SecItem
import com.quoctuan.danhbaso.data.SecLevel
import com.quoctuan.danhbaso.data.SecReport
import com.quoctuan.danhbaso.data.SecurityExtra
import com.quoctuan.danhbaso.util.Actions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SAFE_GREEN = Color(0xFF3DDC84)

/**
 * Cổng kiểm tra bảo mật khi mở app.
 * 🟢 an toàn → tự vào app · 🟡 có rủi ro → cảnh báo, vẫn cho vào · 🔴 app bị sửa → chặn, chỉ gọi khẩn cấp.
 */
@Composable
fun SecurityGate(data: AppData, onPass: () -> Unit) {
    val ctxApp = LocalContext.current.applicationContext
    var report by remember { mutableStateOf<SecReport?>(null) }
    var safeShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val started = System.currentTimeMillis()
        val r = withContext(Dispatchers.IO) { SecurityExtra.run(ctxApp) }
        val wait = 600 - (System.currentTimeMillis() - started)
        if (wait > 0) delay(wait.milliseconds)
        report = r
        val ignored = data.prefs.ignoredSecurity
        if (r.danger.isEmpty() && r.warnings.none { it.id !in ignored }) {
            safeShown = true
            delay(900.milliseconds)
            onPass()
        }
    }
    val r = report
    when {
        r == null -> CheckingScreen()
        r.danger.isNotEmpty() -> BlockedScreen(r.danger)
        safeShown -> SafeScreen(r)
        else -> WarningScreen(
            items = r.warnings.filter { it.id !in data.prefs.ignoredSecurity },
            onContinue = { ignoreIds ->
                if (ignoreIds.isNotEmpty()) data.prefs.ignoredSecurity += ignoreIds
                onPass()
            }
        )
    }
}

/** Logo app (nền + hình), bo góc. */
@Composable
private fun AppLogo(size: Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.26f))) {
        val m = Modifier.requiredSize(size * 1.5f)
        Image(painterResource(R.drawable.ic_launcher_background), null, m.align(Alignment.Center))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, m.align(Alignment.Center))
    }
}

/** Logo + vòng sáng xoay (màu [a] → [b]). */
@Composable
private fun GlowLogo(a: Color, b: Color, spin: Boolean, badge: (@Composable () -> Unit)? = null) {
    val t = rememberInfiniteTransition(label = "ring")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "a")
    val pulse by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "p")
    Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
        // 2 vòng lan tỏa mờ
        Box(Modifier.size(206.dp).clip(CircleShape).border(2.dp, a.copy(alpha = 0.18f * pulse), CircleShape))
        Box(Modifier.size(182.dp).clip(CircleShape).border(2.dp, a.copy(alpha = 0.35f * pulse), CircleShape))
        // Vòng sáng chuyển màu (xoay khi đang kiểm tra)
        Box(
            Modifier.size(162.dp).glow(CircleShape, 22.dp, a).rotate(if (spin) angle else 0f).clip(CircleShape)
                .background(Brush.sweepGradient(listOf(a, b, a.copy(alpha = 0.4f), a)))
        )
        Box(Modifier.size(148.dp).clip(CircleShape).background(Brush.radialGradient(listOf(C.BgTop, C.Bg))))
        AppLogo(96.dp)
        if (badge != null) Box(Modifier.size(162.dp), contentAlignment = Alignment.BottomEnd) { badge() }
    }
}

@Composable
private fun CheckingScreen() {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlowLogo(C.AccentA, C.AccentB, spin = true)
        Spacer(Modifier.height(24.dp))
        Text("Danh bạ số", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Đang kiểm tra bảo mật…", color = C.Sub2, fontSize = 16.sp)
    }
}

@Composable
private fun SafeScreen(r: SecReport) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlowLogo(SAFE_GREEN, C.AccentA, spin = false) {
            Box(
                Modifier.offset(6.dp, 6.dp).size(54.dp).glow(CircleShape, 14.dp, SAFE_GREEN).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF6EF2B4), Color(0xFF1FAF78))))
                    .border(4.dp, C.Bg, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(26.dp))
        Text("Thiết bị an toàn", color = SAFE_GREEN, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Đang vào Danh bạ số…", color = C.Sub2, fontSize = 15.sp)
        Spacer(Modifier.height(18.dp))
        // Các mục đạt: lưới 2×2, ô bằng nhau
        val okItems = r.items.filter { it.level == SecLevel.OK }
        okItems.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { i -> SafeTile(i, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Ô nhỏ trong lưới màn "Thiết bị an toàn". */
@Composable
private fun SafeTile(i: SecItem, modifier: Modifier) {
    Row(
        modifier.height(66.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(C.Green.copy(alpha = 0.12f), C.Green.copy(alpha = 0.24f)))),
            contentAlignment = Alignment.Center
        ) { Icon(secIcon(i), null, tint = C.Green, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(shortTitle(i), color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, maxLines = 2, modifier = Modifier.weight(1f))
    }
}

/** Tên ngắn cho ô lưới. */
private fun shortTitle(i: SecItem): String = when {
    i.id == "sig" -> "App chính chủ"
    i.id == "root" -> "Không bị root"
    i.id == "lock" -> "Có khóa màn hình"
    i.id.startsWith("a11y") -> "Không có app lạ"
    else -> i.title
}

@Composable
private fun WarningScreen(items: List<SecItem>, onContinue: (Set<String>) -> Unit) {
    var dontAsk by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("Có ${items.size} điểm cần lưu ý", color = C.Orange, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Bạn vẫn dùng app được, nhưng nên khắc phục để danh bạ an toàn hơn.", color = C.Sub2, fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        SecList(items)
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Vẫn vào app", modifier = Modifier.fillMaxWidth()) {
            onContinue(if (dontAsk) items.map { it.id }.toSet() else emptySet())
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { dontAsk = !dontAsk }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                    .then(if (dontAsk) Modifier.background(C.Green) else Modifier.border(2.dp, C.TickOff, RoundedCornerShape(6.dp))),
                contentAlignment = Alignment.Center
            ) { if (dontAsk) Icon(Icons.Filled.Check, null, tint = C.OnGreen, modifier = Modifier.size(16.dp)) }
            Spacer(Modifier.width(10.dp))
            Text("Không hỏi lại các điểm này nữa", color = C.Sub2, fontSize = 14.sp)
        }
    }
}

@Composable
private fun BlockedScreen(items: List<SecItem>) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        GlowLogo(C.Red, Color(0xFFFF9A6A), spin = false)
        Spacer(Modifier.height(18.dp))
        Text("App không an toàn", color = C.Red, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for (i in items) {
            Text(i.title, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(i.detail, color = C.Sub2, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
        }
        Text("Để bảo vệ danh bạ, app sẽ không mở.", color = C.Sub2, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Text("Gọi khẩn cấp vẫn dùng được:", color = C.Sub2, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((n, label) in listOf("113" to "Công an", "114" to "Cứu hỏa", "115" to "Cấp cứu")) {
                Column(
                    Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).background(C.Red.copy(alpha = 0.15f))
                        .border(2.dp, C.Red, RoundedCornerShape(16.dp))
                        .clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, "tel:$n".toUri())) } }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(n, color = C.Red, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text(label, color = C.Sub2, fontSize = 12.sp)
                }
            }
        }
    }
}

/** Màn ☰ → Kiểm tra bảo mật: xem chi tiết, kiểm tra lại, xem mã con dấu. */
@Composable
fun SecurityScreen(data: AppData, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<SecReport?>(null) }
    // Số mục đã hiện kết quả; đang kiểm tra = còn mục chưa hiện
    var shown by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    var checkedAt by remember { mutableLongStateOf(0L) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun recheck() {
        job?.cancel()
        scanning = true
        shown = 0
        job = scope.launch {
            // Kiểm tra THẬT mỗi lần bấm (không dùng lại kết quả cũ)
            val r = withContext(Dispatchers.IO) { SecurityExtra.run(ctx) }
            report = r
            // Hiện từng mục một: mỗi mục giữ vòng quay một chút để mắt kịp theo dõi
            for (i in r.items.indices) {
                delay(300.milliseconds)
                shown = i + 1
            }
            delay(250.milliseconds)
            checkedAt = System.currentTimeMillis()
            scanning = false
        }
    }
    LaunchedEffect(Unit) { recheck() }
    // Quay lại từ Cài đặt (VD vừa đặt khóa màn hình) → tự kiểm tra lại
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        var away = false
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> away = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> if (away) { away = false; recheck() }
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Kiểm tra bảo mật", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val r = report
            SecHero(r, scanning, shown, checkedAt)
            if (r != null) SecList(r.items, if (scanning) shown else r.items.size)
            PrimaryButton(
                if (scanning) "Đang kiểm tra…" else "Kiểm tra lại",
                modifier = Modifier.fillMaxWidth(), enabled = !scanning
            ) { recheck() }
            if (r != null && !scanning) {
                if (data.prefs.ignoredSecurity.isNotEmpty()) {
                    SecondaryButton("Hỏi lại các cảnh báo đã ẩn", Modifier.fillMaxWidth()) {
                        data.prefs.ignoredSecurity = emptySet()
                        Actions.toast(ctx, "Lần mở app sau sẽ hỏi lại các cảnh báo")
                    }
                }
                // Mã con dấu – dùng để cài kiểm tra "app chính chủ"
                CardBox {
                    Text("Mã con dấu của bản app này", color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(r.signature.ifEmpty { "Không đọc được" }, color = C.Sub2, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(C.Search)
                            .clickable { Actions.copyText(ctx, r.signature, "Đã sao chép mã con dấu") }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ContentCopy, null, tint = C.Blue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sao chép mã", color = C.Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Mã này không phải bí mật. Gửi mã cho người lập trình để bật kiểm tra \"app chính chủ\".", color = C.Sub, fontSize = 12.sp)
                }
                Text(
                    "Lưu ý: đây không phải phần mềm diệt virus. App chỉ phát hiện các dấu hiệu rủi ro phổ biến. Để quét virus hãy dùng Google Play Protect (CH Play → ảnh đại diện → Play Protect).",
                    color = C.Sub, fontSize = 12.sp
                )
            }
        }
    }
}


// ───────── Thẻ tổng quan + danh sách mục kiểm tra (kiểu biểu tượng) ─────────

private fun levelColor(l: SecLevel): Color = when (l) {
    SecLevel.OK -> C.Green
    SecLevel.WARN -> C.Orange
    SecLevel.DANGER -> C.Red
}

/** Biểu tượng riêng cho từng mục, theo id. */
private fun secIcon(i: SecItem): ImageVector {
    val ok = i.level == SecLevel.OK
    return when {
        i.id == "sig" -> if (ok) Icons.Outlined.WorkspacePremium else Icons.Outlined.GppBadOutlined
        i.id == "root" -> if (ok) Icons.Outlined.MobileFriendly else Icons.Outlined.PhonelinkErase
        i.id == "lock" -> if (ok) Icons.Outlined.Lock else Icons.Outlined.LockOpen
        i.id.startsWith("a11y") -> if (ok) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility
        i.id == "adb" -> Icons.Outlined.Usb
        i.id.startsWith("install") -> Icons.Outlined.InstallMobile
        i.id == "debugger" -> Icons.Outlined.BugReport
        i.id.startsWith("patch") -> Icons.Outlined.SystemUpdate
        else -> Icons.Outlined.Shield
    }
}

/** Dòng phụ cho mục đạt (SecurityCheck để trống). */
private fun okSubtitle(i: SecItem): String = when {
    i.id == "sig" -> "Không bị sửa đổi"
    i.id == "root" -> "Hệ thống nguyên bản"
    i.id == "lock" -> "Mật khẩu / vân tay"
    i.id.startsWith("a11y") -> "Không phát hiện app theo dõi"
    else -> ""
}

/** Tên trung tính của mục khi chưa có kết quả (không lộ kết quả trước khi hiện). */
private fun neutralTitle(i: SecItem): String = when {
    i.id == "sig" -> "App chính chủ"
    i.id == "root" -> "Máy có bị root không"
    i.id == "lock" -> "Khóa màn hình"
    i.id.startsWith("a11y") -> "App lạ đọc màn hình"
    i.id == "adb" -> "Gỡ lỗi USB"
    i.id.startsWith("install") -> "App cài ứng dụng lạ"
    i.id == "debugger" -> "Công cụ gỡ lỗi"
    i.id.startsWith("patch") -> "Bản vá bảo mật"
    else -> i.title
}

/** Đang kiểm tra mục này: tìm gì. */
private fun runningSubtitle(i: SecItem): String = when {
    i.id == "sig" -> "Đang so con dấu của app…"
    i.id == "root" -> "Đang tìm dấu vết root…"
    i.id == "lock" -> "Đang hỏi Android về khóa máy…"
    i.id.startsWith("a11y") -> "Đang xem các app có quyền Trợ năng…"
    i.id == "adb" -> "Đang xem Gỡ lỗi USB…"
    i.id.startsWith("install") -> "Đang xem app nào được cài app lạ…"
    else -> "Đang kiểm tra…"
}

private fun clock(t: Long): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(t))

/** Thẻ lớn phía trên. [scanning] = đang kiểm tra, [shown] = số mục đã có kết quả. */
@Composable
private fun SecHero(r: SecReport?, scanning: Boolean, shown: Int, checkedAt: Long) {
    val items = r?.items.orEmpty()
    val total = items.size.coerceAtLeast(1)
    val okCount = items.count { it.level == SecLevel.OK }
    val at = if (checkedAt > 0) " · lúc ${clock(checkedAt)}" else ""
    val blue = listOf(Color(0xFF0E3A6E), Color(0xFF1565C0), Color(0xFF1FB5E8))
    val style = when {
        scanning || r == null -> {
            val cur = items.getOrNull(shown)
            HeroStyle(
                "Đang kiểm tra…",
                if (cur != null) "Mục ${shown + 1}/${items.size} · ${neutralTitle(cur)}" else "Đang chuẩn bị…",
                blue, Color(0xFF7CF5C0), Icons.Filled.GppGood
            )
        }
        r.danger.isNotEmpty() -> HeroStyle(
            "App không an toàn", "$okCount/$total mục đạt$at",
            listOf(Color(0xFF6B1218), Color(0xFFC0303A), Color(0xFFF06A5E)), Color(0xFFFFC2B8), Icons.Filled.GppBad
        )
        r.warnings.isNotEmpty() -> HeroStyle(
            "Cần lưu ý", "$okCount/$total mục đạt$at",
            listOf(Color(0xFF6A3A05), Color(0xFFC76A0A), Color(0xFFF2A33A)), Color(0xFFFFE08A), Icons.Filled.GppMaybe
        )
        else -> HeroStyle(
            "Thiết bị an toàn", "Đã kiểm tra $okCount/$total mục$at",
            blue, Color(0xFF7CF5C0), Icons.Filled.GppGood
        )
    }
    val busy = scanning || r == null
    // Vòng quay khi đang kiểm tra
    val t = rememberInfiniteTransition(label = "scan")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "a")
    // Khiên "nảy" nhẹ khi kiểm tra xong
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(busy) {
        if (!busy) {
            bounce.snapTo(0.8f)
            bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 400f))
        }
    }
    val progress = if (busy) shown.toFloat() / total else okCount.toFloat() / total
    val bar by androidx.compose.animation.core.animateFloatAsState(progress, tween(400), label = "bar")

    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(style.colors))
    ) {
        // vòng trang trí góc phải
        Box(
            Modifier.align(Alignment.TopEnd).offset(40.dp, (-40).dp).size(150.dp)
                .border(2.dp, Color.White.copy(alpha = 0.13f), CircleShape)
        )
        Box(
            Modifier.align(Alignment.TopEnd).offset(62.dp, (-62).dp).size(194.dp)
                .border(18.dp, Color.White.copy(alpha = 0.05f), CircleShape)
        )
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = 0.18f), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                    if (busy) drawArc(style.accent, angle, 90f, false, style = stroke)
                    else drawArc(style.accent, -90f, 360f * okCount / total, false, style = stroke)
                }
                Box(
                    Modifier.size(66.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
                        .clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (busy) Icons.Outlined.Shield else style.icon, null,
                        tint = Color.White, modifier = Modifier.size(38.dp)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(style.title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text(style.sub, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth(0.9f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(bar.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(style.accent))
                }
            }
        }
    }
}

private data class HeroStyle(val title: String, val sub: String, val colors: List<Color>, val accent: Color, val icon: ImageVector)

/** Danh sách mục. [shown] = số mục đầu đã có kết quả; mục kế tiếp đang kiểm tra, còn lại đang chờ. */
@Composable
private fun SecList(items: List<SecItem>, shown: Int = items.size) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.Card).padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        items.forEachIndexed { idx, i ->
            SecRow(i, phase = when { idx < shown -> 0; idx == shown -> 1; else -> 2 })
            if (idx < items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Sub.copy(alpha = 0.12f)))
        }
    }
}

/** [phase]: 0 = có kết quả, 1 = đang kiểm tra, 2 = chờ tới lượt. */
@Composable
private fun SecRow(i: SecItem, phase: Int = 0) {
    val ctx = LocalContext.current
    val done = phase == 0
    val col = if (done) levelColor(i.level) else if (phase == 1) C.Green else C.Sub
    val act = if (done) i.settingsAction else null
    Column(
        Modifier.fillMaxWidth()
            .alpha(if (phase == 2) 0.45f else 1f)
            .then(if (act != null) Modifier.clickable { runCatching { ctx.startActivity(Intent(act)) } } else Modifier)
            .padding(vertical = 12.dp)
    ) {
        // Hàng trên: biểu tượng · tên mục · nhãn Đạt / Lưu ý (thẳng hàng)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(col.copy(alpha = 0.12f), col.copy(alpha = 0.24f)))),
                contentAlignment = Alignment.Center
            ) { Icon(secIcon(if (done) i else i.copy(level = SecLevel.OK)), null, tint = col, modifier = Modifier.size(21.dp)) }
            Spacer(Modifier.width(11.dp))
            val title = when {
                !done -> neutralTitle(i)
                i.id == "sig" && i.level == SecLevel.OK -> "App chính chủ"
                else -> i.title
            }
            Text(title, color = C.Text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.13f)).padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (phase) {
                    1 -> androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(12.dp), color = col, strokeWidth = 2.dp, trackColor = col.copy(alpha = 0.2f)
                    )
                    0 -> Box(Modifier.size(7.dp).glow(CircleShape, 6.dp, col).clip(CircleShape).background(col))
                    else -> {}
                }
                if (phase != 2) Spacer(Modifier.width(5.dp))
                Text(
                    when (phase) {
                        1 -> "Đang xem"
                        2 -> "Chờ"
                        else -> when (i.level) { SecLevel.OK -> "Đạt"; SecLevel.WARN -> "Lưu ý"; SecLevel.DANGER -> "Nguy hiểm" }
                    },
                    color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
            }
        }
        // Phần dưới: lời giải thích dùng hết bề ngang (thụt vào bằng biểu tượng)
        Column(Modifier.padding(start = 49.dp)) {
            val sub = when (phase) {
                1 -> runningSubtitle(i)
                2 -> "Chờ kiểm tra"
                else -> i.detail.ifEmpty { if (i.level == SecLevel.OK) okSubtitle(i) else "" }
            }
            if (sub.isNotEmpty()) Text(sub, color = C.Sub2, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp))
            if (act != null) Text("Bấm để mở Cài đặt ›", color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
            // Các app liên quan: lưới 2 cột đều nhau, bấm tên để mở đúng trang Cài đặt mà tắt quyền
            val related = if (done) SecurityExtra.appsFor(i.id) else emptyList()
            if (related.isNotEmpty()) {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    related.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { a ->
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(col.copy(alpha = 0.12f))
                                        .clickable { runCatching { ctx.startActivity(SecurityExtra.settingsIntent(i.id, a.pkg)) } }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        a.label + " ›", color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── Xem trước trong Android Studio (Preview) ─────────────────────────
// Bấm nút "Split" góc trên bên phải để xem. DỮ LIỆU MẪU, không có trong app thật.

private val previewReport = SecReport(
    items = listOf(
        SecItem("sig", SecLevel.OK, "App chính chủ, không bị sửa", ""),
        SecItem("root", SecLevel.OK, "Máy không bị root", ""),
        SecItem("lock", SecLevel.OK, "Có khóa màn hình", ""),
        SecItem("a11y", SecLevel.OK, "Không có app lạ đọc màn hình", ""),
    ),
    signature = "",
)

@androidx.compose.ui.tooling.preview.Preview(name = "Thiết bị an toàn · Sáng", widthDp = 360, heightDp = 780)
@Composable
private fun PreviewSafeLight() = AppTheme(theme = 0, mode = 1) {
    Box(Modifier.fillMaxSize().background(C.Bg)) { SafeScreen(previewReport) }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Thiết bị an toàn · Tối", widthDp = 360, heightDp = 780)
@Composable
private fun PreviewSafeDark() = AppTheme(theme = 0, mode = 2) {
    Box(Modifier.fillMaxSize().background(C.Bg)) { SafeScreen(previewReport) }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Kiểm tra bảo mật · có điểm cần lưu ý", widthDp = 360, heightDp = 640)
@Composable
private fun PreviewSecList() = AppTheme(theme = 0, mode = 1) {
    val r = SecReport(
        listOf(
            SecItem("sig", SecLevel.OK, "App chính chủ, không bị sửa", ""),
            SecItem("root", SecLevel.OK, "Máy không bị root", ""),
            SecItem("lock", SecLevel.WARN, "Chưa có khóa màn hình", "Ai cầm máy cũng mở được danh bạ", "android.settings.SECURITY_SETTINGS"),
            SecItem("a11y", SecLevel.OK, "Không có app lạ đọc màn hình", ""),
        ), ""
    )
    Column(Modifier.fillMaxSize().background(C.Bg).padding(16.dp)) {
        SecHero(r, scanning = false, shown = r.items.size, checkedAt = System.currentTimeMillis())
        Spacer(Modifier.height(12.dp))
        SecList(r.items)
    }
}
