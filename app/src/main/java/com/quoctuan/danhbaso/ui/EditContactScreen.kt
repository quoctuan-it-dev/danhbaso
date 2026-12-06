package com.quoctuan.danhbaso.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quoctuan.danhbaso.data.AppData
import com.quoctuan.danhbaso.data.ContactItem
import com.quoctuan.danhbaso.data.SimWriteResult
import com.quoctuan.danhbaso.util.Actions
import com.quoctuan.danhbaso.util.PhoneUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thêm số mới ([existing] = null) hoặc Sửa liên hệ.
 * Hai ô "Lưu vào SIM" / "Lưu vào Gmail": bấm để chọn, cả ô viền xanh + dấu tích.
 * Nút Lưu ở góc trên bên phải.
 */
@Composable
fun EditContactScreen(
    data: AppData,
    existing: ContactItem?,
    prefillNumber: String?,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val account = data.selectedAccount
    val simOk = data.simInfo.available

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.firstPhone ?: prefillNumber ?: "") }
    val wasInGmail = existing != null && account != null && account in existing.googleAccounts
    val wasInSim = existing?.inSim == true
    var toSim by remember { mutableStateOf(if (existing == null) simOk else wasInSim) }
    var toGmail by remember { mutableStateOf(if (existing == null) account != null else wasInGmail) }
    var saving by remember { mutableStateOf(false) }

    // Tên lưu trong SIM: luôn không dấu, tự cắt cho vừa; người dùng có thể tự sửa
    val keepAccents = false
    var simCustom by remember { mutableStateOf<String?>(null) }
    var simAuto by remember { mutableStateOf("") }
    var simUsed by remember { mutableIntStateOf(0) }
    var simLimit by remember { mutableIntStateOf(14) }
    val simName = (simCustom ?: simAuto).trim()
    LaunchedEffect(name, keepAccents, toSim) {
        if (!toSim) return@LaunchedEffect
        simAuto = withContext(Dispatchers.IO) { data.simRepo.previewName(name.trim(), keepAccents) }
    }
    LaunchedEffect(simName, toSim) {
        if (!toSim) return@LaunchedEffect
        val (u, l) = withContext(Dispatchers.IO) { data.simRepo.encodedLength(simName) to data.simRepo.nameLimit() }
        simUsed = u; simLimit = l
    }

    val canSave = !saving && name.isNotBlank() && PhoneUtil.local(phone).length >= 3 &&
        (toSim || toGmail || (existing != null && !existing.simOnly))

    // Bàn phím của app (☰ → Bàn phím → Ô lưu số): 0 = đóng, 1 = đang gõ Tên, 2 = đang gõ Số
    val appKb = data.kbSaveApp
    var field by remember { mutableIntStateOf(if (appKb && existing == null) 1 else 0) }
    var nameMode by remember { mutableStateOf(KbMode.LETTERS) }
    var shiftOn by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = field != 0) { field = 0 }

    // Đầu tên hoặc ngay sau dấu cách: bàn phím tự hiện chữ IN HOA
    val autoCap = name.isEmpty() || name.endsWith(' ')
    val prefix = name.substring(0, name.lastIndexOf(' ') + 1)   // phần trước tiếng đang gõ
    val curWord = name.substring(prefix.length)

    /**
     * Gõ một chữ vào ô Tên.
     * 1. Dấu cách: thêm vào, lần gõ sau tự viết hoa.
     * 2. Chữ: viết hoa nếu đầu tiếng hoặc đang bấm ⇧; rồi thử Telex trên tiếng đang gõ
     *    (VD "nhau"+"j" → "nhạu"); không phải phím Telex thì thêm chữ như thường.
     */
    fun typeName(c: Char) {
        if (c == ' ') { if (name.isNotEmpty() && !name.endsWith(' ')) name += ' '; shiftOn = false; return }
        val ch = if (shiftOn || autoCap) c.uppercaseChar() else c
        val telexed = VnInput.telex(curWord, ch)
        name = if (telexed != null) prefix + telexed else name + ch
        shiftOn = false
    }
    // Thanh trên bàn phím: có gợi ý cả tên thì hiện gợi ý, không thì hiện thanh cam chọn dấu
    val nameSuggest = if (field == 1) VnInput.suggest(name) else null
    val nameChips = nameSuggest?.let { listOfNotNull(it.full) + it.alts } ?: emptyList()
    val accentBar = if (field == 1 && nameSuggest == null) VnInput.accentBar(curWord) else null

    // Lưu số mới mà tên đã có trong danh bạ → hỏi lại cho chắc
    var dup by remember { mutableStateOf<ContactItem?>(null) }

    fun doSaveNormal() {
        saving = true
        scope.launch {
            val msg = withContext(Dispatchers.IO) { doSave(data, existing, name.trim(), phone.trim(), toSim, toGmail, wasInSim, wasInGmail, simName.ifEmpty { name.trim() }) }
            saving = false
            Actions.toast(ctx, msg)
            onSaved()
        }
    }

    fun save() {
        if (existing == null) {
            val same = data.contactByName(name)
            if (same != null) {
                if (same.phones.any { PhoneUtil.key(it) == PhoneUtil.key(phone) }) {
                    Actions.toast(ctx, "\"${same.name}\" đã có số này rồi")
                    return
                }
                dup = same
                return
            }
        }
        doSaveNormal()
    }

    /** Xử lý lựa chọn trong cửa sổ trùng tên: 0 = thay số cũ, 1 = thêm số, giữ cả hai. */
    fun resolveDup(c: ContactItem, mode: Int) {
        dup = null
        saving = true
        scope.launch {
            val msg = withContext(Dispatchers.IO) { saveIntoExisting(data, c, phone.trim(), replace = mode == 0) }
            saving = false
            Actions.toast(ctx, msg)
            onSaved()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Đóng", tint = C.Text) }
            Text(if (existing == null) "Thêm số mới" else "Sửa liên hệ", color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Button(
                onClick = { save() }, enabled = canSave, shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = C.Blue, contentColor = C.OnBlue,
                    disabledContainerColor = C.Card2, disabledContentColor = C.Sub
                ),
                contentPadding = PaddingValues(horizontal = 18.dp)
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = C.OnBlue)
                else Text("Lưu", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(88.dp).clip(CircleShape).background(C.Search), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Person, null, tint = C.Sub, modifier = Modifier.size(44.dp))
                }
            }
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = C.Text, unfocusedTextColor = C.Text,
                focusedBorderColor = C.Blue, unfocusedBorderColor = C.Border,
                focusedContainerColor = C.Card, unfocusedContainerColor = C.Card,
            )
            if (appKb) {
                KbField(name, "Tên", focused = field == 1, onClick = { field = 1 }, label = "Tên", modifier = Modifier.fillMaxWidth())
                KbField(
                    if (phone.isEmpty()) "" else PhoneUtil.pretty(phone), "Số điện thoại", focused = field == 2, onClick = { field = 2 },
                    label = "Số điện thoại", modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Tên") }, singleLine = true,
                    // Tự viết hoa chữ đầu mỗi từ: gõ "anh hai" -> "Anh Hai"
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = fieldColors
                )
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, label = { Text("Số điện thoại") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = fieldColors
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lưu vào ", color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("(bấm vào ô để chọn hoặc bỏ chọn)", color = C.Sub, fontSize = 12.sp)
            }
            SelectCard(
                selected = toSim, enabled = simOk, title = "Lưu vào SIM",
                subtitle = when {
                    !simOk -> "Không đọc được SIM trên máy này"
                    data.simInfo.free >= 0 -> "SIM 1 · còn trống ${data.simInfo.free} chỗ"
                    else -> "SIM 1"
                },
                icon = Icons.Filled.SimCard, onClick = { toSim = !toSim }
            )
            SelectCard(
                selected = toGmail, enabled = account != null, title = "Lưu vào Gmail",
                subtitle = if (account == null) "Chưa có Gmail trên máy – bấm để thêm" else "$account · đổi ở vòng tròn góc trên",
                icon = Icons.Filled.Email,
                onClick = { toGmail = !toGmail },
                subtitleClick = if (account == null) ({ Actions.addGoogleAccount(ctx) }) else null
            )
            if (!toSim && !toGmail && (existing == null || existing.simOnly)) {
                Text("Hãy chọn ít nhất một nơi để lưu", color = C.Orange, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
            }
            if (toSim && name.isNotBlank()) {
                SimNameBox(
                    full = name.trim(), simName = simName, used = simUsed, limit = simLimit,
                    custom = simCustom != null,
                    onEdit = { simCustom = com.quoctuan.danhbaso.util.TextUtil.removeDiacritics(it) },
                    gmail = toGmail,
                )
            }
        }
        // Bàn phím của app
        if (appKb && field != 0) {
            if (field == 1) AppKeyboard(
                scale = data.kbScale, mode = nameMode, onMode = { nameMode = it },
                onKey = { typeName(it) }, onBackspace = { name = name.dropLast(1) }, onClear = { name = "" },
                onDone = { field = 0 }, doneLabel = "Xong",
                accent = accentBar,
                onShape = { ch -> name = prefix + VnInput.pickShape(curWord, ch) },
                onTone = { ch -> name = prefix + VnInput.pickTone(curWord, ch) },
                suggestions = nameChips, firstIsMain = nameSuggest?.full != null,
                onSuggestion = { i ->
                    val ns = nameSuggest
                    if (ns != null) name = if (i == 0 && ns.full != null) ns.full
                    else prefix + nameChips.getOrElse(i) { curWord }
                },
                showShift = true, upper = shiftOn || autoCap, onShift = { shiftOn = !shiftOn },
            ) else AppKeyboard(
                scale = data.kbScale, mode = KbMode.NUMBERS, onMode = {},
                onKey = { c -> if (c != '+' || phone.isEmpty()) phone += c },
                onBackspace = { phone = phone.dropLast(1) }, onClear = { phone = "" },
                onDone = { field = 0 }, doneLabel = "Xong", showPlus = true, showTabs = false,
            )
        }
    }

    dup?.let { c ->
        DuplicateNameDialog(
            contact = c, newNumber = phone.trim(),
            onReplace = { resolveDup(c, 0) },
            onAddBoth = { resolveDup(c, 1) },
            onSaveNew = { dup = null; doSaveNormal() },
            onCancel = { dup = null },
        )
    }
}

/**
 * Ô "Trong SIM sẽ lưu thành": xem trước tên trong SIM, bộ đếm, bấm để tự sửa,
 * SIM luôn lưu không dấu. Chỉ đổi tên trong SIM, Gmail vẫn giữ tên có dấu đầy đủ.
 */
@Composable
private fun SimNameBox(
    full: String, simName: String, used: Int, limit: Int, custom: Boolean,
    onEdit: (String) -> Unit, gmail: Boolean,
) {
    var editing by remember { mutableStateOf(false) }
    val cut = !custom && simName != com.quoctuan.danhbaso.util.TextUtil.removeDiacritics(full).trim()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
            .border(1.dp, if (cut) C.Orange else C.Border, RoundedCornerShape(14.dp)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Trong SIM sẽ lưu thành:", color = C.Sub, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("$used/$limit", color = if (used > limit) C.Red else C.Sub, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        if (editing) {
            OutlinedTextField(
                value = simName, onValueChange = { onEdit(it.take(30)) }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = C.Text, unfocusedTextColor = C.Text,
                    focusedBorderColor = C.Blue, unfocusedBorderColor = C.Border,
                ),
                trailingIcon = {
                    Text("Xong", color = C.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { editing = false }.padding(8.dp))
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Bg).clickable { editing = true }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(simName.ifEmpty { "—" }, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("Sửa", color = C.Blue, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("SIM luôn lưu không dấu, đọc được trên mọi máy.", color = C.Sub, fontSize = 12.sp)
        when {
            used > limit -> Text("Tên quá dài, SIM sẽ cắt bớt cho vừa.", color = C.Red, fontSize = 12.sp)
            custom -> Text("✔ Tên trong SIM do bạn đặt.", color = C.Green, fontSize = 12.sp)
            cut -> Text("⚠️ Tên dài nên bị cắt. Bấm vào tên để tự đặt tên ngắn hơn.", color = C.Orange, fontSize = 12.sp)
        }
        Text(
            if (gmail) "Gmail vẫn lưu tên có dấu đầy đủ: $full"
            else "Chưa chọn Gmail nên máy này sẽ hiện tên trong SIM (không dấu).",
            color = C.Sub, fontSize = 12.sp
        )
    }
}

/** Cửa sổ hỏi khi lưu số mới với tên đã có. */
@Composable
private fun DuplicateNameDialog(
    contact: ContactItem, newNumber: String,
    onReplace: () -> Unit, onAddBoth: () -> Unit, onSaveNew: () -> Unit, onCancel: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        containerColor = C.Nav,
        title = { Text("\"${contact.name}\" đã có trong danh bạ", color = C.Text, fontSize = 20.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Số cũ: " + contact.phones.joinToString(", ") { PhoneUtil.pretty(it) },
                    color = C.Sub2, fontSize = 15.sp
                )
                Text("Số mới: " + PhoneUtil.pretty(newNumber), color = C.Green, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                DupOption("Thay số cũ bằng số mới", "Khi người đó đổi số", onReplace)
                DupOption("Thêm số mới, giữ cả 2 số", "Người đó có nhiều số", onAddBoth)
                DupOption("Lưu thành người khác", "Trùng tên nhưng khác người", onSaveNew)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onCancel) { Text("Hủy", color = C.Sub2) } }
    )
}

@Composable
private fun DupOption(title: String, sub: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
            .glowBorder(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(title, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(sub, color = C.Sub, fontSize = 13.sp)
    }
}

/**
 * Lưu số mới vào người đã có (chạy nền).
 * [replace] = true: thay số đầu tiên bằng số mới; false: thêm số mới, giữ số cũ.
 */
private fun saveIntoExisting(data: AppData, c: ContactItem, phone: String, replace: Boolean): String {
    val old = c.firstPhone
    if (c.simOnly) {
        // Người chỉ có trong SIM: SIM mỗi dòng 1 số
        if (replace) data.simRepo.deleteNumber(old)
        val r = data.simRepo.insert(c.name, phone)
        return if (r == SimWriteResult.OK || r == SimWriteResult.SHORTENED)
            (if (replace) "Đã đổi số của ${c.name} trong SIM" else "Đã thêm số cho ${c.name} trong SIM")
        else "Không ghi được SIM"
    }
    val ok = if (replace) data.contactsRepo.updateNameAndNumber(c.id, c.name, old, phone)
    else data.contactsRepo.addPhoneToContact(c.id, phone, data.selectedAccount)
    if (replace && c.inSim) {
        data.simRepo.deleteNumber(old)
        data.simRepo.insert(c.name, phone)
    }
    return when {
        !ok -> "Không lưu được, hãy thử lại"
        replace -> "Đã đổi số của ${c.name}"
        else -> "Đã thêm số mới cho ${c.name}"
    }
}

/** Thực hiện lưu (chạy nền). Trả về câu thông báo. */
private fun doSave(
    data: AppData, existing: ContactItem?, name: String, phone: String,
    toSim: Boolean, toGmail: Boolean, wasInSim: Boolean, wasInGmail: Boolean,
    simName: String = name,
): String {
    val account = data.selectedAccount
    val notes = ArrayList<String>()
    fun simInsert() {
        when (data.simRepo.insert(simName, phone)) {
            SimWriteResult.OK -> notes += "SIM"
            SimWriteResult.SHORTENED -> notes += "SIM (tên rút gọn)"
            SimWriteResult.FULL -> notes += "SIM đầy, chưa lưu"
            SimWriteResult.NO_SIM -> notes += "không thấy SIM"
            SimWriteResult.ERROR -> notes += "máy không cho ghi SIM"
        }
    }

    if (existing == null) {
        if (toGmail && account != null) {
            notes += if (data.contactsRepo.insertGoogle(account, name, listOf(phone), false)) "Gmail" else "lỗi lưu Gmail"
        }
        if (toSim) simInsert()
        return "Đã lưu: " + notes.joinToString(", ")
    }

    val old = existing.firstPhone
    val changed = name != existing.name || PhoneUtil.key(phone) != PhoneUtil.key(old)

    if (existing.simOnly) {
        if (toSim && changed) {
            data.simRepo.deleteNumber(old); simInsert()
        } else if (!toSim) data.simRepo.deleteNumber(old)
        if (toGmail && account != null) {
            notes += if (data.contactsRepo.insertGoogle(account, name, listOf(phone), false)) "Gmail" else "lỗi lưu Gmail"
        }
        return "Đã cập nhật " + notes.joinToString(", ")
    }

    if (changed) data.contactsRepo.updateNameAndNumber(existing.id, name, old, phone)
    // Gmail
    if (account != null) {
        if (toGmail && !wasInGmail) {
            notes += if (data.contactsRepo.insertGoogle(account, name, listOf(phone), existing.starred)) "thêm vào Gmail" else "lỗi lưu Gmail"
        } else if (!toGmail && wasInGmail) {
            data.contactsRepo.deleteFromAccount(existing.id, account)
            notes += "bỏ khỏi Gmail"
        }
    }
    // SIM
    if (toSim && !wasInSim) simInsert()
    else if (!toSim && wasInSim) {
        data.simRepo.deleteNumber(old); notes += "bỏ khỏi SIM"
    } else if (toSim && changed) {
        data.simRepo.deleteNumber(old); simInsert()
    }
    return if (notes.isEmpty()) "Đã lưu thay đổi" else "Đã lưu thay đổi: " + notes.joinToString(", ")
}
