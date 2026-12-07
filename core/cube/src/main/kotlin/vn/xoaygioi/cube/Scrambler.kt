package vn.xoaygioi.cube

import kotlin.random.Random

/** Xáo trộn kiểu nước ngẫu nhiên (dùng cho 4x4, 5x5 và khi chưa có solver random-state). */
object Scrambler {

    /** Số nước mặc định giống chuẩn thi đấu. */
    fun defaultLength(n: Int) = when (n) { 2 -> 11; 3 -> 25; 4 -> 40; 5 -> 60; else -> 20 * n - 40 }

    /** Tập ký hiệu dùng khi xáo: mặt ngoài, cộng nước kép với khối lớn. */
    fun tokens(n: Int): List<String> = when {
        n <= 3 -> listOf("U", "R", "F", "D", "L", "B")
        n == 4 -> listOf("U", "R", "F", "D", "L", "B", "Uw", "Rw", "Fw")
        else -> listOf("U", "R", "F", "D", "L", "B", "Uw", "Rw", "Fw", "Dw", "Lw", "Bw")
    }

    fun randomMoves(n: Int, length: Int = defaultLength(n), rnd: Random = Random.Default): Alg {
        val base = tokens(n).map { Notation.move(it, n) }
        val out = ArrayList<Move>(length)
        while (out.size < length) {
            val m = base[rnd.nextInt(base.size)]
            val last = out.lastOrNull()
            if (last != null && last.axis == m.axis && last.from == m.from && last.to == m.to) continue
            // Không cho chuỗi cùng trục mà lớp đã xuất hiện ngay trước đó (R L R)
            if (out.size >= 2 && last!!.axis == m.axis) {
                val prev = out[out.size - 2]
                if (prev.axis == m.axis && (prev.from == m.from && prev.to == m.to)) continue
            }
            val amount = rnd.nextInt(3) + 1
            val token = tokens(n)[base.indexOf(m)] + when (amount) { 1 -> ""; 2 -> "2"; else -> "'" }
            out.add(Notation.move(token, n))
        }
        return out
    }
}
