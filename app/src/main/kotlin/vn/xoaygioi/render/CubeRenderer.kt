package vn.xoaygioi.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.Geometry
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Vẽ khối NxN bằng OpenGL ES 2.0: thân mảnh màu đen, sticker bo góc, ánh sáng đơn giản, animation xoay lớp. */
class CubeRenderer(private val model: CubeModel) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPos = 0; private var aNormal = 0
    private var uMvp = 0; private var uModel = 0; private var uColor = 0
    private lateinit var bodyBuf: FloatBuffer
    private var bodyCount = 0
    private lateinit var stickerBuf: FloatBuffer
    private var stickerCount = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val tmp = FloatArray(16)
    private val tmp2 = FloatArray(16)
    private val mdl = FloatArray(16)
    private val mvp = FloatArray(16)
    private val anim = FloatArray(16)
    private val faceRot = Array(6) { FloatArray(16) }

    @Volatile var width = 1; private set
    @Volatile var height = 1; private set
    /** Ma trận view-projection mới nhất (dùng cho chọn mảnh khi chạm). */
    val lastVp = FloatArray(16)

    var onFrameRequest: (() -> Unit)? = null

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = buildProgram(VERTEX, FRAGMENT)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        buildMeshes()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        for (f in 0 until 6) {
            val m = faceRot[f]
            when (f) {
                Geometry.F -> Matrix.setIdentityM(m, 0)
                Geometry.B -> Matrix.setRotateM(m, 0, 180f, 0f, 1f, 0f)
                Geometry.R -> Matrix.setRotateM(m, 0, 90f, 0f, 1f, 0f)
                Geometry.L -> Matrix.setRotateM(m, 0, -90f, 0f, 1f, 0f)
                Geometry.U -> Matrix.setRotateM(m, 0, -90f, 1f, 0f, 0f)
                else -> Matrix.setRotateM(m, 0, 90f, 1f, 0f, 0f)
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = max(1, w); height = max(1, h)
        GLES20.glViewport(0, 0, width, height)
        projZoom = -1f
    }

    private var projZoom = -1f

    private fun updateProjection() {
        val z = model.zoom.coerceIn(0.5f, 2f)
        if (z == projZoom) return
        projZoom = z
        val aspect = width.toFloat() / height
        val dist = 7f
        val t = 2.4f / dist / min(aspect, 1f) / z
        val fovY = Math.toDegrees(2.0 * atan(t.toDouble())).toFloat()
        Matrix.perspectiveM(proj, 0, fovY, aspect, 0.5f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val (state, a, p) = model.frame(now)
        val viewMoving = model.stepView(now)
        updateProjection()
        val bg = model.background
        GLES20.glClearColor(bg[0], bg[1], bg[2], if (bg.size > 3) bg[3] else 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val dist = 7f
        val yaw = Math.toRadians(model.yaw.toDouble()); val pitch = Math.toRadians(model.pitch.toDouble())
        val ex = (dist * cos(pitch) * sin(-yaw)).toFloat()
        val ey = (dist * sin(pitch)).toFloat()
        val ez = (dist * cos(pitch) * cos(-yaw)).toFloat()
        Matrix.setLookAtM(view, 0, ex, ey, ez, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        synchronized(lastVp) { System.arraycopy(vp, 0, lastVp, 0, 16) }

        GLES20.glUseProgram(program)
        val n = state.n
        val k = n - 1
        val geo = Geometry.of(n)
        val cell = 2f / n

        // Ma trận animation của lớp đang xoay
        if (a != null) {
            val q = a.move.quarter % 4
            val deg = when (q) { 1 -> 90f; 2 -> 180f; 3 -> -90f; else -> 0f }
            val e = p * p * (3 - 2 * p)
            val ax = floatArrayOf(0f, 0f, 0f); ax[a.move.axis] = 1f
            Matrix.setRotateM(anim, 0, deg * e, ax[0], ax[1], ax[2])
        }
        fun inMoving(x: Int, y: Int, z: Int): Boolean {
            if (a == null) return false
            val c = when (a.move.axis) { 0 -> x; 1 -> y; else -> z }
            return c in a.move.from..a.move.to
        }
        fun center(i: Int) = (2 * i - k) / n.toFloat()

        // Thân mảnh
        bind(bodyBuf)
        GLES20.glUniform4f(uColor, 0.07f, 0.07f, 0.08f, 1f)
        for (x in 0..k) for (y in 0..k) for (z in 0..k) {
            val inner = x in 1 until k && y in 1 until k && z in 1 until k
            if (inner && a == null) continue
            Matrix.setIdentityM(mdl, 0)
            Matrix.translateM(mdl, 0, center(x), center(y), center(z))
            Matrix.scaleM(mdl, 0, cell * 0.985f, cell * 0.985f, cell * 0.985f)
            draw(mdl, inMoving(x, y, z), bodyCount)
        }

        // Sticker
        bind(stickerBuf)
        val focus = model.focus
        val hint = model.hint
        val pulse = 0.5f + 0.5f * sin(SystemClock.uptimeMillis() / 180.0).toFloat()
        val rgb = FloatArray(3)
        for (i in 0 until geo.size) {
            val x = geo.px[i]; val y = geo.py[i]; val z = geo.pz[i]
            val f = geo.faceOf(i)
            val argb = CubeColors.ARGB[state[i]]
            rgb[0] = ((argb shr 16) and 0xFF) / 255f; rgb[1] = ((argb shr 8) and 0xFF) / 255f; rgb[2] = (argb and 0xFF) / 255f
            if (focus.isNotEmpty() && i !in focus) {
                // mảnh không cần chú ý: xám trầm, giữ chút sắc để vẫn nhận ra màu
                val lum = 0.3f * rgb[0] + 0.59f * rgb[1] + 0.11f * rgb[2]
                for (c in 0..2) rgb[c] = 0.17f + 0.18f * lum + 0.12f * rgb[c]
            }
            if (hint != null) {
                val coord = when (hint.axis) { 0 -> x; 1 -> y; else -> z }
                if (coord in hint.from..hint.to) for (c in 0..2) rgb[c] = rgb[c] * (0.78f + 0.22f * pulse) + 0.12f * pulse
            }
            GLES20.glUniform4f(uColor, rgb[0], rgb[1], rgb[2], 1f)
            Matrix.setIdentityM(tmp, 0)
            Matrix.translateM(tmp, 0, center(x), center(y), center(z))
            Matrix.multiplyMM(tmp2, 0, tmp, 0, faceRot[f], 0)
            Matrix.translateM(tmp2, 0, 0f, 0f, cell * 0.5f + 0.004f)
            Matrix.scaleM(tmp2, 0, cell * 0.88f, cell * 0.88f, 1f)
            draw(tmp2, inMoving(x, y, z), stickerCount)
        }

        if (a != null || hint != null || viewMoving || model.hasWork()) onFrameRequest?.invoke()
    }

    private fun draw(m: FloatArray, moving: Boolean, count: Int) {
        val model4 = if (moving) FloatArray(16).also { Matrix.multiplyMM(it, 0, anim, 0, m, 0) } else m
        Matrix.multiplyMM(mvp, 0, vp, 0, model4, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model4, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    private fun bind(buf: FloatBuffer) {
        buf.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, buf)
        GLES20.glEnableVertexAttribArray(aPos)
        buf.position(3)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, buf)
        GLES20.glEnableVertexAttribArray(aNormal)
    }

    private fun buildMeshes() {
        // Khối lập phương đơn vị [-0.5, 0.5]
        val v = ArrayList<Float>()
        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f), floatArrayOf(1f, 0f, 0f),
            floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f),
        )
        for (nrm in faces) {
            // hai trục tiếp tuyến u, w với u × w = nrm để mặt quay ra ngoài
            val u = if (nrm[1] != 0f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(-nrm[2], 0f, nrm[0])
            val w = floatArrayOf(nrm[1] * u[2] - nrm[2] * u[1], nrm[2] * u[0] - nrm[0] * u[2], nrm[0] * u[1] - nrm[1] * u[0])
            fun corner(su: Float, sw: Float) = floatArrayOf(
                nrm[0] * 0.5f + u[0] * su * 0.5f + w[0] * sw * 0.5f,
                nrm[1] * 0.5f + u[1] * su * 0.5f + w[1] * sw * 0.5f,
                nrm[2] * 0.5f + u[2] * su * 0.5f + w[2] * sw * 0.5f,
            )
            val c = listOf(corner(-1f, -1f), corner(1f, -1f), corner(1f, 1f), corner(-1f, 1f))
            for (idx in intArrayOf(0, 1, 2, 0, 2, 3)) { v.addAll(c[idx].toList()); v.addAll(nrm.toList()) }
        }
        bodyCount = v.size / 6
        bodyBuf = toBuffer(v)

        // Sticker bo góc: quạt tam giác trên mặt phẳng z = 0, pháp tuyến +z
        val s = ArrayList<Float>()
        val pts = ArrayList<FloatArray>()
        val r = 0.16f; val h = 0.5f
        val corners = arrayOf(floatArrayOf(h - r, h - r, 0f), floatArrayOf(-(h - r), h - r, 90f), floatArrayOf(-(h - r), -(h - r), 180f), floatArrayOf(h - r, -(h - r), 270f))
        for (c in corners) for (j in 0..6) {
            val ang = Math.toRadians((c[2] + j * 15.0))
            pts.add(floatArrayOf(c[0] + r * cos(ang).toFloat(), c[1] + r * sin(ang).toFloat()))
        }
        for (j in pts.indices) {
            val p1 = pts[j]; val p2 = pts[(j + 1) % pts.size]
            s.addAll(listOf(0f, 0f, 0f, 0f, 0f, 1f))
            s.addAll(listOf(p1[0], p1[1], 0f, 0f, 0f, 1f))
            s.addAll(listOf(p2[0], p2[1], 0f, 0f, 0f, 1f))
        }
        stickerCount = s.size / 6
        stickerBuf = toBuffer(s)
    }

    private fun toBuffer(list: List<Float>): FloatBuffer =
        ByteBuffer.allocateDirect(list.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(list.toFloatArray()); position(0) }

    private fun buildProgram(vs: String, fs: String): Int {
        fun shader(type: Int, src: String): Int {
            val sh = GLES20.glCreateShader(type)
            GLES20.glShaderSource(sh, src)
            GLES20.glCompileShader(sh)
            val ok = IntArray(1)
            GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "Shader lỗi: " + GLES20.glGetShaderInfoLog(sh) }
            return sh
        }
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(p)
        return p
    }

    companion object {
        private const val VERTEX = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            void main() {
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        private const val FRAGMENT = """
            precision mediump float;
            uniform vec4 uColor;
            varying vec3 vNormal;
            void main() {
                vec3 l1 = normalize(vec3(-0.35, 0.85, 0.6));
                vec3 l2 = normalize(vec3(0.6, 0.2, 0.75));
                float d = 0.66 + 0.28 * max(dot(vNormal, l1), 0.0) + 0.30 * max(dot(vNormal, l2), 0.0);
                gl_FragColor = vec4(min(uColor.rgb * d, vec3(1.0)), uColor.a);
            }
        """
    }
}
