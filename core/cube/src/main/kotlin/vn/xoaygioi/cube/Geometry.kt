package vn.xoaygioi.cube

/**
 * Hình học khối NxN.
 *
 * Mặt theo thứ tự U R F D L B (giống chuỗi facelet của Kociemba/min2phase).
 * Chỉ số sticker = face * n * n + row * n + col, row/col nhìn thẳng vào mặt từ ngoài vào:
 *  - U: hàng 0 sát B, cột 0 sát L      - D: hàng 0 sát F, cột 0 sát L
 *  - R: hàng 0 sát U, cột 0 sát F      - L: hàng 0 sát U, cột 0 sát B
 *  - F: hàng 0 sát U, cột 0 sát L      - B: hàng 0 sát U, cột 0 sát R
 * Toạ độ mảnh x (trái→phải), y (dưới→trên), z (sau→trước), mỗi trục 0..n-1.
 */
class Geometry private constructor(val n: Int) {
    val k = n - 1
    val faceSize = n * n
    val size = 6 * faceSize

    /** Toạ độ mảnh chứa sticker i. */
    val px = IntArray(size)
    val py = IntArray(size)
    val pz = IntArray(size)

    private val permCache = java.util.concurrent.ConcurrentHashMap<Long, IntArray>()

    init {
        for (f in 0 until 6) for (r in 0 until n) for (c in 0 until n) {
            val i = index(f, r, c)
            when (f) {
                U -> { px[i] = c; py[i] = k; pz[i] = r }
                R -> { px[i] = k; py[i] = k - r; pz[i] = k - c }
                F -> { px[i] = c; py[i] = k - r; pz[i] = k }
                D -> { px[i] = c; py[i] = 0; pz[i] = k - r }
                L -> { px[i] = 0; py[i] = k - r; pz[i] = c }
                else -> { px[i] = k - c; py[i] = k - r; pz[i] = 0 }
            }
        }
    }

    fun index(face: Int, row: Int, col: Int) = face * faceSize + row * n + col
    fun faceOf(i: Int) = i / faceSize
    fun rowOf(i: Int) = (i % faceSize) / n
    fun colOf(i: Int) = i % n

    /** Sticker nằm trên mặt [face] của mảnh (x, y, z). */
    fun indexOf(face: Int, x: Int, y: Int, z: Int): Int = when (face) {
        U -> index(U, z, x)
        R -> index(R, k - y, k - z)
        F -> index(F, k - y, x)
        D -> index(D, k - z, x)
        L -> index(L, k - y, z)
        else -> index(B, k - y, k - x)
    }

    /** Toạ độ dọc trục [axis] (0 = x, 1 = y, 2 = z) của sticker i. */
    fun coord(i: Int, axis: Int) = when (axis) { 0 -> px[i]; 1 -> py[i]; else -> pz[i] }

    /**
     * Hoán vị sticker khi xoay các lớp [from]..[to] dọc trục [axis] một góc quarter × 90° theo chiều dương (quy tắc bàn tay phải).
     * perm[i] = vị trí mới của sticker đang ở i.
     */
    fun permutation(axis: Int, from: Int, to: Int, quarter: Int): IntArray {
        val q = ((quarter % 4) + 4) % 4
        val key = (axis.toLong() shl 24) or (from.toLong() shl 16) or (to.toLong() shl 8) or q.toLong()
        permCache[key]?.let { return it }
        val perm = IntArray(size) { it }
        if (q != 0) for (i in 0 until size) {
            val a = coord(i, axis)
            if (a < from || a > to) continue
            var cx = 2 * px[i] - k
            var cy = 2 * py[i] - k
            var cz = 2 * pz[i] - k
            var nf = faceOf(i)
            var nx = NORMALS[nf][0]; var ny = NORMALS[nf][1]; var nz = NORMALS[nf][2]
            repeat(q) {
                when (axis) {
                    0 -> { val t = cy; cy = -cz; cz = t; val u = ny; ny = -nz; nz = u }
                    1 -> { val t = cx; cx = cz; cz = -t; val u = nx; nx = nz; nz = -u }
                    else -> { val t = cx; cx = -cy; cy = t; val u = nx; nx = -ny; ny = u }
                }
            }
            nf = faceFromNormal(nx, ny, nz)
            perm[i] = indexOf(nf, (cx + k) / 2, (cy + k) / 2, (cz + k) / 2)
        }
        permCache[key] = perm
        return perm
    }

    companion object {
        const val U = 0; const val R = 1; const val F = 2; const val D = 3; const val L = 4; const val B = 5
        const val FACE_LETTERS = "URFDLB"

        /** Pháp tuyến mỗi mặt theo thứ tự U R F D L B. */
        val NORMALS = arrayOf(
            intArrayOf(0, 1, 0), intArrayOf(1, 0, 0), intArrayOf(0, 0, 1),
            intArrayOf(0, -1, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, -1),
        )

        /** Mặt đối diện. */
        fun opposite(face: Int) = (face + 3) % 6

        fun faceFromNormal(x: Int, y: Int, z: Int): Int = when {
            y > 0 -> U; x > 0 -> R; z > 0 -> F; y < 0 -> D; x < 0 -> L; else -> B
        }

        private val cache = HashMap<Int, Geometry>()
        @Synchronized fun of(n: Int): Geometry {
            require(n in 2..7) { "Kích thước khối không hỗ trợ: $n" }
            return cache.getOrPut(n) { Geometry(n) }
        }
    }
}
