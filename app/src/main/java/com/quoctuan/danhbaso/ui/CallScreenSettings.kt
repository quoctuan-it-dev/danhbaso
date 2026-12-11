package com.quoctuan.danhbaso.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.quoctuan.danhbaso.call.CallRole
import com.quoctuan.danhbaso.util.Actions

/** ☰ → Màn hình gọi: dùng màn hình gọi của điện thoại hay của Danh bạ số. */
@Composable
fun CallScreenSettings(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var isApp by remember { mutableStateOf(CallRole.isDefault(ctx)) }

    // Quay lại từ Cài đặt thì đọc lại
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) isApp = CallRole.isDefault(ctx) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isApp = CallRole.isDefault(ctx)
        // Cần quyền thông báo để hiện cuộc gọi đến khi đang dùng app khác
        if (isApp && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Màn hình gọi", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Chọn màn hình hiện ra khi bạn gọi đi và khi có người gọi đến.", color = C.Sub2, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OptionCard(
                    on = !isApp, title = "Của điện thoại", sub = "App Điện thoại của máy lo cuộc gọi",
                    modifier = Modifier.weight(1f), preview = { PhonePreview(app = false) }
                ) {
                    if (isApp) runCatching { ctx.startActivity(CallRole.settingsIntent()) }
                        .onFailure { Actions.toast(ctx, "Vào Cài đặt → Ứng dụng → Ứng dụng mặc định → Điện thoại") }
                }
                OptionCard(
                    on = isApp, title = "Của Danh bạ số", sub = "Vuốt để nghe, nút Loa to, ghi số khi gọi",
                    modifier = Modifier.weight(1f), preview = { PhonePreview(app = true) }
                ) {
                    if (!isApp) runCatching { roleLauncher.launch(CallRole.requestIntent(ctx)) }
                        .onFailure { Actions.toast(ctx, "Máy này không cho đổi ứng dụng Điện thoại") }
                }
            }
            if (isApp) {
                Text(
                    "Muốn quay về màn hình gọi của máy: bấm \"Của điện thoại\", app mở Cài đặt → chọn lại app Điện thoại của máy.",
                    color = C.Sub, fontSize = 12.5.sp
                )
            }
            CardBox {
                Text("Dù chọn kiểu nào, vẫn giữ nguyên", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                KeepRow(Icons.Filled.Emergency, Color(0xFFE5484D), "Gọi khẩn cấp", "112 · 113 · 114 · 115")
                KeepRow(Icons.Filled.NotificationsActive, Color(0xFFFF8A3D), "Nhạc chuông và rung", "Do máy lo như cũ")
                KeepRow(Icons.Filled.History, Color(0xFF2F6FD6), "Lịch sử cuộc gọi", "Máy tự ghi lại")
                KeepRow(Icons.AutoMirrored.Filled.Chat, Color(0xFF1FB57A), "Zalo, Messenger", "Vẫn dùng màn hình gọi riêng của chúng")
            }
        }
    }
}

/** Một dòng "vẫn giữ nguyên": biểu tượng màu + tên + mô tả nhỏ. */
@Composable
private fun KeepRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, sub: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = C.Text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = C.Sub, fontSize = 12.5.sp)
        }
    }
}

/** Hình minh họa nhỏ màn hình cuộc gọi đến (vẽ bằng khối, không phải ảnh chụp). */
@Composable
private fun PhonePreview(app: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().height(150.dp).clip(shape)
            .background(
                if (app) Brush.verticalGradient(listOf(Color(0xFF0B2348), Color(0xFF0A1530)))
                else Brush.verticalGradient(listOf(Color(0xFF3A3F47), Color(0xFF22262C)))
            )
            .padding(10.dp)
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(if (app) Color(0xFF8D5A2B) else Color(0xFF6B7280)),
                contentAlignment = Alignment.Center
            ) { Text("B", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(60.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.85f)))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.width(40.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.4f)))
            Spacer(Modifier.weight(1f))
            if (app) {
                // Thanh vuốt: đỏ · ô trắng · xanh
                Row(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(0xFFE5484D)))
                    Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White))
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(0xFF2ECC8A)))
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Color(0xFFE5484D)))
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Color(0xFF2ECC8A)))
                }
            }
        }
    }
}

@Composable
private fun OptionCard(
    on: Boolean, title: String, sub: String, modifier: Modifier, preview: @Composable () -> Unit, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth()
                .then(if (on) Modifier.glow(shape, 10.dp, C.Green) else Modifier)
                .clip(shape).background(if (on) C.GreenBg else C.Card)
                .border(2.dp, if (on) C.Green else C.Line, shape)
                .clickable(onClick = onClick).padding(10.dp)
        ) {
            preview()
            Spacer(Modifier.height(10.dp))
            Text(title, color = if (on) C.Green else C.Text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text(sub, color = C.Sub2, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(if (on) "Đang dùng" else "Bấm để chọn", color = if (on) C.Green else C.Blue, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        // Dấu ✓ ở góc khi đang chọn
        if (on) Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape).background(C.Green),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}
