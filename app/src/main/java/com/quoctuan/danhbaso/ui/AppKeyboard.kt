package com.quoctuan.danhbaso.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.style.TextAlign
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
 * Luồng dữ liệu: bấm phím → hàm `onKey` / `onBackspace` của màn đang dùng nhận chữ và tự sửa ô của nó.
 * Bàn phím không giữ chữ, chỉ báo "vừa bấm phím gì".
 */
enum class KbMode { LETTERS, NUMBERS }

/**
 * Kiểu bàn phím đang chọn (☰ → Bàn phím). AppData gán lúc mở app và khi đổi trong menu.
 * [layout]: 0 = Như điện thoại (phím tròn, chữ thường), 1 = Chữ to (phím vuông, chữ IN HOA to).
 * [color]: 0 = Viền xanh, 1 = Trắng xám, 2 = Phím đậm.
 */
object KbStyle {
    var layout by mutableIntStateOf(0)
    var color by mutableIntStateOf(0)
}

/** Màu của bàn phím theo [KbStyle.color]. */
private class KbPal(val bg: Color, val key: Color, val fnKey: Color, val text: Color, val sub: Color, val border: Boolean)

private fun kbPal(): KbPal = when (KbStyle.color) {
    1 -> KbPal(Color(0xFFD9DEE3), Color.White, Color(0xFFBCC5CD), Color(0xFF1F2A33), Color(0xFF3D4A55), false)
    2 -> KbPal(Color(0xFF141B20), Color(0xFF2C363E), Color(0xFF1F282F), Color.White, Color(0xFFBFE9D4), false)
    else -> KbPal(C.Bg, C.Bg, C.Bg, C.Text, C.Sub2, true)
}

/** Chiều cao một phím theo cỡ người dùng chọn trong menu (0 = nhỏ nhất, 1 = to nhất). */
private fun keyHeight(scale: Float): Dp = (42f + 20f * scale.coerceIn(0f, 1f)).dp
private fun keyFont(scale: Float) = (18f + 8f * scale.coerceIn(0f, 1f)).sp

private val LETTER_ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/**
 * @param suggestions thanh gợi ý tên (chỉ hiện ở bàn phím chữ, khi có).
 * @param accent thanh cam chọn dấu (ô Tên): hàng hình dạng (a â ă) + hàng dấu thanh (ầ ấ ẩ ẫ ậ).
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
    accent: AccentBar? = null,
    onShape: (Char) -> Unit = {},
    onTone: (Char) -> Unit = {},
    /** Gợi ý đầu tiên tô nổi (VD cả tên có dấu); các gợi ý sau là lựa chọn phụ. */
    firstIsMain: Boolean = false,
    showShift: Boolean = false,
    upper: Boolean = false,
    onShift: () -> Unit = {},
    showPlus: Boolean = false,
    showTabs: Boolean = true,
) {
    val pal = kbPal()
    val big = KbStyle.layout == 1
    val h = keyHeight(scale) + if (big) 6.dp else 0.dp
    val f = (keyFont(scale).value + if (big) 3 else 0).sp
    Column(
        modifier.fillMaxWidth().background(pal.bg)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp)
    ) {
        // Hàng trên cùng: chọn dấu (ô Tên) hoặc gợi ý tên (ô tìm) – chỉ ở bàn phím chữ
        // Ô Tên: gợi ý cả tên có dấu nằm gọn 1 dòng, KHÔNG che thanh chọn dấu bên dưới
        if (mode == KbMode.LETTERS && firstIsMain && suggestions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    suggestions.first(), color = C.Green, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).clip(RoundedCornerShape(12.dp)).background(C.GreenBg)
                        .border(1.5.dp, C.Green, RoundedCornerShape(12.dp))
                        .clickable { onSuggestion(0) }.padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("← bấm để thay cả tên", color = pal.sub, fontSize = 11.5.sp, maxLines = 1)
            }
        }
        if (mode == KbMode.LETTERS && accent != null) {
            val orange = Color(0xFFF0B37E)
            val on = Color(0xFFFF8A3D)
            Text(accent.label, color = Color(0xFFB4501A), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
            // Hàng 1: hình dạng chữ (ô nhỏ, chữ to)
            if (accent.shapes.size > 1) {
                Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accent.shapes.forEach { ch ->
                        val sel = ch == accent.shape
                        Box(
                            Modifier.width(58.dp).height(36.dp).clip(RoundedCornerShape(11.dp))
                                .background(if (sel) on else C.Card).border(1.5.dp, if (sel) on else orange, RoundedCornerShape(11.dp))
                                .clickable { onShape(ch) },
                            contentAlignment = Alignment.Center
                        ) { Text(ch.toString(), color = if (sel) Color.White else C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            // Hàng 2: dấu thanh cho hình dạng đang chọn
            if (accent.tones.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    accent.tones.forEach { ch ->
                        val sel = ch == accent.tone
                        Box(
                            Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (sel) on else C.Card).border(1.5.dp, if (sel) on else orange, RoundedCornerShape(12.dp))
                                .clickable { onTone(ch) },
                            contentAlignment = Alignment.Center
                        ) { Text(ch.toString(), color = if (sel) Color.White else C.Text, fontSize = 23.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        } else if (mode == KbMode.LETTERS && !firstIsMain && suggestions.isNotEmpty()) {
            // Ô tìm kiếm: tối đa 3 gợi ý ngang hàng, gợi ý đầu tô xanh
            Row(Modifier.fillMaxWidth().height(40.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                suggestions.take(3).forEachIndexed { i, s ->
                    if (i > 0) Box(Modifier.width(1.dp).height(22.dp).background(pal.sub.copy(alpha = 0.3f)))
                    Text(
                        s, color = if (i == 0) C.Green else pal.text, fontSize = 15.sp,
                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onSuggestion(i) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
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
                        Key(h, 1.5f, onClick = onShift, on = upper, fn = true) {
                            Icon(Icons.Filled.KeyboardArrowUp, "Viết hoa", tint = if (upper) C.Green else pal.sub)
                        }
                    }
                    row.forEach { c ->
                        val ch = if (upper) c.uppercaseChar() else c
                        // Kiểu "Chữ to": phím luôn ghi IN HOA cho dễ đọc, nhưng gõ ra theo hoa/thường như bình thường
                        Key(h, 1f, onClick = { onKey(ch) }) {
                            Text(if (big) ch.uppercase() else ch.toString(), color = pal.text, fontSize = f,
                                fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                    if (r == 2) {
                        Key(h, 1.5f, onClick = onBackspace, onLong = onClear, fn = true) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, "Xóa", tint = pal.sub)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Key(h, 1f, onClick = { onKey(' ') }, fn = true) { Text("Cách", color = pal.sub, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        } else {
            val nh = h + 6.dp
            val nf = (f.value + 4).sp
            listOf("123", "456", "789").forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c -> Key(nh, 1f, onClick = { onKey(c) }) { Text(c.toString(), color = pal.text, fontSize = nf) } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showPlus) Key(nh, 1f, onClick = { onKey('+') }) { Text("+", color = pal.text, fontSize = nf) }
                else Spacer(Modifier.weight(1f))
                Key(nh, 1f, onClick = { onKey('0') }) { Text("0", color = pal.text, fontSize = nf) }
                Key(nh, 1f, onClick = onBackspace, onLong = onClear, fn = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = pal.sub)
                        Text(" Xóa", color = pal.sub, fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
        text, color = if (on) C.Green else kbPal().sub, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.clip(shape).background(if (on) C.BlueBg else if (KbStyle.color == 0) C.Search else kbPal().fnKey)
            .then(if (on) Modifier.border(1.5.dp, C.AccentA, shape) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

/** Một phím. Kiểu & màu theo [KbStyle]; bấm thì sáng lên và rung nhẹ. [fn] = phím chức năng (⇧ ⌫ Cách). */
@Composable
private fun RowScope.Key(
    h: Dp, weight: Float, onClick: () -> Unit, onLong: (() -> Unit)? = null, on: Boolean = false, fn: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val pal = kbPal()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    val shape = if (KbStyle.layout == 1 || !pal.border) RoundedCornerShape(10.dp) else RoundedCornerShape(h / 2)
    val base = if (fn) pal.fnKey else pal.key
    Box(
        Modifier.weight(weight).height(h)
            .then(if (pressed && pal.border) Modifier.glow(shape, 12.dp) else Modifier)
            .clip(shape)
            .background(if (pressed || on) C.BlueBg else base)
            .then(
                when {
                    pressed -> Modifier.border(1.5.dp, C.AccentA, shape)
                    pal.border -> Modifier.glowBorder(shape, 1.5.dp)
                    else -> Modifier
                }
            )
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


/** Thanh cam chọn dấu cho tiếng đang gõ. [shape] = hình dạng đang có, [tone] = chữ có dấu thanh đang có (null = chưa có dấu). */
data class AccentBar(val label: String, val shapes: List<Char>, val shape: Char, val tones: List<Char>, val tone: Char?)

/** Gợi ý khi gõ tên không dấu: [full] = cả tên có dấu, [alts] = các cách hiểu khác của chữ cuối. */
data class NameSuggest(val full: String?, val alts: List<String>)

/**
 * Gõ tiếng Việt trên bàn phím app (không cần Internet).
 *
 * Từng bước khi gõ một phím vào ô Tên:
 * 1. Lấy "tiếng" đang gõ = phần sau dấu cách cuối cùng (VD "Nhau").
 * 2. [telex] xem phím đó có phải phím Telex không (s f r x j z = dấu; aa ee oo dd w = mũ/móc/đ).
 *    Có thì sửa tiếng đó và đặt dấu đúng nguyên âm chính ([mainVowel]); không thì thêm chữ như thường.
 * 3. [accentBar] tạo thanh cam: hàng hình dạng (a â ă) + hàng dấu (ầ ấ ẩ ẫ ậ) cho nguyên âm chính.
 * 4. [suggest] tra từ điển nhỏ có sẵn ([DICT]) để gợi ý cả tên có dấu (co tu ban banh → Cô Tư Bán Bánh).
 */
object VnInput {
    // Dấu thanh theo thứ tự: huyền, sắc, hỏi, ngã, nặng (khớp phím Telex f s r x j)
    private val TONES = charArrayOf('̀', '́', '̉', '̃', '̣')
    private const val TONE_KEYS = "fsrxj"
    /** Phụ âm cuối hợp lệ của tiếng Việt. */
    private val FINALS = setOf("", "c", "ch", "m", "n", "ng", "nh", "p", "t")

    private fun nfd(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
    private fun nfc(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC)

    /** Dấu thanh của chữ (0..4) hoặc -1 nếu không có. */
    fun toneOf(c: Char): Int = nfd(c.toString()).firstNotNullOfOrNull { ch -> TONES.indexOf(ch).takeIf { it >= 0 } } ?: -1
    /** Hình dạng không dấu thanh: "ậ" → "â". */
    fun shapeOf(c: Char): Char = nfc(nfd(c.toString()).filter { it !in TONES }).firstOrNull() ?: c
    /** Chữ gốc: "ậ" → "a", "đ" → "d". */
    fun root(c: Char): Char = when (c) { 'đ' -> 'd'; 'Đ' -> 'D'; else -> nfd(c.toString()).firstOrNull() ?: c }
    private fun withTone(shape: Char, tone: Int): Char = if (tone < 0) shape else nfc("$shape${TONES[tone]}").firstOrNull() ?: shape
    private fun isVowel(c: Char) = root(c).lowercaseChar() in "aeiouy"
    private fun cased(like: Char, c: Char) = if (like.isUpperCase()) c.uppercaseChar() else c.lowercaseChar()
    fun hasMarks(w: String) = com.quoctuan.danhbaso.util.TextUtil.removeDiacritics(w) != w

    /** Đầu và cuối cụm nguyên âm của tiếng (bỏ qua "qu", "gi"). null nếu không có nguyên âm. */
    private fun cluster(w: String): IntRange? {
        var s = w.indexOfFirst { isVowel(it) }
        if (s < 0) return null
        val l0 = w.getOrNull(0)?.lowercaseChar()
        if (s == 1 && s + 1 < w.length && isVowel(w[s + 1]) &&
            ((l0 == 'q' && root(w[1]).lowercaseChar() == 'u') || (l0 == 'g' && root(w[1]).lowercaseChar() == 'i'))
        ) s++
        var e = s
        while (e + 1 < w.length && isVowel(w[e + 1])) e++
        return s..e
    }

    /** Tiếng có giống tiếng Việt không (chỉ một cụm nguyên âm, phụ âm cuối hợp lệ). Tránh làm hỏng tên nước ngoài. */
    private fun looksVietnamese(w: String): Boolean {
        val r = cluster(w) ?: return false
        val tail = w.substring(r.last + 1).lowercase()
        return tail in FINALS
    }

    /** Vị trí nguyên âm mang dấu thanh. -1 nếu không có. */
    fun mainVowel(w: String): Int {
        val r = cluster(w) ?: return -1
        val idx = r.toList()
        idx.lastOrNull { shapeOf(w[it]).lowercaseChar() in "âăêôơ" }?.let { return it }
        idx.firstOrNull { shapeOf(w[it]).lowercaseChar() == 'ư' }?.let { return it }
        val plain = idx.joinToString("") { root(w[it]).lowercaseChar().toString() }
        return when {
            idx.size == 1 -> idx[0]
            idx.size >= 3 -> idx[1]
            r.last < w.length - 1 -> idx[1]                      // có phụ âm cuối: "hoàn", "tuấn"
            plain in setOf("oa", "oe", "uy") -> idx[1]           // "hoà", "khoẻ", "thuý"
            else -> idx[0]                                       // "nhậu", "mài"
        }
    }

    private fun toneIn(w: String): Int = w.firstNotNullOfOrNull { toneOf(it).takeIf { t -> t >= 0 } } ?: -1

    /** Đặt dấu thanh [tone] (-1 = bỏ dấu) lên nguyên âm chính. */
    fun setTone(w: String, tone: Int): String? {
        val m = mainVowel(w)
        if (m < 0) return null
        val sb = StringBuilder()
        w.forEachIndexed { i, c ->
            val sh = if (isVowel(c)) shapeOf(c) else c
            sb.append(if (i == m) withTone(sh, tone) else sh)
        }
        return sb.toString()
    }

    /** Đổi hình dạng chữ ở vị trí [i] (giữ dấu thanh, giữ hoa/thường). */
    private fun reshape(w: String, i: Int, shapeLower: Char): String {
        val c = w[i]
        val n = withTone(cased(c, shapeLower), toneOf(c))
        return w.substring(0, i) + n + w.substring(i + 1)
    }

    /**
     * Telex: gõ phím [typed] sau tiếng [word]. Trả về tiếng mới, hoặc null = thêm chữ như bình thường.
     * VD: "har"+? → "hả"; "nhaauj" → "nhậu"; "ddi" → "đi"; gõ lại phím dấu lần 2 thì bỏ dấu ("hả"+"r" → "har").
     */
    fun telex(word: String, typed: Char): String? {
        if (word.isEmpty()) return null
        val t = typed.lowercaseChar()
        val ti = TONE_KEYS.indexOf(t)
        if (ti >= 0) {
            if (!looksVietnamese(word)) return null
            return if (toneIn(word) == ti) setTone(word, -1)?.plus(typed) else setTone(word, ti)
        }
        if (t == 'z') return if (toneIn(word) >= 0) setTone(word, -1) else null
        if (t == 'd') {
            val f = word[0]
            return if (f.lowercaseChar() == 'd' && word.drop(1).none { it.lowercaseChar() == 'd' } && (word.length == 1 || looksVietnamese(word)))
                cased(f, 'đ') + word.substring(1) else null
        }
        if (!looksVietnamese(word)) return null
        val r = cluster(word) ?: return null
        if (t in "aeo") {
            val m = r.lastOrNull { root(word[it]).lowercaseChar() == t } ?: return null
            val hat = when (t) { 'a' -> 'â'; 'e' -> 'ê'; else -> 'ô' }
            val sh = shapeOf(word[m]).lowercaseChar()
            return if (sh == hat) reshape(word, m, t) + typed else reshape(word, m, hat)
        }
        if (t == 'w') {
            val roots = r.map { root(word[it]).lowercaseChar() }
            val k = roots.windowed(2).indexOfFirst { it == listOf('u', 'o') }
            if (k >= 0) {
                val i = r.first + k
                if (shapeOf(word[i]).lowercaseChar() == 'ư' && shapeOf(word[i + 1]).lowercaseChar() == 'ơ')
                    return reshape(reshape(word, i, 'u'), i + 1, 'o') + typed
                return reshape(reshape(word, i, 'ư'), i + 1, 'ơ')
            }
            val m = r.lastOrNull { root(word[it]).lowercaseChar() in "uoa" } ?: return null
            val target = when (root(word[m]).lowercaseChar()) { 'u' -> 'ư'; 'o' -> 'ơ'; else -> 'ă' }
            val plainC = root(word[m]).lowercaseChar()
            return if (shapeOf(word[m]).lowercaseChar() == target) reshape(word, m, plainC) + typed else reshape(word, m, target)
        }
        return null
    }

    /** Thanh cam cho tiếng [word]. null nếu tiếng chưa có nguyên âm (hoặc là "d" đứng đầu thì cho chọn đ). */
    fun accentBar(word: String): AccentBar? {
        if (word.isEmpty()) return null
        val m = mainVowel(word)
        if (m < 0) {
            val f = word[0]
            return if (root(f).lowercaseChar() == 'd')
                AccentBar("Chữ \"${f}\" trong \"$word\"", listOf(cased(f, 'd'), cased(f, 'đ')), f, emptyList(), null) else null
        }
        val c = word[m]
        val sh = shapeOf(c)
        val r = root(c).lowercaseChar()
        val shapes = when (r) { 'a' -> "aâă"; 'o' -> "oôơ"; 'e' -> "eê"; 'u' -> "uư"; else -> "$r" }.map { cased(c, it) }
        val tones = (0..4).map { withTone(sh, it) }
        val cur = toneOf(c).let { if (it < 0) null else tones[it] }
        return AccentBar("Dấu cho chữ \"$r\" trong \"$word\"", shapes, sh, tones, cur)
    }

    /** Bấm một ô ở hàng hình dạng (a â ă / d đ). */
    fun pickShape(word: String, shape: Char): String {
        val m = mainVowel(word)
        if (m < 0) return if (word.isNotEmpty()) shape + word.substring(1) else word
        return reshape(word, m, shape.lowercaseChar())
    }

    /** Bấm một ô ở hàng dấu thanh. Bấm lại dấu đang có thì bỏ dấu. */
    fun pickTone(word: String, toned: Char): String {
        val t = toneOf(toned)
        return setTone(word, if (toneIn(word) == t) -1 else t) ?: word
    }

    private fun match(orig: String, cand: String): String =
        if (orig.firstOrNull()?.isUpperCase() == true) cand.replaceFirstChar { it.uppercaseChar() } else cand.lowercase()

    /**
     * Gợi ý có dấu cho tên gõ không dấu. Chỉ gợi ý khi chữ cuối cùng (chưa có dấu) có trong từ điển.
     * VD "Co Tu Ban Banh" → full "Cô Tư Bán Bánh", alts ["Bành"].
     */
    fun suggest(name: String): NameSuggest? {
        val words = name.split(' ')
        val last = words.lastOrNull().orEmpty()
        if (last.isEmpty() || hasMarks(last)) return null
        val cands = DICT[last.lowercase()] ?: return null
        val full = words.joinToString(" ") { w ->
            if (w.isEmpty() || hasMarks(w)) w else DICT[w.lowercase()]?.first()?.let { match(w, it) } ?: w
        }
        val usedLast = match(last, cands.first())
        val alts = cands.map { match(last, it) }.filter { it != usedLast }.take(2)
        return if (full == name && alts.isEmpty()) null else NameSuggest(full.takeIf { it != name }, alts)
    }

    /**
     * Từ điển nhỏ: chữ không dấu → các cách viết có dấu (hay gặp nhất đứng trước).
     * Gồm xưng hô, thứ trong nhà, nghề / món hay ghi trong danh bạ, họ và tên phổ biến.
     */
    private val DICT: Map<String, List<String>> = buildMap {
        fun p(k: String, vararg v: String) { put(k, v.toList()) }
        // Xưng hô, người trong nhà
        p("co", "Cô", "Cò", "Có"); p("chu", "Chú", "Chu"); p("bac", "Bác", "Bạc"); p("di", "Dì", "Đi")
        p("cau", "Cậu", "Câu"); p("mo", "Mợ", "Mỡ"); p("thim", "Thím"); p("duong", "Dượng", "Dương", "Đường")
        p("ong", "Ông"); p("ba", "Bà", "Ba", "Bá"); p("chi", "Chị", "Chi"); p("em", "Em"); p("con", "Con")
        p("chau", "Cháu", "Châu"); p("me", "Mẹ", "Mè"); p("bo", "Bố", "Bò"); p("cha", "Cha"); p("noi", "Nội")
        p("ngoai", "Ngoại"); p("thay", "Thầy"); p("vo", "Vợ", "Võ"); p("chong", "Chồng"); p("dau", "Dâu", "Đầu")
        p("re", "Rể"); p("xom", "Xóm"); p("sep", "Sếp"); p("khach", "Khách"); p("ban", "Bán", "Bạn", "Bàn")
        // Thứ trong nhà
        p("hai", "Hai", "Hải"); p("tu", "Tư", "Tú"); p("nam", "Năm", "Nam"); p("sau", "Sáu", "Sau")
        p("bay", "Bảy", "Bay"); p("tam", "Tám", "Tâm"); p("chin", "Chín"); p("muoi", "Mười", "Muối")
        p("ut", "Út"); p("ca", "Cả", "Cá", "Cà"); p("lon", "Lớn"); p("nho", "Nhỏ")
        // Nghề, cửa hàng, món
        p("banh", "Bánh", "Bành"); p("mi", "Mì"); p("pho", "Phở", "Phố"); p("bun", "Bún"); p("com", "Cơm")
        p("chao", "Cháo"); p("hu", "Hủ"); p("tieu", "Tiếu", "Tiêu"); p("xoi", "Xôi"); p("che", "Chè")
        p("tra", "Trà"); p("sua", "Sữa", "Sửa"); p("xe", "Xe"); p("tho", "Thợ", "Thọ", "Thơ")
        p("dien", "Điện", "Diện"); p("nuoc", "Nước"); p("may", "May", "Máy"); p("quan", "Quán", "Quân", "Quận")
        p("tiem", "Tiệm"); p("tap", "Tạp"); p("hoa", "Hóa", "Hoa", "Hòa"); p("cho", "Chợ", "Cho")
        p("nha", "Nhà"); p("thuoc", "Thuốc"); p("si", "Sĩ"); p("giao", "Giáo"); p("vien", "Viên")
        p("cong", "Công"); p("ty", "Ty"); p("truong", "Trường", "Trưởng"); p("lop", "Lớp"); p("hoc", "Học")
        p("nhau", "Nhậu"); p("bia", "Bia"); p("ruou", "Rượu"); p("toc", "Tóc"); p("hot", "Hớt"); p("cat", "Cắt")
        p("giat", "Giặt"); p("ui", "Ủi"); p("ga", "Gà", "Ga"); p("vit", "Vịt"); p("heo", "Heo"); p("thit", "Thịt")
        p("rau", "Rau"); p("trai", "Trái"); p("cay", "Cây"); p("hang", "Hàng", "Hằng"); p("bao", "Bảo", "Báo")
        p("hiem", "Hiểm"); p("ngan", "Ngân", "Ngàn"); p("ke", "Kế"); p("toan", "Toàn", "Toán"); p("giam", "Giám")
        p("doc", "Đốc"); p("nguoi", "Người"); p("quen", "Quen"); p("mua", "Mua", "Mưa"); p("o", "Ở")
        p("cafe", "Cafe"); p("phe", "Phê"); p("van", "Văn", "Vân"); p("phong", "Phòng", "Phong")
        p("chay", "Chạy"); p("grab", "Grab"); p("shipper", "Shipper"); p("ship", "Ship")
        // Họ
        p("nguyen", "Nguyễn"); p("tran", "Trần"); p("le", "Lê"); p("pham", "Phạm"); p("hoang", "Hoàng")
        p("huynh", "Huỳnh"); p("dang", "Đặng"); p("bui", "Bùi"); p("do", "Đỗ"); p("ho", "Hồ", "Họ")
        p("ngo", "Ngô"); p("ly", "Lý"); p("trinh", "Trinh", "Trịnh"); p("dinh", "Đinh", "Đình")
        p("luong", "Lương"); p("lam", "Lâm"); p("phan", "Phan")
        // Tên phổ biến
        p("tuan", "Tuấn"); p("hung", "Hùng", "Hưng"); p("dung", "Dũng", "Dung"); p("duc", "Đức")
        p("minh", "Minh"); p("quoc", "Quốc"); p("tien", "Tiến", "Tiên"); p("thanh", "Thành", "Thanh")
        p("long", "Long"); p("phuc", "Phúc"); p("loc", "Lộc"); p("khanh", "Khánh"); p("huy", "Huy")
        p("lan", "Lan"); p("huong", "Hương"); p("mai", "Mai"); p("linh", "Linh"); p("ngoc", "Ngọc")
        p("thu", "Thu", "Thư"); p("ha", "Hà"); p("hanh", "Hạnh"); p("hien", "Hiền"); p("hue", "Huệ", "Huế")
        p("nhung", "Nhung"); p("oanh", "Oanh"); p("phuong", "Phương"); p("quynh", "Quỳnh"); p("thao", "Thảo")
        p("trang", "Trang"); p("tram", "Trâm"); p("uyen", "Uyên"); p("vy", "Vy"); p("yen", "Yến")
        p("diep", "Diệp"); p("giang", "Giang"); p("han", "Hân"); p("kieu", "Kiều"); p("my", "My", "Mỹ")
        p("nhi", "Nhi"); p("tuyet", "Tuyết"); p("xuan", "Xuân"); p("dao", "Đào"); p("cuc", "Cúc")
        p("hong", "Hồng"); p("dat", "Đạt"); p("hieu", "Hiếu"); p("kiet", "Kiệt"); p("khoa", "Khoa")
        p("nghia", "Nghĩa"); p("phat", "Phát"); p("quang", "Quang"); p("son", "Sơn"); p("tai", "Tài")
        p("thang", "Thắng"); p("thinh", "Thịnh"); p("trung", "Trung"); p("vinh", "Vinh"); p("vu", "Vũ")
        p("hau", "Hậu"); p("nhan", "Nhân"); p("tinh", "Tình", "Tính"); p("viet", "Việt"); p("hoan", "Hoàn")
        p("cuong", "Cường"); p("luan", "Luân"); p("tri", "Trí"); p("thien", "Thiện", "Thiên"); p("an", "An", "Ân")
        p("bich", "Bích"); p("cam", "Cẩm", "Cam"); p("chinh", "Chính", "Chinh"); p("duyen", "Duyên")
        p("hao", "Hảo", "Hào"); p("hoai", "Hoài"); p("khai", "Khải"); p("man", "Mẫn"); p("nga", "Nga")
        p("nguyet", "Nguyệt"); p("nhu", "Như"); p("quy", "Quý"); p("sang", "Sang"); p("tham", "Thắm")
        p("thuy", "Thủy", "Thúy"); p("tuong", "Tường"); p("vang", "Vàng"); p("diem", "Diễm"); p("loan", "Loan")
        p("tuyen", "Tuyền"); p("thuan", "Thuận"); p("thuong", "Thương"); p("binh", "Bình"); p("dong", "Đông")
    }
}
