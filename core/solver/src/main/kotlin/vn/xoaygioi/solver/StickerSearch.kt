package vn.xoaygioi.solver

import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Notation

/**
 * Tìm chuỗi nước ngắn nhất đưa một vài mảnh (theo dõi bằng một sticker của mỗi mảnh) tới vị trí đích, dùng IDA*.
 * Heuristic = khoảng cách lớn nhất của từng sticker tới đích của nó (tính trước bằng BFS trên 6n² ô), nên lời giải luôn ngắn nhất.
 * Dùng cho các bước trực giác: bông hoa, thập tự, sau này là tâm và ghép cạnh của 4x4/5x5.
 */
class StickerSearch(val n: Int, val moves: List<Move> = Notation.faceTurns(n)) {
    private val geo = Geometry.of(n)
    private val perms: Array<IntArray> = moves.map { geo.permutation(it.axis, it.from, it.to, it.quarter) }.toTypedArray()
    private val inv: Array<IntArray> = perms.map { p -> IntArray(p.size).also { q -> for (i in p.indices) q[p[i]] = i } }.toTypedArray()

    /** Khoảng cách (số nước) từ mỗi ô tới tập ô đích gần nhất. */
    fun distanceTo(goals: Set<Int>): IntArray {
        val d = IntArray(geo.size) { Int.MAX_VALUE }
        val queue = ArrayDeque<Int>()
        for (g in goals) { d[g] = 0; queue.add(g) }
        while (queue.isNotEmpty()) {
            val x = queue.removeFirst()
            for (m in inv.indices) {
                val prev = inv[m][x]
                if (d[prev] == Int.MAX_VALUE) { d[prev] = d[x] + 1; queue.add(prev) }
            }
        }
        return d
    }

    /**
     * [start]: vị trí hiện tại của các sticker theo dõi; [goals]: tập ô đích cho từng sticker.
     * Trả về chuỗi nước ngắn nhất (≤ [maxDepth]) hoặc null.
     */
    fun solve(start: IntArray, goals: List<Set<Int>>, maxDepth: Int = 10): Alg? {
        val tables = goals.map { distanceTo(it) }
        fun h(pos: IntArray): Int { var m = 0; for (i in pos.indices) { val v = tables[i][pos[i]]; if (v > m) m = v }; return m }
        val path = IntArray(maxDepth)
        var bound = h(start)
        if (bound == 0) return emptyList()
        while (bound <= maxDepth) {
            val found = dfs(start, 0, bound, -1, path, tables, ::h)
            if (found >= 0) return (0 until found).map { moves[path[it]] }
            bound++
        }
        return null
    }

    private fun dfs(pos: IntArray, depth: Int, bound: Int, last: Int, path: IntArray, tables: List<IntArray>, h: (IntArray) -> Int): Int {
        val hv = h(pos)
        if (hv == 0) return depth
        if (depth + hv > bound) return -1
        val next = IntArray(pos.size)
        for (mi in moves.indices) {
            if (last >= 0 && !allowedAfter(moves[last], moves[mi])) continue
            val p = perms[mi]
            for (i in pos.indices) next[i] = p[pos[i]]
            path[depth] = mi
            val r = dfs(next.copyOf(), depth + 1, bound, mi, path, tables, h)
            if (r >= 0) return r
        }
        return -1
    }

    /** Không xoay cùng lớp hai lần liền; với hai mặt đối diện chỉ cho một thứ tự. */
    private fun allowedAfter(prev: Move, m: Move): Boolean {
        if (prev.axis != m.axis) return true
        if (prev.from == m.from && prev.to == m.to) return false
        return m.from > prev.from
    }
}
