package com.quoctuan.danhbaso.ui

import androidx.compose.animation.AnimatedVisibility
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quoctuan.danhbaso.call.GroupCall
import com.quoctuan.danhbaso.data.AppData
import com.quoctuan.danhbaso.data.ContactItem
import com.quoctuan.danhbaso.data.GroupInfo
import com.quoctuan.danhbaso.util.PhoneUtil
import com.quoctuan.danhbaso.util.TextUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FAM_A = Color(0xFFFF8A3D)
private val FAM_B = Color(0xFFF2557A)
private val CALL_A = Color(0xFF55E39A)
private val CALL_B = Color(0xFF1AA95E)

/** Tên nhóm "Gia đình" (không phân biệt dấu, hoa thường). */
private fun isFamily(title: String) = TextUtil.removeDiacritics(title).lowercase().trim() == "gia dinh"

/** Tên hiển thị: nếu tên chỉ là dãy số thì cho hiện đẹp như số điện thoại. */
private fun displayName(c: ContactItem): String =
    if (c.name.isNotBlank() && c.name.all { it.isDigit() || it == ' ' || it == '+' || it == '-' || it == '.' }) PhoneUtil.pretty(c.name) else c.name

/**
 * Chọn người để gọi nhóm (tối đa 5). [preselect] = chọn sẵn (VD thành viên của một nhóm).
 * Trên cùng là các nhóm đã lưu; nhóm "Gia đình" luôn đứng đầu, bấm là gọi cả nhà.
 */
@Composable
fun GroupCallPickScreen(data: AppData, preselect: List<Long>, title: String?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { data.reloadGroups() }

    val people = remember(data.visibleContacts) { data.visibleContacts.filter { it.phones.isNotEmpty() } }
    var chosen by remember { mutableStateOf(preselect.filter { id -> people.any { it.id == id } }.take(GroupCall.MAX_PEOPLE)) }
    var callTitle by remember { mutableStateOf(title) }
    var query by remember { mutableStateOf("") }
    // Đang chọn người cho nhóm Gia đình (nhóm còn trống)
    var familyMode by remember { mutableStateOf(false) }
    var familyPick by remember { mutableStateOf(emptyList<Long>()) }
    var showSave by remember { mutableStateOf(false) }
    // Dòng kết quả hiện trong trang (không dùng hộp Toast đen)
    var result by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(result) { if (result != null) { delay(4500.milliseconds); result = null } }

    val family: GroupInfo? = data.groups.firstOrNull { isFamily(it.title) }
    fun membersOf(g: GroupInfo?): List<ContactItem> {
        if (g == null) return emptyList()
        val ids = data.groupMembers[g.id] ?: emptySet()
        return people.filter { it.id in ids }
    }
    val familyMembers = membersOf(family)
    val otherGroups = data.groups.filter { !isFamily(it.title) }

    fun startCall(list: List<ContactItem>, t: String?) {
        val err = GroupCall.start(ctx, t, list.map { displayName(it) to it.phones.first() })
        if (err != null) result = err else onBack()
    }

    /** Bấm gọi một nhóm đã lưu. */
    fun callGroup(t: String, list: List<ContactItem>) {
        when {
            list.isEmpty() -> result = "Nhóm $t chưa có ai có số điện thoại"
            list.size <= GroupCall.MAX_PEOPLE -> startCall(list, t)
            else -> {
                // Quá 5 người: chọn sẵn 5 người đầu để bỏ bớt / đổi người rồi bấm Gọi
                chosen = list.take(GroupCall.MAX_PEOPLE).map { it.id }
                callTitle = t
                result = "Nhóm $t có ${list.size} người, mỗi lần gọi tối đa ${GroupCall.MAX_PEOPLE}. Đã chọn sẵn ${GroupCall.MAX_PEOPLE} người, đổi lại rồi bấm Gọi."
            }
        }
    }

    /** Lưu những người [ids] vào nhóm tên [name] (tạo nhóm nếu chưa có). */
    fun saveGroup(name: String, ids: List<Long>, after: () -> Unit = {}) {
        val acc = data.selectedAccount
        if (acc == null) { result = "Chưa chọn Gmail nên chưa lưu nhóm được"; return }
        scope.launch {
            val (ok, skipped) = withContext(Dispatchers.IO) {
                val gid = data.groups.firstOrNull { it.title.equals(name, ignoreCase = true) || (isFamily(name) && isFamily(it.title)) }?.id
                    ?: data.groupsRepo.create(acc, name)
                if (gid == null) 0 to ids.size
                else {
                    val have = data.groupMembers[gid] ?: emptySet()
                    var ok = 0
                    var skipped = 0
                    for (id in ids) {
                        val c = people.firstOrNull { it.id == id } ?: continue
                        when {
                            id in have -> ok++
                            c.simOnly -> skipped++
                            data.groupsRepo.addMember(id, gid, acc) -> ok++
                            else -> skipped++
                        }
                    }
                    ok to skipped
                }
            }
            data.reloadGroups()
            result = buildString {
                append("Đã lưu $ok người vào nhóm $name")
                if (skipped > 0) append(" · $skipped người chỉ có trong SIM hoặc Gmail khác nên chưa thêm được")
            }
            after()
        }
    }

    val shown = remember(people, query) {
        if (query.isBlank()) people else {
            val q = TextUtil.removeDiacritics(query).lowercase().trim()
            val qd = query.filter { it.isDigit() }
            people.filter { it.searchKey.contains(q) || (qd.isNotEmpty() && it.digits.contains(qd)) }
        }
    }
    val picked = if (familyMode) familyPick else chosen

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 100.dp)) {
            item { TopBar(if (familyMode) "Chọn người cho Gia đình" else "Gọi nhóm", onBack = { if (familyMode) familyMode = false else onBack() }) }
            item {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, null, tint = C.Sub2)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Tìm người liên hệ", color = C.Sub, fontSize = 15.sp)
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = TextStyle(color = C.Text, fontSize = 15.sp), cursorBrush = SolidColor(C.Blue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            // Kết quả (lưu nhóm, lỗi gọi…)
            item {
                AnimatedVisibility(result != null) {
                    Text(
                        result ?: "", color = C.Text, fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)).background(C.GreenBg).padding(12.dp)
                    )
                }
            }
            if (!familyMode) {
                item { SectionLabel() }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            GroupPill(
                                name = "Gia đình", sub = if (familyMembers.isEmpty()) "Chưa có ai" else "${familyMembers.size} người",
                                family = true, empty = familyMembers.isEmpty()
                            ) {
                                if (familyMembers.isEmpty()) {
                                    familyMode = true
                                    familyPick = emptyList()
                                } else callGroup("Gia đình", familyMembers)
                            }
                        }
                        items(otherGroups, key = { it.id }) { g ->
                            val list = membersOf(g)
                            GroupPill(name = g.title, sub = "${list.size} người", family = false, empty = list.isEmpty()) {
                                callGroup(g.title, list)
                            }
                        }
                        item {
                            Box(
                                Modifier.height(46.dp).clip(RoundedCornerShape(23.dp))
                                    .dashedBorder(C.Green.copy(alpha = 0.7f), 23.dp)
                                    .clickable {
                                        if (chosen.isEmpty()) result = "Tick chọn người bên dưới trước, rồi bấm Tạo nhóm để lưu"
                                        else showSave = true
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("＋ Tạo nhóm", color = C.Green, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                // Dải người đã chọn
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ĐÃ CHỌN ${chosen.size}/${GroupCall.MAX_PEOPLE}", color = C.Sub2, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp, modifier = Modifier.weight(1f))
                        if (chosen.isNotEmpty()) Text(
                            "Bỏ chọn hết", color = C.Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { chosen = emptyList(); callTitle = null }.padding(4.dp)
                        )
                    }
                }
                item {
                    Row(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(C.Green.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (k in 0 until GroupCall.MAX_PEOPLE) {
                            val c = chosen.getOrNull(k)?.let { id -> people.firstOrNull { it.id == id } }
                            Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (c != null) {
                                    Box {
                                        Avatar(c.name, 42.dp, letter = c.letter)
                                        Box(
                                            Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(18.dp).clip(CircleShape)
                                                .background(C.Sub2).clickable { chosen = chosen - c.id },
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Filled.Close, "Bỏ chọn", tint = Color.White, modifier = Modifier.size(12.dp)) }
                                    }
                                    Text(displayName(c), color = C.Text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                } else {
                                    Box(Modifier.size(42.dp).dashedBorder(C.Sub.copy(alpha = 0.5f), 21.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(FAM_A.copy(alpha = 0.12f)).padding(14.dp)
                    ) {
                        Text("Chọn người cho nhóm Gia đình", color = Color(0xFFC0561C), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Tick những người trong nhà rồi bấm Lưu. Lần sau chỉ cần bấm Gia đình là gọi cả nhà.",
                            color = Color(0xFFC0561C), fontSize = 13.sp
                        )
                    }
                }
            }
            // Danh sách liên hệ, chia theo chữ cái
            val sections = shown.groupBy { it.letter }
            for ((letter, list) in sections) {
                item(key = "h_$letter") {
                    Text(letter, color = C.Green, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = 22.dp, top = 10.dp, bottom = 4.dp))
                }
                items(list, key = { it.id }) { c ->
                    val on = c.id in picked
                    val first = c == list.first()
                    val last = c == list.last()
                    val shape = RoundedCornerShape(
                        topStart = if (first) 18.dp else 0.dp, topEnd = if (first) 18.dp else 0.dp,
                        bottomStart = if (last) 18.dp else 0.dp, bottomEnd = if (last) 18.dp else 0.dp
                    )
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            Modifier.fillMaxWidth().clip(shape)
                                .background(if (on) C.Green.copy(alpha = 0.10f) else C.Card)
                                .clickable {
                                    if (familyMode) {
                                        familyPick = if (on) familyPick - c.id else familyPick + c.id
                                    } else chosen = when {
                                        on -> chosen - c.id
                                        chosen.size >= GroupCall.MAX_PEOPLE -> {
                                            result = "Mỗi lần gọi nhóm tối đa ${GroupCall.MAX_PEOPLE} người"; chosen
                                        }
                                        else -> chosen + c.id
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(c.name, 40.dp, letter = c.letter)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(displayName(c), color = C.Text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(PhoneUtil.pretty(c.phones.first()), color = C.Sub2, fontSize = 12.5.sp)
                            }
                            Box(
                                Modifier.size(26.dp).clip(RoundedCornerShape(9.dp))
                                    .background(if (on) C.Green else Color.Transparent)
                                    .border(2.dp, if (on) C.Green else C.TickOff, RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Sub.copy(alpha = 0.10f)))
                    }
                }
            }
        }

        // Nút dưới cùng
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, C.Bg, C.Bg)))
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (familyMode) {
                BigButton(
                    text = if (familyPick.isEmpty()) "Chọn người trong nhà" else "Lưu vào Gia đình (${familyPick.size})",
                    icon = Icons.Filled.Home, colors = listOf(FAM_A, FAM_B), enabled = familyPick.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    saveGroup("Gia đình", familyPick) { familyMode = false; familyPick = emptyList() }
                }
            } else {
                // Lưu nhóm
                Column(
                    Modifier.size(58.dp).clip(CircleShape).background(C.Card)
                        .border(1.5.dp, if (chosen.isEmpty()) C.Line else C.Green, CircleShape)
                        .clickable(enabled = chosen.isNotEmpty()) { showSave = true },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Add, null, tint = if (chosen.isEmpty()) C.Sub else C.Green, modifier = Modifier.size(20.dp))
                    Text("Lưu nhóm", color = if (chosen.isEmpty()) C.Sub else C.Green, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(10.dp))
                BigButton(
                    text = if (chosen.isEmpty()) "Chọn người để gọi" else "Gọi nhóm ${chosen.size} người",
                    icon = Icons.Filled.Call, colors = listOf(CALL_A, CALL_B), enabled = chosen.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    startCall(chosen.mapNotNull { id -> people.firstOrNull { it.id == id } }, callTitle)
                }
            }
        }
    }

    if (showSave) SaveGroupDialog(
        names = chosen.mapNotNull { id -> people.firstOrNull { it.id == id }?.let { displayName(it) } },
        onDismiss = { showSave = false },
        onSave = { name ->
            showSave = false
            saveGroup(name, chosen)
            callTitle = name
        }
    )
}

@Composable
private fun SectionLabel() {
    Text("NHÓM CỦA BẠN", color = C.Sub2, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp,
        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp))
}

/** Viên nhóm nhỏ: tên + số người, nút gọi tròn bên phải. */
@Composable
private fun GroupPill(name: String, sub: String, family: Boolean, empty: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(23.dp)
    Row(
        Modifier.height(46.dp)
            .then(if (family) Modifier.glow(shape, 6.dp, FAM_B) else Modifier)
            .clip(shape)
            .then(
                if (family) Modifier.background(Brush.linearGradient(listOf(FAM_A, FAM_B)))
                else Modifier.background(C.Card).border(1.dp, C.Line, shape)
            )
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (family) {
                    Icon(Icons.Filled.Home, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(name, color = if (family) Color.White else C.Text, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
            }
            Text(sub, color = if (family) Color.White.copy(alpha = 0.9f) else C.Sub, fontSize = 11.sp, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (family) Color.White else C.Green.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (family && empty) Icons.Filled.Add else Icons.Filled.Call, null,
                tint = if (family) FAM_B else C.Green, modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Nút to bo tròn có màu chuyển. */
@Composable
private fun BigButton(
    text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, colors: List<Color>,
    enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(29.dp)
    Row(
        modifier.height(58.dp)
            .then(if (enabled) Modifier.glow(shape, 10.dp, colors.last()) else Modifier)
            .clip(shape)
            .background(if (enabled) Brush.linearGradient(colors) else Brush.linearGradient(listOf(C.Sub, C.Sub)))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Hộp "Lưu thành nhóm": đặt tên hoặc chọn nhanh. */
@Composable
private fun SaveGroupDialog(names: List<String>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Nav,
        title = { Text("Lưu thành nhóm", color = C.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(names.joinToString(", ") + " · ${names.size} người", color = C.Sub2, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp))
                        .border(2.dp, C.Green, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (name.isEmpty()) Text("Tên nhóm", color = C.Sub, fontSize = 16.sp)
                    BasicTextField(
                        value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                        textStyle = TextStyle(color = C.Text, fontSize = 16.sp), cursorBrush = SolidColor(C.Green),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (q in listOf("Gia đình", "Bạn bè", "Công ty")) {
                        val on = name == q
                        Text(
                            q, color = if (on) Color.White else C.Text, fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (on) FAM_B else C.Card)
                                .clickable { name = q }.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Nhóm lưu vào Gmail đang dùng, xem được ở Danh bạ → nhóm.", color = C.Sub, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim()) }, enabled = name.isNotBlank()) {
                Text("Lưu nhóm", color = if (name.isNotBlank()) C.Green else C.Sub, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = C.Sub2) } }
    )
}
