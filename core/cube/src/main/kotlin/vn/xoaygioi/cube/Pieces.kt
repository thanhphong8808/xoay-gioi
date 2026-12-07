package vn.xoaygioi.cube

import vn.xoaygioi.cube.Geometry.Companion.B
import vn.xoaygioi.cube.Geometry.Companion.D
import vn.xoaygioi.cube.Geometry.Companion.F
import vn.xoaygioi.cube.Geometry.Companion.L
import vn.xoaygioi.cube.Geometry.Companion.R
import vn.xoaygioi.cube.Geometry.Companion.U

/** Vị trí các mảnh của khối n và thứ tự sticker trong từng mảnh. */
class Pieces private constructor(val n: Int) {
    val geo = Geometry.of(n)
    private val k = n - 1

    /**
     * 8 ô góc theo thứ tự Kociemba URF UFL ULB UBR DFR DLF DBL DRB.
     * Sticker xếp: mặt U/D trước, rồi theo chiều kim đồng hồ khi nhìn từ ngoài vào góc.
     */
    val corners: List<IntArray> = listOf(
        intArrayOf(U, R, F), intArrayOf(U, F, L), intArrayOf(U, L, B), intArrayOf(U, B, R),
        intArrayOf(D, F, R), intArrayOf(D, L, F), intArrayOf(D, B, L), intArrayOf(D, R, B),
    ).map { faces -> stickersOf(faces, cornerPos(faces)) }

    /**
     * 12 ô cạnh giữa (3x3, midge của 5x5) theo thứ tự Kociemba UR UF UL UB DR DF DL DB FR FL BL BR.
     * Sticker đầu nằm trên U/D (hoặc F/B với 4 cạnh tầng giữa). Rỗng với khối chẵn.
     */
    val edges: List<IntArray> = if (n % 2 == 0) emptyList() else listOf(
        intArrayOf(U, R), intArrayOf(U, F), intArrayOf(U, L), intArrayOf(U, B),
        intArrayOf(D, R), intArrayOf(D, F), intArrayOf(D, L), intArrayOf(D, B),
        intArrayOf(F, R), intArrayOf(F, L), intArrayOf(B, L), intArrayOf(B, R),
    ).map { faces -> stickersOf(faces, edgePos(faces, k / 2)) }

    /**
     * Ô wing (4x4, 5x5): mỗi cạnh có các wing ở các độ sâu khác giữa. Cặp sticker xếp theo chiều (quy tắc bàn tay phải)
     * để thứ tự không đổi khi xoay khối.
     */
    val wings: List<IntArray> = buildList {
        val pairs = listOf(
            intArrayOf(U, R), intArrayOf(U, F), intArrayOf(U, L), intArrayOf(U, B),
            intArrayOf(D, R), intArrayOf(D, F), intArrayOf(D, L), intArrayOf(D, B),
            intArrayOf(F, R), intArrayOf(F, L), intArrayOf(B, L), intArrayOf(B, R),
        )
        for (p in pairs) for (t in 1 until k) {
            if (n % 2 == 1 && t == k / 2) continue
            val pos = edgePos(p, t)
            val st = stickersOf(p, pos)
            val axis = freeAxis(p)
            val s = Integer.signum(2 * t - k)
            val n1 = Geometry.NORMALS[p[0]]; val n2 = Geometry.NORMALS[p[1]]
            val cross = intArrayOf(n1[1] * n2[2] - n1[2] * n2[1], n1[2] * n2[0] - n1[0] * n2[2], n1[0] * n2[1] - n1[1] * n2[0])
            add(if (cross[axis] * s > 0) st else intArrayOf(st[1], st[0]))
        }
    }

    /** Sticker tâm (không nằm ở rìa mặt), theo nhóm quỹ đạo: x-center, t-center, ... Tâm cố định của khối lẻ là nhóm riêng. */
    val centerOrbits: List<List<Int>> = run {
        val groups = LinkedHashMap<String, MutableList<Int>>()
        for (f in 0 until 6) for (r in 1 until k) for (c in 1 until k) {
            val a = minOf(r, k - r); val b = minOf(c, k - c)
            val key = "${minOf(a, b)}-${maxOf(a, b)}"
            groups.getOrPut(key) { ArrayList() }.add(geo.index(f, r, c))
        }
        groups.values.toList()
    }

    private fun cornerPos(faces: IntArray): IntArray {
        val p = intArrayOf(0, 0, 0)
        for (f in faces) {
            val nrm = Geometry.NORMALS[f]
            for (a in 0..2) if (nrm[a] != 0) p[a] = if (nrm[a] > 0) k else 0
        }
        return p
    }

    private fun freeAxis(faces: IntArray): Int {
        val used = BooleanArray(3)
        for (f in faces) for (a in 0..2) if (Geometry.NORMALS[f][a] != 0) used[a] = true
        return (0..2).first { !used[it] }
    }

    private fun edgePos(faces: IntArray, t: Int): IntArray {
        val p = cornerPos(faces)
        p[freeAxis(faces)] = t
        return p
    }

    private fun stickersOf(faces: IntArray, p: IntArray) = IntArray(faces.size) { geo.indexOf(faces[it], p[0], p[1], p[2]) }

    companion object {
        private val cache = HashMap<Int, Pieces>()
        @Synchronized fun of(n: Int) = cache.getOrPut(n) { Pieces(n) }
    }
}
