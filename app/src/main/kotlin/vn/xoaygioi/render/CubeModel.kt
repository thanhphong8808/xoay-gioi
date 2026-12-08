package vn.xoaygioi.render

import android.os.Handler
import android.os.Looper
import vn.xoaygioi.cube.AlgTools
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
    /** Mọi nước đã áp kể từ một trạng thái đã giải (null = không rõ). Dùng để "đi ngược" giải khối lớn. */
    private var trail: ArrayList<Move>? = if (initial.isSolved()) ArrayList() else null

    /** Bản sao các nước đã làm kể từ khi khối còn giải xong (null nếu không rõ). */
    fun trailSnapshot(): List<Move>? = synchronized(lock) { trail?.toList() }

    private fun addTrail(m: Move) {
        val t = trail ?: return
        t.add(m)
        if (t.size > 600) { val sim = AlgTools.simplify(t, state.n); t.clear(); t.addAll(sim) }
    }
    /** Sticker được làm nổi bật; các sticker khác tô xám. Rỗng = hiện màu bình thường. */
    @Volatile var focus: Set<Int> = emptySet(); set(v) { field = v; requestRender() }
    /** Nước sắp làm: lớp tương ứng nhấp nháy. */
    @Volatile var hint: Move? = null; set(v) { field = v; requestRender() }
    @Volatile var interactive = true
    @Volatile var speed = 1f
    /** Phóng to (>1) / thu nhỏ (<1), chỉnh bằng 2 ngón. */
    @Volatile var zoom = 1f
    /** Gọi ngay khi người chơi ra một nước (trên luồng giao diện), dùng cho tiếng xoay, rung, bấm giờ. */
    var onUserTurn: ((Move) -> Unit)? = null
    /** Góc nhìn (độ). */
    @Volatile var yaw = DEFAULT_YAW
    @Volatile var pitch = DEFAULT_PITCH
    /** Màu nền RGBA (mặc định trong suốt: nền do giao diện Compose phía sau vẽ). */
    @Volatile var background = floatArrayOf(0f, 0f, 0f, 0f)

    /** Chuyển góc nhìn mượt từ (y0, p0) tới (y1, p1). */
    class ViewAnim(val y0: Float, val y1: Float, val p0: Float, val p1: Float, val startNs: Long, val durNs: Long)
    @Volatile var viewAnim: ViewAnim? = null

    /** Xoay góc nhìn thêm [dYaw] độ quanh trục đứng và [dPitch] độ lên/xuống (khối không đổi, chỉ đổi chỗ đứng nhìn). */
    fun rotateView(dYaw: Float, dPitch: Float = 0f, durationMs: Long = 420) {
        val cur = viewAnim
        val baseYaw = cur?.y1 ?: yaw
        val basePitch = cur?.p1 ?: pitch
        viewAnim = ViewAnim(yaw, baseYaw + dYaw, pitch, (basePitch + dPitch).coerceIn(-80f, 80f), System.nanoTime(), durationMs * 1_000_000L)
        requestRender()
    }

    fun resetView() {
        // về góc gần nhất tương đương với góc chuẩn (không quay vòng dài)
        val k = Math.round((yaw - DEFAULT_YAW) / 360f)
        viewAnim = ViewAnim(yaw, DEFAULT_YAW + 360f * k, pitch, DEFAULT_PITCH, System.nanoTime(), 420_000_000L)
        zoom = 1f
        requestRender()
    }

    /** Gọi mỗi khung hình; true nếu còn đang chuyển góc nhìn. */
    internal fun stepView(nowNs: Long): Boolean {
        val a = viewAnim ?: return false
        val p = ((nowNs - a.startNs).toFloat() / a.durNs).coerceIn(0f, 1f)
        val e = p * p * (3 - 2 * p)
        yaw = a.y0 + (a.y1 - a.y0) * e
        pitch = a.p0 + (a.p1 - a.p0) * e
        if (p >= 1f) { viewAnim = null; return false }
        return true
    }

    companion object {
        const val DEFAULT_YAW = -32f
        const val DEFAULT_PITCH = 26f
    }

    var listener: Listener? = null
    internal var renderRequester: (() -> Unit)? = null

    fun requestRender() { renderRequester?.invoke() }

    val isBusy: Boolean get() = synchronized(lock) { current != null || queue.isNotEmpty() }

    /** Đặt trạng thái mới ngay (huỷ hàng đợi và animation đang chạy). [history]: các nước từ khối đã giải tới [s], nếu biết. */
    fun reset(s: CubeState, history: List<Move>? = if (s.isSolved()) emptyList() else null) {
        synchronized(lock) {
            gen++; queue.clear(); current = null; currentAnim = null; state = s
            trail = history?.let { ArrayList(it) }
        }
        requestRender()
    }

    fun enqueue(move: Move, byUser: Boolean = false) {
        if (byUser) onUserTurn?.invoke(move)
        synchronized(lock) { queue.addLast(Entry(move, byUser, gen)) }
        requestRender()
    }

    fun enqueue(moves: List<Move>) { for (m in moves) enqueue(m) }

    /** Áp ngay không animation. */
    fun applyNow(moves: List<Move>) {
        synchronized(lock) { gen++; queue.clear(); current = null; currentAnim = null; state = state.apply(moves); moves.forEach { addTrail(it) } }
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
                    addTrail(a.move)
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

    /** Số nước còn chờ (đang chạy + trong hàng đợi). */
    val pending: Int get() = synchronized(lock) { (if (current != null) 1 else 0) + queue.count { it.gen == gen } }
}
