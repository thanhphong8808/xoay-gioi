package vn.xoaygioi.render

import android.os.Handler
import android.os.Looper
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Move
import java.util.ArrayDeque

/**
 * Trạng thái khối dùng chung giữa giao diện (luồng chính) và bộ vẽ OpenGL (luồng render).
 * Mọi thay đổi đi qua [lock]. Nước đi được xếp hàng và áp vào [state] khi animation kết thúc.
 */
class CubeModel(initial: CubeState) {

    fun interface Listener { fun onMoveApplied(move: Move, state: CubeState, byUser: Boolean) }

    private class Entry(val move: Move, val byUser: Boolean, val gen: Int)
    class Anim(val move: Move, val startNs: Long, val durationNs: Long)

    private val lock = Any()
    private val queue = ArrayDeque<Entry>()
    private var current: Entry? = null
    private var currentAnim: Anim? = null
    private var gen = 0
    private val main = Handler(Looper.getMainLooper())

    @Volatile var state: CubeState = initial; private set
    /** Sticker được làm nổi bật; các sticker khác tô xám. Rỗng = hiện màu bình thường. */
    @Volatile var focus: Set<Int> = emptySet(); set(v) { field = v; requestRender() }
    /** Nước sắp làm: lớp tương ứng nhấp nháy. */
    @Volatile var hint: Move? = null; set(v) { field = v; requestRender() }
    @Volatile var interactive = true
    @Volatile var speed = 1f
    /** Góc nhìn (độ). */
    @Volatile var yaw = -32f
    @Volatile var pitch = 26f
    @Volatile var background = floatArrayOf(0.95f, 0.96f, 0.98f)

    var listener: Listener? = null
    internal var renderRequester: (() -> Unit)? = null

    fun requestRender() { renderRequester?.invoke() }

    val isBusy: Boolean get() = synchronized(lock) { current != null || queue.isNotEmpty() }

    /** Đặt trạng thái mới ngay (huỷ hàng đợi và animation đang chạy). */
    fun reset(s: CubeState) {
        synchronized(lock) { gen++; queue.clear(); current = null; currentAnim = null; state = s }
        requestRender()
    }

    fun enqueue(move: Move, byUser: Boolean = false) {
        synchronized(lock) { queue.addLast(Entry(move, byUser, gen)) }
        requestRender()
    }

    fun enqueue(moves: List<Move>) { for (m in moves) enqueue(m) }

    /** Áp ngay không animation. */
    fun applyNow(moves: List<Move>) {
        synchronized(lock) { gen++; queue.clear(); current = null; currentAnim = null; state = state.apply(moves) }
        requestRender()
    }

    /** Gọi mỗi khung hình từ luồng render. Trả về ảnh chụp để vẽ: trạng thái + animation hiện tại + tiến độ 0..1. */
    internal fun frame(nowNs: Long): Triple<CubeState, Anim?, Float> {
        var applied: Entry? = null
        var newState: CubeState? = null
        val result: Triple<CubeState, Anim?, Float>
        synchronized(lock) {
            if (current == null) {
                while (queue.isNotEmpty()) {
                    val e = queue.removeFirst()
                    if (e.gen != gen) continue
                    current = e
                    val q = e.move.quarter % 4
                    val base = if (q == 2) 300_000_000L else 200_000_000L
                    currentAnim = Anim(e.move, nowNs, (base / speed.coerceIn(0.25f, 8f)).toLong())
                    break
                }
            }
            val a = currentAnim
            if (a == null) {
                result = Triple(state, null, 0f)
            } else {
                val p = ((nowNs - a.startNs).toFloat() / a.durationNs).coerceIn(0f, 1f)
                if (p >= 1f) {
                    state = state.apply(a.move)
                    applied = current; newState = state
                    current = null; currentAnim = null
                    result = Triple(state, null, 0f)
                } else {
                    result = Triple(state, a, p)
                }
            }
        }
        applied?.let { e -> val s = newState!!; main.post { listener?.onMoveApplied(e.move, s, e.byUser) } }
        return result
    }

    internal fun hasWork(): Boolean = synchronized(lock) { current != null || queue.isNotEmpty() }
}
