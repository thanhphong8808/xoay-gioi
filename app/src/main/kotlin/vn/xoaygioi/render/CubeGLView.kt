package vn.xoaygioi.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Notation
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.abs
import kotlin.math.hypot

/**
 * View OpenGL hiển thị khối. Vuốt trên một mảnh = xoay lớp chứa mảnh đó theo hướng vuốt;
 * vuốt ngoài khối = xoay góc nhìn.
 */
@SuppressLint("ViewConstructor")
class CubeGLView(context: Context, val model: CubeModel) : GLSurfaceView(context) {

    private val renderer = CubeRenderer(model)

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(MsaaChooser())
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        renderer.onFrameRequest = { requestRender() }
        model.renderRequester = { requestRender() }
        contentDescription = "Khối Rubik 3D. Vuốt trên khối để xoay một lớp, vuốt ra ngoài để xoay góc nhìn."
    }

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var hit: Hit? = null
    private var decided = false
    private var orbiting = false

    private data class Hit(val face: Int, val x: Int, val y: Int, val z: Int, val point: FloatArray)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                decided = false
                hit = if (model.interactive) pick(e.x, e.y) else null
                orbiting = hit == null
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (orbiting) {
                    model.yaw = model.yaw + (e.x - lastX) * 0.35f
                    model.pitch = (model.pitch + (e.y - lastY) * 0.3f).coerceIn(-80f, 80f)
                    requestRender()
                } else if (!decided) {
                    val dx = e.x - downX; val dy = e.y - downY
                    if (hypot(dx, dy) > 18f * resources.displayMetrics.density) {
                        decided = true
                        hit?.let { h -> moveFor(h, dx, dy)?.let { model.enqueue(it, byUser = true) } }
                    }
                }
                lastX = e.x; lastY = e.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                hit = null
            }
        }
        return true
    }

    /** Bắn tia từ điểm chạm, tìm mặt và mảnh bị chạm trên hộp [-1, 1]³. */
    private fun pick(sx: Float, sy: Float): Hit? {
        val vp = FloatArray(16)
        synchronized(renderer.lastVp) { System.arraycopy(renderer.lastVp, 0, vp, 0, 16) }
        val inv = FloatArray(16)
        if (!Matrix.invertM(inv, 0, vp, 0)) return null
        val nx = 2f * sx / width - 1f
        val ny = 1f - 2f * sy / height
        val near = unproject(inv, nx, ny, -1f)
        val far = unproject(inv, nx, ny, 1f)
        val dir = FloatArray(3) { far[it] - near[it] }
        var tmin = Float.NEGATIVE_INFINITY; var tmax = Float.POSITIVE_INFINITY
        var hitAxis = -1; var hitSign = 0
        for (a in 0..2) {
            if (abs(dir[a]) < 1e-6f) { if (near[a] < -1f || near[a] > 1f) return null; continue }
            var t1 = (-1f - near[a]) / dir[a]; var t2 = (1f - near[a]) / dir[a]
            var s1 = -1
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t; s1 = 1 }
            if (t1 > tmin) { tmin = t1; hitAxis = a; hitSign = s1 }
            if (t2 < tmax) tmax = t2
        }
        if (tmin > tmax || tmax < 0 || hitAxis < 0) return null
        val p = FloatArray(3) { near[it] + dir[it] * tmin }
        val n = model.state.n
        val k = n - 1
        fun cell(v: Float) = (((v + 1f) / 2f) * n).toInt().coerceIn(0, k)
        val c = IntArray(3) { cell(p[it]) }
        c[hitAxis] = if (hitSign > 0) k else 0
        val nrm = IntArray(3); nrm[hitAxis] = hitSign
        val face = Geometry.faceFromNormal(nrm[0], nrm[1], nrm[2])
        return Hit(face, c[0], c[1], c[2], p)
    }

    private fun unproject(inv: FloatArray, x: Float, y: Float, z: Float): FloatArray {
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, inv, 0, floatArrayOf(x, y, z, 1f), 0)
        return floatArrayOf(out[0] / out[3], out[1] / out[3], out[2] / out[3])
    }

    private fun toScreen(p: FloatArray): FloatArray {
        val vp = FloatArray(16)
        synchronized(renderer.lastVp) { System.arraycopy(renderer.lastVp, 0, vp, 0, 16) }
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, vp, 0, floatArrayOf(p[0], p[1], p[2], 1f), 0)
        return floatArrayOf((out[0] / out[3] + 1f) / 2f * width, (1f - out[1] / out[3]) / 2f * height)
    }

    /** Từ mặt bị chạm và hướng vuốt trên màn hình, suy ra lớp và chiều xoay. */
    private fun moveFor(h: Hit, dx: Float, dy: Float): Move? {
        val nrm = Geometry.NORMALS[h.face]
        val normalAxis = (0..2).first { nrm[it] != 0 }
        val s0 = toScreen(h.point)
        var best = -1; var bestDot = 0f; var bestSign = 1
        val len = hypot(dx, dy)
        for (a in 0..2) {
            if (a == normalAxis) continue
            val q = h.point.copyOf(); q[a] += 0.25f
            val s1 = toScreen(q)
            val sx = s1[0] - s0[0]; val sy = s1[1] - s0[1]
            val sl = hypot(sx, sy).coerceAtLeast(1e-3f)
            val dot = (sx * dx + sy * dy) / (sl * len)
            if (abs(dot) > abs(bestDot)) { bestDot = dot; best = a; bestSign = if (dot > 0) 1 else -1 }
        }
        if (best < 0) return null
        // trục quay = pháp tuyến × hướng di chuyển
        val d = IntArray(3); d[best] = bestSign
        val axisVec = intArrayOf(nrm[1] * d[2] - nrm[2] * d[1], nrm[2] * d[0] - nrm[0] * d[2], nrm[0] * d[1] - nrm[1] * d[0])
        val axis = (0..2).first { axisVec[it] != 0 }
        val q = if (axisVec[axis] > 0) 1 else 3
        val layer = when (axis) { 0 -> h.x; 1 -> h.y; else -> h.z }
        val n = model.state.n
        return Move(axis, layer, layer, q, Notation.labelFor(n, axis, layer, layer, q))
    }

    /** Ưu tiên khử răng cưa 4x, không có thì dùng cấu hình thường. */
    private class MsaaChooser : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val withMsaa = intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 4, EGL10.EGL_NONE,
            )
            val plain = intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE,
            )
            val minimal = intArrayOf(EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
            for (attrs in listOf(withMsaa, plain, minimal)) {
                val num = IntArray(1)
                val configs = arrayOfNulls<EGLConfig>(1)
                if (egl.eglChooseConfig(display, attrs, configs, 1, num) && num[0] > 0 && configs[0] != null) return configs[0]!!
            }
            throw IllegalStateException("Không tìm được cấu hình OpenGL ES 2.0")
        }
    }
}
