package vn.xoaygioi.cube

/** Biến đổi chuỗi nước đi: bỏ xoay cả khối, rút gọn, hiển thị gọn. */
object AlgTools {

    /** Ma trận quay 90° × q quanh trục dương [axis] (quy tắc bàn tay phải), dạng 3x3 số nguyên. */
    private fun rot(axis: Int, q: Int): Array<IntArray> {
        var m = arrayOf(intArrayOf(1, 0, 0), intArrayOf(0, 1, 0), intArrayOf(0, 0, 1))
        val one = when (axis) {
            0 -> arrayOf(intArrayOf(1, 0, 0), intArrayOf(0, 0, -1), intArrayOf(0, 1, 0))
            1 -> arrayOf(intArrayOf(0, 0, 1), intArrayOf(0, 1, 0), intArrayOf(-1, 0, 0))
            else -> arrayOf(intArrayOf(0, -1, 0), intArrayOf(1, 0, 0), intArrayOf(0, 0, 1))
        }
        repeat(((q % 4) + 4) % 4) { m = mul(one, m) }
        return m
    }

    private fun mul(a: Array<IntArray>, b: Array<IntArray>) = Array(3) { i -> IntArray(3) { j -> (0 until 3).sumOf { a[i][it] * b[it][j] } } }

    /**
     * Viết lại thuật toán không còn x/y/z: mỗi nước sau một lần xoay cả khối được đổi sang mặt tương ứng khi cầm khối
     * ở hướng ban đầu. Tác dụng lên khối giống hệt bản gốc, chỉ khác hướng cầm ở cuối.
     */
    fun stripRotations(alg: Alg, n: Int): Alg {
        // rho: hướng hiện tại của khối so với ban đầu (khối đã bị xoay bởi rho)
        var rho = rot(0, 0)
        val out = ArrayList<Move>()
        for (m in alg) {
            if (m.isRotation(n)) { rho = mul(rot(m.axis, m.quarter), rho); continue }
            // hướng trục của nước này trong khung ban đầu = rho^T · e_axis
            var b = 0; var s = 1
            for (j in 0 until 3) if (rho[m.axis][j] != 0) { b = j; s = rho[m.axis][j] }
            val nm = if (s > 0) Move(b, m.from, m.to, m.quarter, "")
            else Move(b, n - 1 - m.to, n - 1 - m.from, (4 - m.quarter) % 4, "")
            out.add(nm.copy(label = Notation.labelFor(n, nm.axis, nm.from, nm.to, nm.quarter)))
        }
        return out
    }

    fun hasRotation(alg: Alg, n: Int) = alg.any { it.isRotation(n) }

    /** Gộp các nước liền nhau trên cùng lớp (R R → R2, R R' → bỏ). */
    fun simplify(alg: Alg, n: Int): Alg {
        val out = ArrayList<Move>()
        for (m in alg) {
            val last = out.lastOrNull()
            if (last != null && last.axis == m.axis && last.from == m.from && last.to == m.to) {
                out.removeAt(out.size - 1)
                val q = (last.quarter + m.quarter) % 4
                if (q != 0) out.add(Move(m.axis, m.from, m.to, q, Notation.labelFor(n, m.axis, m.from, m.to, q)))
            } else if (m.quarter % 4 != 0) out.add(m)
        }
        return out
    }

    /** Nhãn gọn cho khối 3x3: Rw → r (cách viết quen thuộc trên các bảng công thức). */
    fun pretty(label: String, n: Int): String {
        if (n != 3 || !label.contains('w')) return label
        val i = label.indexOf('w')
        return label.substring(0, i).lowercase() + label.substring(i + 1)
    }

    fun prettyText(alg: Alg, n: Int) = alg.joinToString(" ") { pretty(it.label, n) }

    /** Các tâm (khối lẻ) có ở đúng chỗ ban đầu không: thuật toán không làm lệch hướng cầm. */
    fun keepsCenters(alg: Alg, n: Int): Boolean {
        if (n % 2 == 0) return true
        val s = CubeState.solved(n).apply(alg)
        val c = n / 2
        return (0 until 6).all { f -> s[s.geo.index(f, c, c)] == f }
    }
}
