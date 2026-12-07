package vn.xoaygioi.cube

/**
 * Một nước xoay: các lớp [from]..[to] dọc trục [axis] (0 = x/R, 1 = y/U, 2 = z/F),
 * quay [quarter] × 90° theo chiều dương của trục (quy tắc bàn tay phải). [label] là ký hiệu WCA để hiển thị.
 */
data class Move(val axis: Int, val from: Int, val to: Int, val quarter: Int, val label: String) {

    /** Nước xoay toàn bộ khối (x, y, z). */
    fun isRotation(n: Int) = from == 0 && to == n - 1

    fun inverse(): Move = copy(quarter = (4 - quarter) % 4, label = Notation.invertLabel(label))

    /** Hai nước có cùng tác dụng lên khối (bỏ qua nhãn). */
    fun sameEffect(o: Move) = axis == o.axis && from == o.from && to == o.to && (quarter - o.quarter) % 4 == 0

    override fun toString() = label
}

/** Chuỗi nước đi. */
typealias Alg = List<Move>

fun Alg.inverse(): Alg = asReversed().map { it.inverse() }
fun Alg.text(): String = joinToString(" ") { it.label }

/**
 * Đọc/ghi ký hiệu nước đi. Nhận cả WCA (Rw, 3Rw, x y z) lẫn SiGN (r, 2R, 3r),
 * lớp giữa M E S, ngoặc lặp `(R U R' U')3`.
 */
object Notation {

    class ParseException(message: String, val position: Int) : IllegalArgumentException(message)

    private val TOKEN = Regex("""(\d*)([URFDLBurfdlbMESxyz])(w?)(\d*)('?)(\d*)""")

    /** Trục, mặt có lớp ngoài cùng ở toạ độ lớn (true) hay nhỏ (false), dấu chiều kim đồng hồ. */
    private fun faceInfo(c: Char): Triple<Int, Boolean, Int> = when (c.uppercaseChar()) {
        'R' -> Triple(0, true, 3); 'L' -> Triple(0, false, 1)
        'U' -> Triple(1, true, 3); 'D' -> Triple(1, false, 1)
        'F' -> Triple(2, true, 3); 'B' -> Triple(2, false, 1)
        else -> error("không phải mặt: $c")
    }

    fun invertLabel(label: String): String = when {
        label.endsWith("2'") -> label.dropLast(1)
        label.endsWith("2") -> label
        label.endsWith("'") -> label.dropLast(1)
        else -> "$label'"
    }

    /** Tạo nước đi cho khối n từ ký hiệu đơn, ví dụ "R'", "Uw2", "3Rw", "2R", "M", "y'". */
    fun move(token: String, n: Int): Move {
        val m = TOKEN.matchEntire(token) ?: throw ParseException("Ký hiệu không hợp lệ: \"$token\"", 0)
        val (prefixS, letterS, wS, amountA, primeS, amountB) = m.destructured
        if (amountA.isNotEmpty() && amountB.isNotEmpty()) throw ParseException("Ký hiệu không hợp lệ: \"$token\"", 0)
        val amountS = amountA.ifEmpty { amountB }
        val amount = if (amountS.isEmpty()) 1 else amountS.toIntOrNull()
            ?: throw ParseException("Số lần quay sai: \"$token\"", 0)
        if (amount !in 1..3) throw ParseException("Số lần quay phải là 1, 2 hoặc 3: \"$token\"", 0)
        val prime = primeS.isNotEmpty()
        val letter = letterS[0]
        val k = n - 1
        val prefix = if (prefixS.isEmpty()) null else prefixS.toInt()
        val wide = wS.isNotEmpty()

        val axis: Int; val from: Int; val to: Int; val cw: Int
        when (letter) {
            'x', 'y', 'z' -> {
                if (prefix != null || wide) throw ParseException("Xoay cả khối không có tiền tố: \"$token\"", 0)
                axis = letter - 'x'; from = 0; to = k; cw = 3
            }
            'M', 'E', 'S' -> {
                if (prefix != null || wide) throw ParseException("Lớp giữa không có tiền tố: \"$token\"", 0)
                if (n < 3) throw ParseException("Khối ${n}x$n không có lớp giữa", 0)
                axis = when (letter) { 'M' -> 0; 'E' -> 1; else -> 2 }
                cw = if (letter == 'S') 3 else 1
                if (n % 2 == 1) { from = k / 2; to = k / 2 } else { from = 1; to = k - 1 }
            }
            else -> {
                val (ax, high, c) = faceInfo(letter)
                axis = ax; cw = c
                val lower = letter.isLowerCase()
                // Số lớp tính từ mặt ngoài: [depthFrom, depthTo] (1 = lớp ngoài cùng)
                val depthFrom: Int; val depthTo: Int
                when {
                    lower && n == 3 && prefix == null -> { depthFrom = 1; depthTo = 2 }  // r = R + M'
                    lower -> { depthFrom = 1; depthTo = prefix ?: 2 }                     // SiGN: 3r = 3 lớp
                    wide -> { depthFrom = 1; depthTo = prefix ?: 2 }                      // Rw, 3Rw
                    prefix != null -> { depthFrom = prefix; depthTo = prefix }            // 2R = chỉ lớp thứ 2
                    else -> { depthFrom = 1; depthTo = 1 }
                }
                if (depthTo > n || depthFrom < 1) throw ParseException("Khối ${n}x$n không có lớp này: \"$token\"", 0)
                if (high) { from = n - depthTo; to = n - depthFrom } else { from = depthFrom - 1; to = depthTo - 1 }
            }
        }
        var q = (cw * amount) % 4
        if (prime) q = (4 - q) % 4
        return Move(axis, from, to, q, canonicalLabel(token))
    }

    /** Chuẩn hoá nhãn về WCA: r → Rw, 3r → 3Rw, R2' → R2. */
    private fun canonicalLabel(token: String): String {
        val m = TOKEN.matchEntire(token) ?: return token
        val (prefixS, letterS, wS, amountA, primeS, amountB) = m.destructured
        val amount = amountA.ifEmpty { amountB }
        val letter = letterS[0]
        val base = when {
            letter in "xyzMES" -> letter.toString()
            letter.isLowerCase() -> (if (prefixS.isNotEmpty() && prefixS != "2") prefixS else "") + letter.uppercaseChar() + "w"
            wS.isNotEmpty() -> (if (prefixS == "2") "" else prefixS) + letter + "w"
            else -> prefixS + letter
        }
        return when {
            amount == "2" -> base + "2"
            amount == "3" -> if (primeS.isEmpty()) "$base'" else base
            primeS.isNotEmpty() -> "$base'"
            else -> base
        }
    }

    /** Đọc cả chuỗi thuật toán, hỗ trợ ngoặc và số lần lặp: "(R U R' U')3 F2". */
    fun parse(text: String, n: Int): Alg {
        val out = ArrayList<Move>()
        val pos = intArrayOf(0)
        parseSeq(text, n, pos, out, depth = 0)
        return out
    }

    private fun parseSeq(s: String, n: Int, pos: IntArray, out: MutableList<Move>, depth: Int) {
        while (pos[0] < s.length) {
            val c = s[pos[0]]
            when {
                c.isWhitespace() || c == ',' -> pos[0]++
                c == '(' -> {
                    val start = pos[0]
                    pos[0]++
                    val inner = ArrayList<Move>()
                    parseSeq(s, n, pos, inner, depth + 1)
                    if (pos[0] >= s.length || s[pos[0]] != ')') throw ParseException("Thiếu dấu ')' cho '(' ở vị trí ${start + 1}", start)
                    pos[0]++
                    var times = 1
                    val numStart = pos[0]
                    if (pos[0] < s.length && (s[pos[0]] == 'x' || s[pos[0]] == '×') && pos[0] + 1 < s.length && s[pos[0] + 1].isDigit()) pos[0]++
                    val digitsStart = pos[0]
                    while (pos[0] < s.length && s[pos[0]].isDigit()) pos[0]++
                    if (pos[0] > digitsStart) times = s.substring(digitsStart, pos[0]).toInt() else pos[0] = numStart
                    repeat(times) { out.addAll(inner) }
                }
                c == ')' -> {
                    if (depth == 0) throw ParseException("Thừa dấu ')' ở vị trí ${pos[0] + 1}", pos[0])
                    return
                }
                else -> {
                    val start = pos[0]
                    while (pos[0] < s.length && !s[pos[0]].isWhitespace() && s[pos[0]] !in "(),") pos[0]++
                    val token = s.substring(start, pos[0])
                    try { out.add(move(token, n)) } catch (e: ParseException) {
                        throw ParseException("${e.message} (vị trí ${start + 1})", start)
                    }
                }
            }
        }
        if (depth > 0) return
    }

    /**
     * Ký hiệu WCA cho một nước bất kỳ (dùng khi người chơi vuốt trên khối ảo).
     * Lớp ngoài → R/L/U/D/F/B, cả khối → x/y/z, lớp giữa khối lẻ → M/E/S, lớp trong → 2R, 3L...
     */
    fun labelFor(n: Int, axis: Int, from: Int, to: Int, quarter: Int): String {
        val k = n - 1
        val q = ((quarter % 4) + 4) % 4
        val hi = "RUF"[axis]; val lo = "LDB"[axis]
        fun fmt(base: String, positiveIsCw: Boolean): String {
            val cw = if (positiveIsCw) 1 else 3
            return when (q) { 2 -> base + "2"; cw -> base; else -> "$base'" }
        }
        return when {
            from == 0 && to == k -> fmt("xyz"[axis].toString(), false)
            from == to && from == k -> fmt(hi.toString(), false)
            from == to && from == 0 -> fmt(lo.toString(), true)
            to == k && from >= 1 -> fmt((if (k - from + 1 == 2) "" else "${k - from + 1}") + hi + "w", false)
            from == 0 && to <= k - 1 -> fmt((if (to + 1 == 2) "" else "${to + 1}") + lo + "w", true)
            from == to && n % 2 == 1 && from == k / 2 -> fmt("MES"[axis].toString(), axis != 2)
            from == to && from > k / 2 -> fmt("${k - from + 1}$hi", false)
            from == to -> fmt("${from + 1}$lo", true)
            else -> fmt("[$axis:$from-$to]", false)
        }
    }

    /** 18 nước mặt cơ bản của 3x3 theo thứ tự U U2 U' R R2 R' ... */
    fun faceTurns(n: Int): List<Move> = "URFDLB".flatMap { f -> listOf("$f", "${f}2", "$f'").map { move(it, n) } }
}
