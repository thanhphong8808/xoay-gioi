package vn.xoaygioi.render

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.Matrix
import android.os.SystemClock
import android.view.MotionEvent
import android.view.TextureView
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Notation
import kotlin.math.abs
import kotlin.math.hypot

/**
 * View OpenGL hiển thị khối, dùng TextureView (hiển thị đúng trong vùng cuộn và trên mọi phiên bản Android,
 * không làm đen nền như SurfaceView trên Android cũ).
 * Vuốt trên một mảnh = xoay lớp chứa mảnh đó theo hướng vuốt; vuốt ngoài khối = xoay góc nhìn.
 */
@SuppressLint("ViewConstructor")
class CubeGLView(context: Context, val model: CubeModel) : TextureView(context), TextureView.SurfaceTextureListener {

    private val renderer = CubeRenderer(model)
    private var thread: RenderThread? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
        renderer.onFrameRequest = { thread?.request() }
        model.renderRequester = { thread?.request() }
        contentDescription = "Khối Rubik 3D. Vuốt trên khối để xoay một lớp. Vuốt ra ngoài khối hoặc dùng hai ngón để xoay góc nhìn. Chạm đúp để về góc nhìn chuẩn."
    }

    fun requestRender() { thread?.request() }
    fun onResume() { thread?.request() }
    fun onPause() {}

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        thread = RenderThread(st).also { it.resize(w, h); it.start() }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { thread?.resize(w, h) }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        thread?.finish(); thread = null
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    /** Luồng vẽ riêng với EGL14: chỉ vẽ khi có yêu cầu hoặc đang có animation (tối đa ~60 khung/giây). */
    private inner class RenderThread(private val st: SurfaceTexture) : Thread("cube-gl") {
        private val lock = Object()
        private var running = true
        private var dirty = true
        private var width = 1
        private var height = 1
        private var sizeChanged = true

        fun request() = synchronized(lock) { dirty = true; lock.notifyAll() }
        fun resize(w: Int, h: Int) = synchronized(lock) { width = w; height = h; sizeChanged = true; dirty = true; lock.notifyAll() }
        fun finish() {
            synchronized(lock) { running = false; lock.notifyAll() }
            try { join(1500) } catch (_: InterruptedException) {}
        }

        override fun run() {
            val dpy: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(dpy, ver, 0, ver, 1)) return
            val config = chooseConfig(dpy) ?: return
            val ctx: EGLContext = EGL14.eglCreateContext(dpy, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            var surf: EGLSurface = EGL14.eglCreateWindowSurface(dpy, config, st, intArrayOf(EGL14.EGL_NONE), 0)
            if (surf == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(dpy, surf, surf, ctx)) {
                EGL14.eglDestroyContext(dpy, ctx); EGL14.eglTerminate(dpy); return
            }
            renderer.onSurfaceCreated(null, null)
            var last = 0L
            try {
                while (true) {
                    var resized = false
                    var w = 0; var h = 0
                    synchronized(lock) {
                        while (running && !dirty) lock.wait()
                        if (!running) return
                        dirty = false
                        if (sizeChanged) { sizeChanged = false; resized = true; w = width; h = height }
                    }
                    if (resized) {
                        // Bề mặt EGL giữ kích thước cũ khi view đổi cỡ (xoay ngang/dọc): tạo lại theo kích thước mới
                        st.setDefaultBufferSize(w, h)
                        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                        EGL14.eglDestroySurface(dpy, surf)
                        surf = EGL14.eglCreateWindowSurface(dpy, config, st, intArrayOf(EGL14.EGL_NONE), 0)
                        if (surf == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(dpy, surf, surf, ctx)) return
                        renderer.onSurfaceChanged(null, w, h)
                    }
                    val wait = 16 - (SystemClock.uptimeMillis() - last)
                    if (wait > 0) Thread.sleep(wait)
                    last = SystemClock.uptimeMillis()
                    renderer.onDrawFrame(null)
                    EGL14.eglSwapBuffers(dpy, surf)
                }
            } catch (_: InterruptedException) {
            } finally {
                EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(dpy, surf)
                EGL14.eglDestroyContext(dpy, ctx)
                EGL14.eglTerminate(dpy)
            }
        }

        /** Ưu tiên khử răng cưa 4x, không có thì dùng cấu hình thường. */
        private fun chooseConfig(dpy: EGLDisplay): EGLConfig? {
            val base = intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            )
            val tries = listOf(
                base + intArrayOf(EGL14.EGL_SAMPLE_BUFFERS, 1, EGL14.EGL_SAMPLES, 4, EGL14.EGL_NONE),
                base + intArrayOf(EGL14.EGL_NONE),
                intArrayOf(EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE),
            )
            for (attrs in tries) {
                val configs = arrayOfNulls<EGLConfig>(1)
                val num = IntArray(1)
                if (EGL14.eglChooseConfig(dpy, attrs, 0, configs, 0, 1, num, 0) && num[0] > 0 && configs[0] != null) return configs[0]
            }
            return null
        }
    }

    // ------------------------------------------------------------------ chạm và vuốt

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var hit: Hit? = null
    private var decided = false
    private var orbiting = false

    private data class Hit(val face: Int, val x: Int, val y: Int, val z: Int, val point: FloatArray)

    private var moved = false
    private var lastTapMs = 0L
    private var startSpan = 0f
    private var startZoom = 1f

    /** Khoảng cách giữa 2 ngón đầu tiên (bỏ qua ngón đang nhấc lên). */
    private fun span(e: MotionEvent, skip: Int = -1): Float {
        val idx = (0 until e.pointerCount).filter { it != skip }
        if (idx.size < 2) return 0f
        return hypot(e.getX(idx[0]) - e.getX(idx[1]), e.getY(idx[0]) - e.getY(idx[1]))
    }

    /** Điểm giữa các ngón đang chạm (xoay bằng 2 ngón). */
    private fun cx(e: MotionEvent): Float { var x = 0f; for (i in 0 until e.pointerCount) x += e.getX(i); return x / e.pointerCount }
    private fun cy(e: MotionEvent): Float { var y = 0f; for (i in 0 until e.pointerCount) y += e.getY(i); return y / e.pointerCount }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val slop = 18f * resources.displayMetrics.density
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                decided = false; moved = false
                hit = if (model.interactive) pick(e.x, e.y) else null
                orbiting = hit == null
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Ngón thứ hai: luôn chuyển sang xoay góc nhìn (nếu chưa kịp xoay lớp)
                if (!decided) { decided = true; hit = null; orbiting = true }
                lastX = cx(e); lastY = cy(e); moved = true
                startSpan = span(e); startZoom = model.zoom
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // tính lại điểm giữa không gồm ngón vừa nhấc, tránh góc nhìn bị giật
                var x = 0f; var y = 0f; var c = 0
                for (i in 0 until e.pointerCount) if (i != e.actionIndex) { x += e.getX(i); y += e.getY(i); c++ }
                if (c > 0) { lastX = x / c; lastY = y / c }
                startSpan = span(e, e.actionIndex); startZoom = model.zoom
            }
            MotionEvent.ACTION_MOVE -> {
                val x = cx(e); val y = cy(e)
                if (hypot(e.x - downX, e.y - downY) > slop) moved = true
                if (orbiting) {
                    model.viewAnim = null
                    model.yaw = model.yaw + (x - lastX) * 0.35f
                    model.pitch = (model.pitch + (y - lastY) * 0.3f).coerceIn(-80f, 80f)
                    if (e.pointerCount >= 2 && startSpan > slop) {
                        model.zoom = (startZoom * span(e) / startSpan).coerceIn(0.6f, 1.8f)
                    }
                    requestRender()
                } else if (!decided) {
                    val dx = e.x - downX; val dy = e.y - downY
                    if (hypot(dx, dy) > slop) {
                        decided = true
                        hit?.let { h -> moveFor(h, dx, dy)?.let { model.enqueue(it, byUser = true) } }
                    }
                }
                lastX = x; lastY = y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                hit = null
                if (e.actionMasked == MotionEvent.ACTION_UP && !moved) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastTapMs < 320) { model.resetView(); lastTapMs = 0 } else lastTapMs = now
                }
            }
        }
        return true
    }

    private fun currentVp(): FloatArray {
        val vp = FloatArray(16)
        synchronized(renderer.lastVp) { System.arraycopy(renderer.lastVp, 0, vp, 0, 16) }
        return vp
    }

    /** Bắn tia từ điểm chạm, tìm mặt và mảnh bị chạm trên hộp [-1, 1]³. */
    private fun pick(sx: Float, sy: Float): Hit? {
        val inv = FloatArray(16)
        if (!Matrix.invertM(inv, 0, currentVp(), 0)) return null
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
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, currentVp(), 0, floatArrayOf(p[0], p[1], p[2], 1f), 0)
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
}
