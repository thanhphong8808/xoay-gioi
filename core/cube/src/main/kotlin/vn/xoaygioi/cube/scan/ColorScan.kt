package vn.xoaygioi.cube.scan

import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Nguồn điểm ảnh (khung hình camera, ảnh giả lập…). Màu trả về dạng 0xRRGGBB. */
interface PixelSource {
    val width: Int
    val height: Int
    fun rgb(x: Int, y: Int): Int
}

/** Chuyển đổi màu: RGB → HSV, RGB → CIELAB. */
object ColorMath {
    fun r(c: Int) = (c shr 16) and 0xFF
    fun g(c: Int) = (c shr 8) and 0xFF
    fun b(c: Int) = c and 0xFF
    fun pack(r: Int, g: Int, b: Int) = (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** [hue 0..360, saturation 0..1, value 0..1] */
    fun hsv(c: Int): FloatArray {
        val rf = r(c) / 255f; val gf = g(c) / 255f; val bf = b(c) / 255f
        val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf)); val d = mx - mn
        val h = when {
            d < 1e-6f -> 0f
            mx == rf -> 60f * (((gf - bf) / d) % 6f)
            mx == gf -> 60f * ((bf - rf) / d + 2f)
            else -> 60f * ((rf - gf) / d + 4f)
        }.let { if (it < 0) it + 360f else it }
        return floatArrayOf(h, if (mx <= 0f) 0f else d / mx, mx)
    }

    fun lab(c: Int): DoubleArray {
        fun lin(v: Int): Double { val x = v / 255.0; return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4) }
        val rl = lin(r(c)); val gl = lin(g(c)); val bl = lin(b(c))
        val x = (0.4124 * rl + 0.3576 * gl + 0.1805 * bl) / 0.95047
        val y = 0.2126 * rl + 0.7152 * gl + 0.0722 * bl
        val z = (0.0193 * rl + 0.1192 * gl + 0.9505 * bl) / 1.08883
        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116
        val fx = f(x); val fy = f(y); val fz = f(z)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    /**
     * Đặc trưng màu không phụ thuộc độ sáng: tỉ lệ R:G:B (sắc độ) ×100, cộng một phần nhỏ độ sáng.
     * Nhờ vậy cùng một màu chụp ở mặt sáng và mặt tối vẫn gần nhau.
     */
    fun feature(c: Int): DoubleArray {
        val r = r(c) + 1.0; val g = g(c) + 1.0; val b = b(c) + 1.0
        val sum = r + g + b
        val v = max(r, max(g, b)) / 256.0
        return doubleArrayOf(100 * r / sum, 100 * g / sum, 100 * b / sum, 6 * v)
    }

    fun distance(a: DoubleArray, b: DoubleArray): Double {
        var s = 0.0
        for (i in a.indices) { val d = a[i] - b[i]; s += d * d }
        return sqrt(s)
    }
}

/**
 * Nhận màu nhanh cho từng khung hình (để hiện lên khung và tự chụp), theo bảng màu chuẩn.
 * Trả về chỉ số màu (CubeColors) hoặc null nếu không chắc (tối, loá, không phải sticker).
 */
object LiveClassifier {
    fun classify(c: Int): Int? {
        val (h, s, v) = ColorMath.hsv(c).let { Triple(it[0], it[1], it[2]) }
        if (v < 0.16f) return null
        if (s < 0.28f) return if (v > 0.42f) CubeColors.WHITE else null
        return when {
            h < 14f || h >= 325f -> CubeColors.RED
            h < 42f -> CubeColors.ORANGE
            h < 75f -> CubeColors.YELLOW
            h < 170f -> CubeColors.GREEN
            h < 265f -> CubeColors.BLUE
            else -> null
        }
    }
}

/**
 * Lấy màu trung bình của 9 ô trong khung lưới vuông ở giữa ảnh.
 * [rotation] là độ xoay cần áp để ảnh đứng thẳng (ImageInfo.rotationDegrees của CameraX).
 * Khung lưới chiếm [GRID] chiều rộng của ảnh đứng, đặt ở chính giữa (khớp với khung vẽ trên màn hình).
 */
object FaceSampler {
    const val GRID = 0.62f

    /** Kích thước ảnh sau khi xoay đứng. */
    fun uprightSize(src: PixelSource, rotation: Int) =
        if (rotation % 180 == 0) src.width to src.height else src.height to src.width

    /** Toạ độ điểm ảnh gốc ứng với toạ độ chuẩn hoá (u, v) trên ảnh đứng. */
    fun toBuffer(src: PixelSource, rotation: Int, u: Float, v: Float): Pair<Int, Int> {
        val w = src.width; val h = src.height
        val (x, y) = when (((rotation % 360) + 360) % 360) {
            90 -> v * w to (1 - u) * h
            180 -> (1 - u) * w to (1 - v) * h
            270 -> (1 - v) * w to u * h
            else -> u * w to v * h
        }
        return x.toInt().coerceIn(0, w - 1) to y.toInt().coerceIn(0, h - 1)
    }

    /** 9 màu trung bình theo thứ tự hàng → cột (hàng 0 ở trên). */
    fun sample(src: PixelSource, rotation: Int, grid: Float = GRID): IntArray {
        val (uw, uh) = uprightSize(src, rotation)
        val sideU = grid
        val sideV = grid * uw / uh
        val u0 = 0.5f - sideU / 2; val v0 = 0.5f - sideV / 2
        val out = IntArray(9)
        val steps = 9
        for (r in 0 until 3) for (c in 0 until 3) {
            val cu = u0 + (c + 0.5f) * sideU / 3; val cv = v0 + (r + 0.5f) * sideV / 3
            val hu = 0.2f * sideU / 3; val hv = 0.2f * sideV / 3
            var sr = 0L; var sg = 0L; var sb = 0L; var cnt = 0
            for (i in 0 until steps) for (j in 0 until steps) {
                val u = cu - hu + 2 * hu * i / (steps - 1)
                val v = cv - hv + 2 * hv * j / (steps - 1)
                val (x, y) = toBuffer(src, rotation, u, v)
                val p = src.rgb(x, y)
                sr += ColorMath.r(p); sg += ColorMath.g(p); sb += ColorMath.b(p); cnt++
            }
            out[r * 3 + c] = ColorMath.pack((sr / cnt).toInt(), (sg / cnt).toInt(), (sb / cnt).toInt())
        }
        return out
    }
}

/** Thứ tự quét và hướng dẫn cầm khối cho từng mặt (cầm chuẩn: tâm trắng ở dưới, tâm xanh lá ở trước). */
object ScanPlan {
    /** Mặt cần quét ở bước i. Hàng 0 của ảnh luôn khớp hàng 0 của mặt đó trong mô hình. */
    val ORDER = intArrayOf(Geometry.F, Geometry.R, Geometry.B, Geometry.L, Geometry.U, Geometry.D)

    fun instruction(step: Int): String = when (step) {
        0 -> "Cầm khối: tâm TRẮNG ở dưới, mặt có tâm XANH LÁ hướng vào camera."
        1 -> "Xoay cả khối sang trái 1/4 vòng (trắng vẫn ở dưới): mặt tâm CAM hướng vào camera."
        2 -> "Xoay tiếp sang trái 1/4 vòng: mặt tâm XANH DƯƠNG hướng vào camera."
        3 -> "Xoay tiếp sang trái 1/4 vòng: mặt tâm ĐỎ hướng vào camera."
        4 -> "Xoay về tâm xanh lá ở trước, rồi lật mặt trên (tâm VÀNG) về phía camera. Mặt xanh lá giờ ở dưới."
        else -> "Xoay về tâm xanh lá ở trước, rồi lật mặt dưới (tâm TRẮNG) về phía camera. Mặt xanh lá giờ ở trên."
    }
}

/** Ghép 6 mặt đã chụp thành trạng thái khối. */
object ScanSolver {

    data class Result(val state: CubeState, val uncertain: Set<Int>)

    /**
     * [faces][face] = 9 màu RGB của mặt đó (theo chỉ số mặt U R F D L B).
     * Mỗi ô được gán cho một trong 6 tâm sao cho mỗi màu có đúng 9 ô (ghép cân bằng bằng thuật toán Hungarian),
     * rồi tinh chỉnh màu mẫu theo các ô đã gán (k-means có ràng buộc). Ô nằm sát ranh giới hai màu được đánh dấu "chưa chắc".
     */
    fun assemble(faces: Array<IntArray>): Result {
        require(faces.size == 6 && faces.all { it.size == 9 })
        val labs = Array(6) { f -> Array(9) { ColorMath.feature(faces[f][it]) } }
        val refs = Array(6) { f -> labs[f][4].copyOf() }
        val stickers = ArrayList<Pair<Int, Int>>() // (mặt, ô) trừ tâm
        for (f in 0 until 6) for (i in 0 until 9) if (i != 4) stickers.add(f to i)
        var assign = IntArray(48)
        repeat(4) { iter ->
            val cost = Array(48) { s -> val (f, i) = stickers[s]; DoubleArray(48) { slot -> ColorMath.distance(labs[f][i], refs[slot / 8]) } }
            val match = Hungarian.solve(cost)
            val next = IntArray(48) { match[it] / 8 }
            val changed = !next.contentEquals(assign) || iter == 0
            assign = next
            // cập nhật màu mẫu: trung bình tâm + các ô được gán (tâm được tính nặng hơn)
            for (c in 0 until 6) {
                val dim = refs[c].size
                val acc = DoubleArray(dim) { labs[c][4][it] * 3 }
                var n = 3
                for (s in 0 until 48) if (assign[s] == c) { val (f, i) = stickers[s]; for (k in 0 until dim) acc[k] += labs[f][i][k]; n++ }
                for (k in 0 until dim) refs[c][k] = acc[k] / n
            }
            if (!changed) return@repeat
        }
        val geo = Geometry.of(3)
        val colors = ByteArray(54)
        val uncertain = HashSet<Int>()
        for (f in 0 until 6) colors[geo.index(f, 1, 1)] = f.toByte()
        for (s in 0 until 48) {
            val (f, i) = stickers[s]
            val idx = geo.index(f, i / 3, i % 3)
            colors[idx] = assign[s].toByte()
            val d = (0 until 6).map { ColorMath.distance(labs[f][i], refs[it]) }
            val best = d.indices.minBy { d[it] }
            val second = d.filterIndexed { k, _ -> k != best }.min()
            if (best != assign[s] || second - d[best] < 4.0) uncertain.add(idx)
        }
        return Result(CubeState(3, colors), uncertain)
    }
}

/** Ghép cặp chi phí nhỏ nhất (thuật toán Hungarian, O(n³)). Trả về cột được gán cho mỗi hàng. */
object Hungarian {
    fun solve(cost: Array<DoubleArray>): IntArray {
        val n = cost.size
        val u = DoubleArray(n + 1); val v = DoubleArray(n + 1)
        val p = IntArray(n + 1); val way = IntArray(n + 1)
        for (i in 1..n) {
            p[0] = i
            var j0 = 0
            val minv = DoubleArray(n + 1) { Double.MAX_VALUE }
            val used = BooleanArray(n + 1)
            do {
                used[j0] = true
                val i0 = p[j0]
                var delta = Double.MAX_VALUE
                var j1 = 0
                for (j in 1..n) if (!used[j]) {
                    val cur = cost[i0 - 1][j - 1] - u[i0] - v[j]
                    if (cur < minv[j]) { minv[j] = cur; way[j] = j0 }
                    if (minv[j] < delta) { delta = minv[j]; j1 = j }
                }
                for (j in 0..n) if (used[j]) { u[p[j]] += delta; v[j] -= delta } else minv[j] -= delta
                j0 = j1
            } while (p[j0] != 0)
            do { val j1 = way[j0]; p[j0] = p[j1]; j0 = j1 } while (j0 != 0)
        }
        val ans = IntArray(n)
        for (j in 1..n) if (p[j] != 0) ans[p[j] - 1] = j - 1
        return ans
    }
}

/**
 * Ảnh giả lập một mặt khối như camera điện thoại chụp (bộ đệm nằm ngang, cần xoay 90° để đứng),
 * có ánh sáng lệch, ám màu, nhiễu, lệch vị trí nhẹ. Dùng để test và chạy thử trên máy ảo không có camera thật.
 */
class SyntheticFrame(
    state: CubeState, face: Int, rnd: kotlin.random.Random,
    val uprightW: Int = 480, val uprightH: Int = 640,
    brightness: Float = 0.6f + rnd.nextFloat() * 0.55f,
    tint: FloatArray = FloatArray(3) { 0.9f + rnd.nextFloat() * 0.2f },
    noise: Int = 14,
) : PixelSource {
    override val width = uprightH
    override val height = uprightW
    /** Ảnh đã đứng thẳng (để hiển thị). */
    val upright = IntArray(uprightW * uprightH)

    init {
        val geo = Geometry.of(3)
        val side = uprightW * FaceSampler.GRID * (0.97f + rnd.nextFloat() * 0.06f)
        val cx = uprightW / 2f + (rnd.nextFloat() - 0.5f) * uprightW * 0.03f
        val cy = uprightH / 2f + (rnd.nextFloat() - 0.5f) * uprightW * 0.03f
        val cell = side / 3
        val gap = cell * 0.08f
        val bg = ColorMath.pack(110, 104, 96)
        for (y in 0 until uprightH) for (x in 0 until uprightW) {
            val lx = x - (cx - side / 2); val ly = y - (cy - side / 2)
            var c = bg
            if (lx >= 0 && ly >= 0 && lx < side && ly < side) {
                val col = (lx / cell).toInt().coerceIn(0, 2); val row = (ly / cell).toInt().coerceIn(0, 2)
                val ix = lx - col * cell; val iy = ly - row * cell
                c = if (ix < gap || iy < gap || ix > cell - gap || iy > cell - gap) ColorMath.pack(18, 18, 20)
                else BASE[state[geo.index(face, row, col)]]
            }
            val n1 = rnd.nextInt(-noise, noise + 1); val n2 = rnd.nextInt(-noise, noise + 1); val n3 = rnd.nextInt(-noise, noise + 1)
            upright[y * uprightW + x] = ColorMath.pack(
                (ColorMath.r(c) * brightness * tint[0]).toInt() + n1,
                (ColorMath.g(c) * brightness * tint[1]).toInt() + n2,
                (ColorMath.b(c) * brightness * tint[2]).toInt() + n3,
            )
        }
    }

    /** Bộ đệm nằm ngang (rotation 90): điểm (x, y) của bộ đệm là điểm (W-1-y, x) của ảnh đứng. */
    override fun rgb(x: Int, y: Int): Int = upright[x * uprightW + (uprightW - 1 - y)]

    companion object {
        const val ROTATION = 90
        /** Màu sticker thật (theo chỉ số màu CubeColors). */
        val BASE = intArrayOf(0xF2CC1B, 0xF26A1B, 0x10A060, 0xEDEDE6, 0xC21E38, 0x1450B4)
    }
}

/** Khoảng cách tuyệt đối nhỏ dùng trong test. */
internal fun near(a: Float, b: Float, eps: Float = 1e-3f) = abs(a - b) < eps
