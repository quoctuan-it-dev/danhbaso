package com.quoctuan.danhbaso.ui

import android.content.Context
import android.view.inputmethod.InputMethodManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quoctuan.danhbaso.data.AppData

/**
 * ☰ → Bàn phím: chỉnh bàn phím của app cho cả ô tìm kiếm và ô lưu số.
 * Mọi chỉnh sửa nằm ở đây (không có nút lạ trên bàn phím) để người lớn lỡ tay cũng không làm đổi gì.
 */
@Composable
fun KeyboardSettingsScreen(data: AppData, onBack: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Bàn phím", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardBox {
                Text("Kiểu bàn phím", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                StyleOption("Như điện thoại", "Phím tròn, chữ thường q w e r t y", data.kbLayout == 0) { data.changeKbLayout(0) }
                Spacer(Modifier.height(8.dp))
                StyleOption("Chữ to", "Phím vuông, chữ IN HOA to, dễ nhìn", data.kbLayout == 1) { data.changeKbLayout(1) }
            }
            CardBox {
                Text("Màu phím", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorOption("Viền xanh", data.kbColor == 0, C.Bg, C.Bg, true, Modifier.weight(1f)) { data.changeKbColor(0) }
                    ColorOption("Trắng xám", data.kbColor == 1, Color(0xFFD9DEE3), Color.White, false, Modifier.weight(1f)) { data.changeKbColor(1) }
                    ColorOption("Phím đậm", data.kbColor == 2, Color(0xFF141B20), Color(0xFF2C363E), false, Modifier.weight(1f)) { data.changeKbColor(2) }
                }
            }
            CardBox {
                Text("Cỡ bàn phím", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Dùng chung cho ô tìm kiếm và ô lưu số. Kéo sang phải: phím cao hơn, chữ to hơn.", color = C.Sub, fontSize = 13.sp)
                Slider(
                    value = data.kbScale, onValueChange = { data.changeKbScale(it) },
                    colors = SliderDefaults.colors(thumbColor = C.Green, activeTrackColor = C.Green, inactiveTrackColor = C.Search)
                )
                Row {
                    Text("Nhỏ", color = C.Sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("To", color = C.Sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                // Xem trước: bàn phím thật, kéo tới đâu đổi tới đó (bấm thử không gõ vào đâu cả)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, C.Line, RoundedCornerShape(14.dp))) {
                    AppKeyboard(
                        scale = data.kbScale, mode = KbMode.LETTERS, onMode = {},
                        onKey = {}, onBackspace = {}, onClear = {}, onDone = {},
                        suggestions = listOf("Bà Ngoại", "Bà Nội", "Ba"),
                    )
                }
                Text("Xem trước", color = C.Sub, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            CardBox {
                Text("Dùng bàn phím nào", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                ChoiceRow("Ô tìm kiếm", "Trong Danh bạ", data.kbSearchApp) { data.changeKbSearchApp(it) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                ChoiceRow("Ô lưu số", "Thêm số, Sửa liên hệ", data.kbSaveApp) { data.changeKbSaveApp(it) }
                Text(
                    "Bàn phím của app có gợi ý tên khi tìm và thanh chọn dấu khi lưu tên. Bàn phím điện thoại thì gõ dấu và gợi ý chữ như bình thường.",
                    color = C.Sub, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card)
                    .clickable {
                        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        runCatching { imm?.showInputMethodPicker() }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Keyboard, null, tint = C.Blue)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Đổi bàn phím điện thoại", color = C.Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Chọn Gboard, Laban Key… (bảng chọn của Android)", color = C.Sub, fontSize = 12.sp)
                }
                Text("›", color = C.Sub, fontSize = 20.sp)
            }
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp))
                    .border(1.5.dp, C.Line, RoundedCornerShape(23.dp)).clickable { data.resetKeyboard() },
                contentAlignment = Alignment.Center
            ) { Text("Đặt lại mặc định", color = C.Sub2, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Một dòng chọn: [title] dùng bàn phím Của app / Điện thoại. */
@Composable
private fun ChoiceRow(title: String, sub: String, app: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = C.Sub, fontSize = 12.sp)
        }
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(C.Search).padding(3.dp)) {
            listOf(true to "Của app", false to "Điện thoại").forEach { (v, label) ->
                val on = app == v
                Text(
                    label, color = if (on) C.OnGreen else C.Sub, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(11.dp)).background(if (on) C.Green else Color.Transparent)
                        .clickable { onChange(v) }.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}


/** Một lựa chọn kiểu bàn phím (có nút tròn chọn). */
@Composable
private fun StyleOption(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (on) C.GreenBg else C.Search)
            .then(if (on) Modifier.border(2.dp, C.Green, shape) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = C.Sub, fontSize = 12.sp)
        }
        Box(
            Modifier.size(22.dp).clip(CircleShape).border(if (on) 6.dp else 2.dp, if (on) C.Green else C.TickOff, CircleShape)
        )
    }
}

/** Một ô chọn màu phím: hình 3 phím nhỏ + tên. */
@Composable
private fun ColorOption(name: String, on: Boolean, bg: Color, key: Color, outline: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(if (on) C.GreenBg else C.Search)
            .then(if (on) Modifier.border(2.dp, C.Green, shape) else Modifier)
            .clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp)).background(bg).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(3) {
                Box(
                    Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(5.dp)).background(key)
                        .then(if (outline) Modifier.border(1.5.dp, C.AccentA.copy(alpha = 0.6f), RoundedCornerShape(5.dp)) else Modifier)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(name, color = C.Text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    }
}
