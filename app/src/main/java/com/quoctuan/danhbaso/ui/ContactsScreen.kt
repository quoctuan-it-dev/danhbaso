package com.quoctuan.danhbaso.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quoctuan.danhbaso.data.AppData
import com.quoctuan.danhbaso.data.ContactItem
import com.quoctuan.danhbaso.util.Actions
import com.quoctuan.danhbaso.util.TextUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Màn Danh bạ: vòng tròn Gmail góc trên, Yêu thích, danh sách theo chữ cái. */
@Composable
fun ContactsScreen(
    data: AppData,
    focusSearch: Boolean,
    onOpen: (ContactItem) -> Unit,
    onAdd: () -> Unit,
    onChanged: () -> Unit,
    onGroupCall: (List<Long>, String?) -> Unit = { _, _ -> },
    onSearchMode: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var showAccounts by remember { mutableStateOf(false) }
    var showAddFav by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val appKb = data.kbSearchApp
    // Đang tìm: ẩn thanh dưới, nút +, nhóm, Yêu thích để chỗ xem tên rộng hơn
    var searching by rememberSaveable { mutableStateOf(false) }
    // Bàn phím của app đang mở
    var kbOpen by remember { mutableStateOf(false) }
    var kbMode by remember { mutableStateOf(KbMode.LETTERS) }
    fun startSearch() {
        searching = true
        if (appKb) kbOpen = true else runCatching { focus.requestFocus() }
    }
    fun endSearch() {
        searching = false; kbOpen = false; query = ""
        focusManager.clearFocus()
    }
    LaunchedEffect(focusSearch) { if (focusSearch) startSearch() }
    LaunchedEffect(searching) { onSearchMode(searching) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onSearchMode(false) } }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Lướt danh sách → bàn phím tự hạ xuống (chữ đã gõ vẫn giữ)
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && searching) { kbOpen = false; focusManager.clearFocus() }
    }

    var showCreateGroup by remember { mutableStateOf(false) }

    // Chọn nhiều: giữ tay vào một người để bắt đầu chọn
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val selecting = selected.isNotEmpty()
    var bulkDelete by remember { mutableStateOf(false) }
    var bulkGroup by remember { mutableStateOf(false) }
    fun toggle(id: Long) { selected = if (id in selected) selected - id else selected + id }
    androidx.activity.compose.BackHandler(enabled = selecting) { selected = emptySet() }
    androidx.activity.compose.BackHandler(enabled = searching && !selecting) { if (kbOpen) kbOpen = false else endSearch() }
    // Nhóm đang lọc (null = Tất cả)
    var groupSel by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(data.groups) { if (groupSel != null && data.groups.none { it.id == groupSel }) groupSel = null }
    val base = data.visibleContacts
    val list = remember(base, groupSel, data.groupMembers) {
        val sel = groupSel
        if (sel == null) base else {
            val m = data.groupMembers[sel] ?: emptySet()
            base.filter { it.id in m }
        }
    }
    val favs = remember(list) { list.filter { it.starred && !it.simOnly } }
    val filtered = remember(list, query) {
        if (query.isBlank()) list else {
            val q = TextUtil.removeDiacritics(query).lowercase().trim()
            val qd = query.filter { ch -> ch.isDigit() }
            list.filter { it.searchKey.contains(q) || (qd.isNotEmpty() && it.digits.contains(qd)) }
        }
    }
    val groups = remember(filtered) { filtered.groupBy { it.letter } }

    Box(Modifier.fillMaxSize()) {
      Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(bottom = if (searching) 16.dp else 96.dp)) {
            if (selecting) item {
                // Thanh "Đã chọn N" khi đang chọn nhiều
                Row(
                    Modifier.padding(16.dp, 12.dp, 16.dp, 8.dp).fillMaxWidth().heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(28.dp)).background(C.BlueBg).glowBorder(RoundedCornerShape(28.dp)).padding(start = 4.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.IconButton(onClick = { selected = emptySet() }) {
                        Icon(Icons.Filled.Close, "Bỏ chọn", tint = C.Text)
                    }
                    Text("Đã chọn ${selected.size}", color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        if (selected.size == filtered.size) "Bỏ chọn hết" else "Chọn tất cả",
                        color = C.Blue, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                            selected = if (selected.size == filtered.size) emptySet() else filtered.map { it.id }.toSet()
                        }.padding(8.dp)
                    )
                }
            } else item {
                val pill = RoundedCornerShape(28.dp)
                Row(
                    Modifier.padding(16.dp, 12.dp, 16.dp, 8.dp).fillMaxWidth().heightIn(min = 56.dp)
                        .clip(pill).background(C.Search)
                        .then(if (searching) Modifier.border(2.dp, C.Green, pill) else Modifier.glowBorder(pill))
                        .then(if (appKb) Modifier.clickable { startSearch() } else Modifier)
                        .padding(start = if (searching) 4.dp else 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (searching) {
                        androidx.compose.material3.IconButton(onClick = { endSearch() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Thoát tìm kiếm", tint = C.Text)
                        }
                    } else {
                        Icon(Icons.Filled.Search, null, tint = C.Sub2)
                        Spacer(Modifier.width(12.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        if (appKb) {
                            // Bàn phím của app: ô chữ tự vẽ, không bật bàn phím điện thoại
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (query.isEmpty() && !kbOpen) Text("Tìm trong ${list.size} liên hệ", color = C.Sub, fontSize = 16.sp, maxLines = 1)
                                else Text(query, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.StartEllipsis)
                                if (kbOpen) {
                                    val blink = androidx.compose.animation.core.rememberInfiniteTransition(label = "c")
                                    val a by blink.animateFloat(1f, 0f, androidx.compose.animation.core.infiniteRepeatable(
                                        androidx.compose.animation.core.tween(530), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
                                    Box(Modifier.padding(start = 1.dp).width(2.dp).height(22.dp).alpha(a).background(C.Green))
                                }
                            }
                        } else {
                            if (query.isEmpty()) Text("Tìm trong ${list.size} liên hệ", color = C.Sub, fontSize = 16.sp, maxLines = 1)
                            BasicTextField(
                                value = query, onValueChange = { query = it }, singleLine = true,
                                textStyle = TextStyle(color = C.Text, fontSize = 16.sp),
                                cursorBrush = SolidColor(C.Blue),
                                modifier = Modifier.fillMaxWidth().focusRequester(focus)
                                    .onFocusChanged { if (it.isFocused) searching = true }
                            )
                        }
                    }
                    if (searching) {
                        if (query.isNotEmpty()) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(C.Card2).clickable { query = "" },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Filled.Close, "Xóa chữ", tint = C.Sub2, modifier = Modifier.size(18.dp)) }
                        }
                    } else {
                        // Vòng tròn tài khoản Gmail
                        val acc = data.selectedAccount
                        Box(
                            Modifier.size(44.dp).glow(CircleShape, 10.dp).clip(CircleShape).background(if (acc != null) avatarColor(acc) else C.Card2)
                                .border(2.dp, C.accent, CircleShape).clickable { showAccounts = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(acc?.take(1)?.uppercase() ?: "?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
            if (searching) {
                item(key = "hint") {
                    Text(
                        if (query.isBlank()) "Gõ tên hoặc số để tìm" else "${filtered.size} kết quả" + if (!kbOpen) " · bấm ô tìm để gõ tiếp" else "",
                        color = C.Sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.animateItem().padding(start = 24.dp, bottom = 4.dp)
                    )
                }
            }
            // Thanh nhóm: chỉ có khi máy có tài khoản Gmail
            if (!searching && data.selectedAccount != null) item(key = "groups") {
                // Khi bấm tìm: mờ dần rồi thu lại (animateItem), không mất cái rụp
                Box(Modifier.animateItem()) {
                    GroupBar(data, groupSel, onSelect = { groupSel = it }, onCreate = { showCreateGroup = true })
                }
            }
            if (!searching && data.selectedAccount != null) {
                groupSel?.let { gid ->
                    item {
                        GroupManageRow(data, gid, onDeleted = { groupSel = null }, onCall = { title ->
                            onGroupCall((data.groupMembers[gid] ?: emptySet()).toList(), title)
                        })
                    }
                }
            }
            if (query.isBlank() && groupSel == null && !selecting && !searching) {
                item(key = "favTitle") {
                    Row(Modifier.animateItem().fillMaxWidth().padding(20.dp, 8.dp, 20.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Yêu thích", color = C.Blue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        // Gọi nhóm: chọn nhiều người, app gọi lần lượt rồi gộp
                        Row(
                            Modifier.clip(RoundedCornerShape(14.dp)).background(C.Green.copy(alpha = 0.14f))
                                .clickable { onGroupCall(emptyList(), null) }.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Groups, null, tint = C.Green, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gọi nhóm", color = C.Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                    }
                }
                item(key = "favRow") {
                    LazyRow(Modifier.animateItem(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(favs, key = { it.id }) { f ->
                            Column(Modifier.width(66.dp).clickable { onOpen(f) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.glow(CircleShape, 10.dp).border(2.dp, C.accent, CircleShape).padding(3.dp)) {
                                    Avatar(f.name, 56.dp, letter = f.letter)
                                }
                                Gap(6)
                                Text(data.shownName(f), color = C.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        item {
                            Column(Modifier.width(66.dp).clickable { showAddFav = true }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(60.dp).clip(CircleShape).background(C.Search), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Add, "Thêm yêu thích", tint = C.Sub2)
                                }
                                Gap(6)
                                Text("Thêm", color = C.Sub, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            if (filtered.isEmpty() && data.loaded) {
                item { Text(if (query.isNotBlank()) "Không tìm thấy" else if (groupSel != null) "Nhóm này chưa có ai. Mở trang một người → bấm \"＋ Nhóm\" để thêm." else "Danh bạ trống", color = C.Sub, modifier = Modifier.padding(24.dp)) }
            }
            // Danh sách theo chữ cái, mỗi nhóm là một khối bo tròn
            for ((letter, people) in groups) {
                item(key = "L$letter") {
                    Text(letter, color = C.Sub2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 32.dp, top = 14.dp, bottom = 8.dp))
                }
                val n = people.size
                people.forEachIndexed { i, p ->
                    item(key = p.id) {
                        val big = 18.dp
                        val small = 4.dp
                        val shape = when {
                            n == 1 -> RoundedCornerShape(big)
                            i == 0 -> RoundedCornerShape(big, big, small, small)
                            i == n - 1 -> RoundedCornerShape(small, small, big, big)
                            else -> RoundedCornerShape(small)
                        }
                        Row(
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 3.dp).fillMaxWidth().clip(shape)
                                .background(if (p.id in selected) C.BlueBg else C.Card2).glowBorder(shape)
                                .combinedClickable(
                                    onClick = { if (selecting) toggle(p.id) else onOpen(p) },
                                    onLongClick = { toggle(p.id) }
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selecting) {
                                val on = p.id in selected
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape)
                                        .then(if (on) Modifier.background(C.Green) else Modifier.border(2.dp, C.TickOff, CircleShape)),
                                    contentAlignment = Alignment.Center
                                ) { if (on) Icon(Icons.Filled.Check, null, tint = C.OnGreen, modifier = Modifier.size(18.dp)) }
                                Spacer(Modifier.width(12.dp))
                            }
                            Avatar(p.name, 42.dp, letter = p.letter)
                            Spacer(Modifier.width(16.dp))
                            val hint = data.notInSimHint(p)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    data.shownName(p), color = if (hint) C.Sub else C.Text, fontSize = 17.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                if (searching) Text(com.quoctuan.danhbaso.util.PhoneUtil.pretty(p.firstPhone), color = C.Sub, fontSize = 13.sp)
                                if (hint) Text("chưa có trong SIM", color = C.Sub, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
        // Bàn phím của app khi đang tìm: trượt lên khi bấm ô tìm, trượt xuống khi lướt danh sách
        AnimatedVisibility(
            visible = searching && kbOpen && appKb && !selecting,
            enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(180)),
        ) {
            AppKeyboard(
                scale = data.kbScale, mode = kbMode, onMode = { kbMode = it },
                onKey = { query += it }, onBackspace = { query = query.dropLast(1) }, onClear = { query = "" },
                onDone = { kbOpen = false },
                suggestions = if (query.isBlank()) emptyList() else filtered.take(3).map { data.shownName(it) },
                onSuggestion = { i -> filtered.getOrNull(i)?.let { kbOpen = false; onOpen(it) } },
            )
        }
      }
        if (selecting) {
            // Thanh hành động khi đang chọn nhiều
            val chosen = list.filter { it.id in selected }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(C.Nav)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (data.selectedAccount != null) BulkAction("Thêm vào nhóm", Icons.Filled.Groups, C.Blue) { bulkGroup = true }
                BulkAction("Gửi danh thiếp", Icons.Filled.Share, C.Blue) { Actions.shareContacts(ctx, chosen) }
                BulkAction("Xóa", Icons.Filled.Delete, C.Red) { bulkDelete = true }
            }
        }
        // Nút + : thu nhỏ rồi ẩn khi đang tìm hoặc đang chọn nhiều
        AnimatedVisibility(
            visible = !selecting && !searching,
            modifier = Modifier.align(Alignment.BottomEnd),
            enter = scaleIn(tween(220)) + fadeIn(tween(220)),
            exit = scaleOut(tween(180)) + fadeOut(tween(180)),
        ) {
            Box(
                Modifier.padding(20.dp).size(62.dp)
                    .glow(RoundedCornerShape(20.dp), 16.dp).clip(RoundedCornerShape(20.dp)).background(C.accent).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Add, "Thêm liên hệ mới", tint = C.OnBlue, modifier = Modifier.size(30.dp)) }
        }
    }

    if (bulkGroup) BulkGroupDialog(data, list.filter { it.id in selected }, onDismiss = { bulkGroup = false }) {
        bulkGroup = false
        selected = emptySet()
    }
    if (bulkDelete) {
        val chosen = list.filter { it.id in selected }
        AlertDialog(
            onDismissRequest = { bulkDelete = false },
            containerColor = C.Nav,
            title = { Text("Xóa ${chosen.size} người?", color = C.Text) },
            text = {
                Text(
                    "Xóa khỏi máy, Gmail và SIM: " + chosen.take(5).joinToString(", ") { it.name } +
                        (if (chosen.size > 5) "… và ${chosen.size - 5} người khác" else "") + ". Không hoàn tác được.",
                    color = C.Sub2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    bulkDelete = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            for (c in chosen) {
                                if (!c.simOnly) data.contactsRepo.deleteContact(c.id)
                                if (c.inSim) c.phones.forEach { data.simRepo.deleteNumber(it) }
                            }
                        }
                        Actions.toast(ctx, "Đã xóa ${chosen.size} người")
                        selected = emptySet()
                        onChanged()
                    }
                }) { Text("Xóa", color = C.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { bulkDelete = false }) { Text("Hủy", color = C.Sub2) } }
        )
    }
    if (showCreateGroup) CreateGroupDialog(data, onDismiss = { showCreateGroup = false }) { groupSel = it }
    if (showAccounts) AccountSheet(data, onDismiss = { showAccounts = false }, onChanged = onChanged)
    if (showAddFav) AddFavoriteDialog(data, list.filter { !it.starred && !it.simOnly }, onDismiss = { showAddFav = false }, onChanged = onChanged)
}

/** Bảng chọn tài khoản Gmail đang dùng (mở từ vòng tròn góc trên). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(data: AppData, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var picked by remember { mutableStateOf(data.selectedAccount ?: data.accounts.firstOrNull()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.Nav) {
        AccountSheetContent(
            accounts = data.accounts, counts = data.accountCounts, picked = picked,
            onPick = { picked = it },
            onAdd = { Actions.addGoogleAccount(ctx) },
            onDone = {
                picked?.let { data.selectAccount(it) }
                onChanged()
                onDismiss()
            }
        )
    }
}

/** Nội dung bảng Gmail (tách riêng để xem được trong Preview). */
@Composable
internal fun AccountSheetContent(
    accounts: List<String>, counts: Map<String, Int>, picked: String?,
    onPick: (String) -> Unit, onAdd: () -> Unit, onDone: () -> Unit,
) {
    val green = listOf(Color(0xFF0F7A4F), Color(0xFF1FB57A), Color(0xFF5FE3A8))
    // Tài khoản khác: tài khoản có nhiều liên hệ xếp trước
    val others = accounts.filter { it != picked }.sortedByDescending { counts[it] ?: 0 }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(
                    Brush.linearGradient(listOf(Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4)))
                ),
                contentAlignment = Alignment.Center
            ) { Text("G", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.width(10.dp))
            Text("Tài khoản Gmail", color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Gap(6)
        Text("Số mới và số khôi phục sẽ lưu vào tài khoản đang dùng", color = C.Sub, fontSize = 13.sp)
        Gap(14)
        if (accounts.isEmpty()) {
            Text("Chưa có Gmail nào trên máy.", color = C.Orange, fontSize = 14.sp)
        }
        // Thẻ xanh: tài khoản đang dùng
        if (picked != null) {
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier.fillMaxWidth().glow(shape, 10.dp, Color(0xFF1FB57A)).clip(shape).background(Brush.linearGradient(green))
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(40.dp, (-50).dp).size(150.dp)
                        .border(14.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                )
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).glow(CircleShape, 6.dp, Color.White).clip(CircleShape).background(Color.White))
                        Spacer(Modifier.width(6.dp))
                        Text("ĐANG DÙNG", color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                    }
                    Gap(10)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(picked.take(1).uppercase(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(picked, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${counts[picked] ?: 0} liên hệ đã lưu", color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, null, tint = Color(0xFF14965F), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        if (others.isNotEmpty()) {
            Gap(16)
            Text("TÀI KHOẢN KHÁC TRÊN MÁY", color = C.Sub, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp,
                modifier = Modifier.padding(start = 4.dp))
            Gap(6)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card)) {
                others.forEachIndexed { idx, a ->
                    val n = counts[a] ?: 0
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(a) }.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(a, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                a, color = if (n > 0) C.Text else C.Sub2, fontSize = 14.5.sp,
                                fontWeight = if (n > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(if (n > 0) "$n liên hệ" else "Chưa có liên hệ", color = C.Sub, fontSize = 12.sp)
                        }
                        Box(Modifier.size(22.dp).border(2.dp, C.TickOff, CircleShape))
                    }
                    if (idx < others.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Sub.copy(alpha = 0.12f)))
                }
            }
        }
        Gap(10)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .dashedBorder(C.Sub.copy(alpha = 0.6f), 16.dp)
                .clickable(onClick = onAdd).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(C.Blue.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, null, tint = C.Blue)
            }
            Spacer(Modifier.width(12.dp))
            Text("Thêm tài khoản Gmail khác", color = C.Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Gap(14)
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2ECC8A), Color(0xFF13875A))))
                .clickable(onClick = onDone),
            contentAlignment = Alignment.Center
        ) { Text("Xong", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/** Viền đứt nét bo góc. */
internal fun Modifier.dashedBorder(color: Color, radius: androidx.compose.ui.unit.Dp): Modifier = this.drawBehind {
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
        width = 1.6.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()))
    )
    drawRoundRect(color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()), style = stroke)
}

@Composable
private fun AddFavoriteDialog(data: AppData, candidates: List<ContactItem>, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Nav,
        title = { Text("Thêm vào Yêu thích", color = C.Text) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(candidates, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                withContext(Dispatchers.IO) { data.contactsRepo.setStarred(c.id, true) }
                                onChanged()
                                onDismiss()
                            }
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(c.name, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(c.name, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

/** Nút trên thanh hành động khi chọn nhiều. */
@Composable
private fun BulkAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(26.dp))
        Gap(4)
        Text(text, color = color, fontSize = 13.sp)
    }
}
