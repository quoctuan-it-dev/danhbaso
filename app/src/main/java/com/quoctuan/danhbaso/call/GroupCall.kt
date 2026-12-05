package com.quoctuan.danhbaso.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.TelecomManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.quoctuan.danhbaso.util.PhoneUtil

/**
 * Gọi nhóm: gọi lần lượt từng người, ai nghe máy thì tự gộp vào cuộc gọi hội nghị.
 * Không nghe sau [RING_TIMEOUT_MS] thì bỏ qua, gọi người kế. Cần nhà mạng hỗ trợ gọi hội nghị
 * và Danh bạ số phải là ứng dụng Điện thoại mặc định.
 */
object GroupCall {
    const val MAX_PEOPLE = 5
    /** Đổ chuông tối đa bao lâu (người lớn tuổi cần thời gian ra bắt máy). */
    const val RING_TIMEOUT_MS = 45_000L
    /** Sau khi bấm gọi mà máy không tạo được cuộc gọi trong khoảng này → coi như không gọi thêm được. */
    private const val PLACE_CHECK_MS = 6_000L
    /** Chờ bao lâu trước khi kết luận một người đã rời (nhà mạng gộp bằng cách tắt cuộc cũ, tạo cuộc chung mới). */
    private const val LEAVE_CHECK_MS = 3_000L

    enum class St { WAIT, RINGING, JOINED, MISSED, LEFT }

    class Member(val name: String, val number: String) {
        var status by mutableStateOf(St.WAIT)
        /** Lúc bắt đầu đổ chuông (để hiện "Đổ chuông 0:12"). */
        var ringSince by mutableStateOf(0L)
        internal var call: Call? = null
        val key: String = PhoneUtil.key(number)
    }

    /** Đang trong một cuộc gọi nhóm. */
    var active by mutableStateOf(false)
        private set
    var title by mutableStateOf("Gọi nhóm")
        private set
    val members = mutableStateListOf<Member>()
    /** Tạm dừng tự gọi người kế (sau khi bấm "Bỏ qua, nói tiếp" hoặc máy không gọi thêm được). */
    var paused by mutableStateOf(false)
        private set
    /** Thông báo ngắn hiện trên màn gọi nhóm (null = không có). */
    var notice by mutableStateOf<String?>(null)
        private set

    private var appCtx: Context? = null
    private var dialing: Member? = null
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable {
        dialing?.let { m ->
            m.call?.disconnect()
            if (m.status == St.RINGING || m.status == St.WAIT) m.status = St.MISSED
            dialing = null
            // Đợi cuộc vừa hủy tắt hẳn rồi mới gọi người kế / trả người đang chờ về nói tiếp
            handler.postDelayed({ next() }, 800)
        }
    }
    /** Bấm gọi rồi mà không thấy cuộc gọi mới → máy hoặc nhà mạng không cho gọi thêm. */
    private val placeCheck = Runnable {
        val m = dialing ?: return@Runnable
        if (m.call == null) {
            handler.removeCallbacks(timeout)
            m.status = St.MISSED
            dialing = null
            if (members.any { it.status == St.JOINED }) {
                paused = true
                notice = "Không gọi thêm được ${m.name}. Bạn vẫn nói chuyện tiếp được."
                resumeHeld()
            } else next()
        }
    }

    /** Lý do không gọi được (null = bắt đầu được). */
    fun cannotStart(ctx: Context): String? = when {
        !CallRole.isDefault(ctx) -> "Gọi nhóm cần bật ☰ → Màn hình gọi → Của Danh bạ số"
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED ->
            "Chưa cho phép app gọi điện"
        CallManager.calls.isNotEmpty() -> "Đang có cuộc gọi, kết thúc rồi hãy gọi nhóm"
        else -> null
    }

    /** Bắt đầu gọi nhóm với danh sách (tên, số). */
    fun start(ctx: Context, groupTitle: String?, people: List<Pair<String, String>>): String? {
        cannotStart(ctx)?.let { return it }
        val list = people.filter { it.second.isNotBlank() }.distinctBy { PhoneUtil.key(it.second) }.take(MAX_PEOPLE)
        if (list.isEmpty()) return "Chưa chọn ai có số điện thoại"
        appCtx = ctx.applicationContext
        members.clear()
        members.addAll(list.map { Member(it.first, it.second) })
        title = groupTitle?.takeIf { it.isNotBlank() } ?: "Gọi nhóm"
        paused = false
        notice = null
        active = true
        dialing = null
        next()
        return null
    }

    /** Gọi lại một người không nghe máy / đã rời. */
    fun retry(m: Member) {
        if (!active) return
        m.status = St.WAIT
        m.call = null
        paused = false
        notice = null
        if (dialing == null) next()
    }

    /** "Bỏ qua, nói tiếp": ngừng gọi người đang đổ chuông, trả người đang chờ về nói chuyện. */
    fun skip() {
        val m = dialing ?: return
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(placeCheck)
        dialing = null
        m.status = St.MISSED
        paused = true
        runCatching { m.call?.disconnect() }
        handler.postDelayed({ resumeHeld() }, 700)
    }

    /** Ai đang bị giữ máy trong nhóm thì cho nói tiếp. */
    private fun resumeHeld() {
        if (!active || dialing != null) return
        CallManager.calls.filter { it.parent == null && CallManager.state(it) == Call.STATE_HOLDING }
            .forEach { runCatching { it.unhold() } }
    }

    /** Cho một người rời nhóm. */
    fun kick(m: Member) {
        m.call?.disconnect()
        m.status = St.LEFT
    }

    /** Kết thúc cả nhóm / hủy đang mời. */
    fun endAll() {
        handler.removeCallbacks(timeout)
        val calls = CallManager.calls.toList()
        finish()
        calls.forEach { runCatching { it.disconnect() } }
    }

    private fun finish() {
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(placeCheck)
        active = false
        paused = false
        notice = null
        dialing = null
        members.clear()
    }

    /** Gọi người kế tiếp đang chờ. */
    private fun next() {
        if (!active || dialing != null) return
        val ctx = appCtx ?: return
        val m = (if (paused) null else members.firstOrNull { it.status == St.WAIT }) ?: run {
            // Không còn ai chờ: nếu không ai vào được thì kết thúc, còn không thì cho người đang chờ nói tiếp
            if (members.none { it.status == St.JOINED } && CallManager.calls.isEmpty()) finish()
            else resumeHeld()
            return
        }
        dialing = m
        m.status = St.RINGING
        m.ringSince = System.currentTimeMillis()
        try {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                ctx.getSystemService(TelecomManager::class.java)
                    ?.placeCall(Uri.fromParts("tel", m.number, null), Bundle())
            }
        } catch (e: Exception) {
            m.status = St.MISSED
            dialing = null
            handler.post { next() }
            return
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, RING_TIMEOUT_MS)
        handler.removeCallbacks(placeCheck)
        handler.postDelayed(placeCheck, PLACE_CHECK_MS)
    }

    // ───── Gọi từ DbsInCallService ─────

    internal fun onCallAdded(call: Call) {
        if (!active) return
        val k = PhoneUtil.key(CallManager.number(call))
        val m = dialing?.takeIf { it.key == k && it.call == null }
            ?: members.firstOrNull { it.key == k && it.call == null } ?: return
        m.call = call
        if (dialing == m) handler.removeCallbacks(placeCheck)
    }

    internal fun onStateChanged(call: Call, state: Int) {
        if (!active) return
        val m = members.firstOrNull { it.call == call } ?: return
        when (state) {
            Call.STATE_ACTIVE -> if (m.status != St.JOINED) {
                m.status = St.JOINED
                if (dialing == m) {
                    handler.removeCallbacks(timeout)
                    handler.removeCallbacks(placeCheck)
                    dialing = null
                }
                mergeInto(call)
                // Chờ gộp xong rồi gọi người kế
                handler.postDelayed({ next() }, 1500)
            }
            Call.STATE_DISCONNECTED -> onGone(m)
        }
    }

    internal fun onCallRemoved(call: Call) {
        if (!active) return
        members.firstOrNull { it.call == call }?.let { onGone(it) }
        // Cuộc gọi hội nghị bị tắt hết (bạn tắt máy) → kết thúc nhóm
        if (CallManager.calls.isEmpty() && dialing == null) finish()
    }

    private fun onGone(m: Member) {
        val gone = m.call
        m.call = null
        if (m.status == St.JOINED) {
            // Nhà mạng hay gộp bằng cách tắt cuộc riêng rồi tạo cuộc gọi chung mới:
            // chờ một chút rồi mới xem người này còn trong cuộc gọi không, tránh báo nhầm "Đã rời".
            handler.postDelayed({ checkStillIn(m, gone) }, LEAVE_CHECK_MS)
            return
        }
        val wasDialing = dialing == m
        m.status = if (m.status == St.LEFT) St.LEFT else St.MISSED
        if (wasDialing) {
            handler.removeCallbacks(timeout)
            handler.removeCallbacks(placeCheck)
            dialing = null
            handler.postDelayed({ next() }, 800)
        }
    }

    /** Sau khi cuộc riêng của [m] tắt: còn số của họ trong các cuộc gọi đang có không? */
    private fun checkStillIn(m: Member, gone: Call?) {
        if (!active || m.status != St.JOINED || m.call != null) return
        val live = CallManager.calls.filter { it != gone && CallManager.state(it) != Call.STATE_DISCONNECTED }
        // 1) Thấy lại số của họ (thường là "người con" trong cuộc gọi chung) → vẫn đang nói
        live.firstOrNull { !it.details.hasProperty(Call.Details.PROPERTY_CONFERENCE) && PhoneUtil.key(CallManager.number(it)) == m.key }
            ?.let { m.call = it; return }
        // 2) Có cuộc gọi chung nhưng nhà mạng không cho biết bên trong có ai → coi như vẫn trong nhóm
        val conf = live.firstOrNull { it.details.hasProperty(Call.Details.PROPERTY_CONFERENCE) }
        if (conf != null && conf.children.isEmpty()) return
        // 3) Không còn → đã rời
        m.status = St.LEFT
        if (CallManager.calls.isEmpty() && dialing == null) finish()
    }

    /** Gộp cuộc gọi vừa nghe máy vào cuộc đang giữ máy (hoặc vào cuộc gọi hội nghị). */
    private fun mergeInto(newCall: Call) {
        val others = CallManager.calls.filter { it != newCall && it.parent == null && CallManager.state(it) != Call.STATE_DISCONNECTED }
        val target = others.firstOrNull { CallManager.state(it) == Call.STATE_HOLDING } ?: others.firstOrNull() ?: return
        try {
            when {
                newCall.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> newCall.conference(target)
                target.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> target.conference(newCall)
                else -> {
                    // Một số nhà mạng chỉ cho gộp qua cuộc gọi hội nghị đang có
                    newCall.conference(target)
                    target.mergeConference()
                }
            }
        } catch (e: Exception) {
            // Nhà mạng không cho gộp – vẫn giữ 2 cuộc, người dùng bấm "Đổi" để nói từng người
        }
    }

    /** Tên hiển thị cho một số (nếu có trong nhóm). */
    fun nameFor(number: String): String? {
        val k = PhoneUtil.key(number)
        return members.firstOrNull { it.key == k }?.name
    }
}
