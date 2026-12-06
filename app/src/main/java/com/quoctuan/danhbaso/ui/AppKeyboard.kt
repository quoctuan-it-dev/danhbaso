package com.quoctuan.danhbaso.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer

/**
 * Bàn phím riêng của app (dùng cho ô tìm kiếm và ô lưu số).
 *
 * Luồng dữ liệu: bấm phím → hàm [onKey] / [onBackspace] của màn đang dùng nhận chữ và tự sửa ô của nó.
 * Bàn phím không giữ chữ, chỉ báo "vừa bấm phím gì".
 */
enum class KbMode { LETTERS, NUMBERS }

/** Chiều cao một phím theo cỡ người dùng chọn trong menu (0 = nhỏ nhất, 1 = to nhất). */
private fun keyHeight(scale: Float): Dp = (42f + 20f * scale.coerceIn(0f, 1f)).dp
private fun keyFont(scale: Float) = (18f + 8f * scale.coerceIn(0f, 1f)).sp

private val LETTER_ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/**
 * @param suggestions thanh gợi ý tên (chỉ hiện ở bàn phím chữ, khi có).
 * @param accents thanh cam chọn dấu cho chữ vừa gõ (ô Tên).
 * @param showTabs hiện 2 nút Chữ | Số (ô Số điện thoại thì ẩn vì chỉ gõ số).
 */
@Composable
fun AppKeyboard(
    scale: Float,
    mode: KbMode,
    onMode: (KbMode) -> Unit,
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    doneLabel: String = "Ẩn",
    suggestions: List<String> = emptyList(),
    onSuggestion: (Int) -> Unit = {},
    accents: List<Char> = emptyList(),
    onAccent: (Char) -> Unit = {},
    showShift: Boolean = false,
    upper: Boolean = false,
    onShift: () -> Unit = {},
    showPlus: Boolean = false,
    showTabs: Boolean = true,
) {
    val h = keyHeight(scale)
    val f = keyFont(scale)
    Column(
        modifier.fillMaxWidth().background(C.Bg)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp)
    ) {
        // Hàng trên cùng: chọn dấu (ô Tên) hoặc gợi ý tên (ô tìm) – chỉ ở bàn phím chữ
        if (mode == KbMode.LETTERS && accents.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                accents.forEach { ch ->
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(C.Card).border(1.5.dp, Color(0xFFF0B37E), RoundedCornerShape(12.dp))
                            .clickable { onAccent(ch) },
                        contentAlignment = Alignment.Center
                    ) { Text(ch.toString(), color = C.Text, fontSize = 21.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        } else if (mode == KbMode.LETTERS && suggestions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().height(40.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                suggestions.take(3).forEachIndexed { i, s ->
                    if (i > 0) Box(Modifier.width(1.dp).height(22.dp).background(C.Line))
                    Text(
                        s, color = if (i == 0) C.Green else C.Text, fontSize = 15.sp,
                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onSuggestion(i) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
        // Chữ | Số ……… Ẩn
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showTabs) {
                TabPill("Chữ", mode == KbMode.LETTERS) { onMode(KbMode.LETTERS) }
                Spacer(Modifier.width(6.dp))
                TabPill("Số", mode == KbMode.NUMBERS) { onMode(KbMode.NUMBERS) }
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(C.Green).clickable(onClick = onDone)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(doneLabel, color = C.OnGreen, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.OnGreen, modifier = Modifier.padding(start = 2.dp).height(18.dp))
            }
        }
        if (mode == KbMode.LETTERS) {
            LETTER_ROWS.forEachIndexed { r, row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp).padding(horizontal = if (r == 1) 14.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (r == 2 && showShift) {
                        Key(h, 1.5f, onClick = onShift, on = upper) {
                            Icon(Icons.Filled.KeyboardArrowUp, "Viết hoa", tint = if (upper) C.Green else C.Sub2)
                        }
                    }
                    row.forEach { c ->
                        val ch = if (upper) c.uppercaseChar() else c
                        Key(h, 1f, onClick = { onKey(ch) }) { Text(ch.toString(), color = C.Text, fontSize = f) }
                    }
                    if (r == 2) {
                        Key(h, 1.5f, onClick = onBackspace, onLong = onClear) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, "Xóa", tint = C.Sub2)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Key(h, 1f, onClick = { onKey(' ') }) { Text("Cách", color = C.Sub2, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        } else {
            val nh = h + 6.dp
            val nf = (f.value + 4).sp
            listOf("123", "456", "789").forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c -> Key(nh, 1f, onClick = { onKey(c) }) { Text(c.toString(), color = C.Text, fontSize = nf) } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showPlus) Key(nh, 1f, onClick = { onKey('+') }) { Text("+", color = C.Text, fontSize = nf) }
                else Spacer(Modifier.weight(1f))
                Key(nh, 1f, onClick = { onKey('0') }) { Text("0", color = C.Text, fontSize = nf) }
                Key(nh, 1f, onClick = onBackspace, onLong = onClear) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = C.Sub2)
                        Text(" Xóa", color = C.Sub2, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text, color = if (on) C.Green else C.Sub, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.clip(shape).background(if (on) C.BlueBg else C.Search)
            .then(if (on) Modifier.border(1.5.dp, C.AccentA, shape) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

/** Một phím: bo tròn, viền xanh phát sáng giống bàn phím gọi; bấm thì sáng lên và rung nhẹ. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Key(
    h: Dp, weight: Float, onClick: () -> Unit, onLong: (() -> Unit)? = null, on: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val src = androidx.compose.runtime.remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    val shape = RoundedCornerShape(h / 2)
    Box(
        Modifier.weight(weight).height(h)
            .then(if (pressed) Modifier.glow(shape, 12.dp) else Modifier)
            .clip(shape)
            .background(if (pressed || on) C.BlueBg else C.Bg)
            .then(if (pressed) Modifier.border(1.5.dp, C.AccentA, shape) else Modifier.glowBorder(shape, 1.5.dp))
            .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center
    ) { content() }
}

/**
 * Ô chữ dùng với bàn phím app (không bật bàn phím điện thoại): hiện chữ + con trỏ nhấp nháy ở cuối.
 */
@Composable
fun KbField(
    value: String, placeholder: String, focused: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, label: String? = null, fontSize: Int = 17,
) {
    val shape = RoundedCornerShape(14.dp)
    val blink = rememberInfiniteTransition(label = "cursor")
    val a by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(530), RepeatMode.Reverse), label = "a")
    Column(modifier) {
        if (label != null) Text(label, color = if (focused) C.Green else C.Sub, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, bottom = 3.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape).background(C.Card)
                .border(if (focused) 2.dp else 1.dp, if (focused) C.Green else C.Border, shape)
                .clickable(onClick = onClick).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (value.isEmpty() && !focused) Text(placeholder, color = C.Sub, fontSize = fontSize.sp)
            else Text(value, color = C.Text, fontSize = fontSize.sp, maxLines = 1, overflow = TextOverflow.StartEllipsis)
            if (focused) Box(Modifier.padding(start = 1.dp).width(2.dp).height((fontSize + 5).dp).alpha(a).background(C.Green))
        }
    }
}

/** Gõ tiếng Việt trên bàn phím app: chọn dấu cho chữ vừa gõ, và kiểu gõ Telex đơn giản (aa → â, ow → ơ, dd → đ…). */
object VnInput {
    // Dấu thanh: huyền, sắc, hỏi, ngã, nặng
    private val TONES = charArrayOf('̀', '́', '̉', '̃', '̣')

    private fun nfd(c: Char) = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
    private fun nfc(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC)

    /** Bỏ dấu thanh, giữ dấu mũ/móc: "ấ" → "â". */
    private fun stripTone(c: Char): Char = nfc(nfd(c).filter { it !in TONES }).firstOrNull() ?: c
    /** Dấu thanh đang có (hoặc null). */
    private fun toneOf(c: Char): Char? = nfd(c).firstOrNull { it in TONES }
    /** Chữ gốc không dấu: "ấ" → "a", "đ" → "d". */
    private fun root(c: Char): Char = when (c) { 'đ' -> 'd'; 'Đ' -> 'D'; else -> nfd(c).first() }

    private fun withTone(base: Char, tone: Char?): Char = if (tone == null) base else nfc("$base$tone").first()

    /** Các lựa chọn hiện ở thanh cam cho chữ [c] vừa gõ (rỗng nếu không phải nguyên âm hay d). */
    fun options(c: Char): List<Char> {
        val up = c.isUpperCase()
        val lower = c.lowercaseChar()
        val r = root(lower)
        val out = ArrayList<Char>()
        when {
            r in "aeiouy" -> {
                val b = stripTone(lower)
                TONES.forEach { t -> out += nfc("$b$t").first() }
                val shapes = when (r) { 'a' -> "aâă"; 'o' -> "oôơ"; 'e' -> "eê"; 'u' -> "uư"; else -> "" }
                shapes.filter { it != b }.forEach { out += it }
            }
            r == 'd' -> out += if (lower == 'đ') 'd' else 'đ'
        }
        return out.map { if (up) it.uppercaseChar() else it }
    }

    /** Telex: gõ [typed] ngay sau [prev] thì [prev] đổi thành chữ trả về (null = không đổi). */
    fun telex(prev: Char, typed: Char): Char? {
        val up = prev.isUpperCase()
        val p = prev.lowercaseChar()
        val t = typed.lowercaseChar()
        val tone = toneOf(p)
        val b = stripTone(p)
        val nb = when {
            b == 'a' && t == 'a' -> 'â'
            b == 'a' && t == 'w' -> 'ă'
            b == 'e' && t == 'e' -> 'ê'
            b == 'o' && t == 'o' -> 'ô'
            b == 'o' && t == 'w' -> 'ơ'
            b == 'u' && t == 'w' -> 'ư'
            p == 'd' && t == 'd' -> 'đ'
            else -> return null
        }
        val res = if (nb == 'đ') 'đ' else withTone(nb, tone)
        return if (up) res.uppercaseChar() else res
    }
}
