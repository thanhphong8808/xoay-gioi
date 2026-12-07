package vn.xoaygioi.cube

/**
 * Trạng thái khối NxN: màu của từng sticker (0..5).
 * Màu i là màu của mặt thứ i khi khối đã giải ở hướng cầm chuẩn: U vàng, R cam, F xanh lá, D trắng, L đỏ, B xanh dương
 * (cầm khối tâm trắng ở dưới, xanh lá hướng về mình).
 */
class CubeState(val n: Int, val stickers: ByteArray) {
    val geo: Geometry get() = Geometry.of(n)

    init { require(stickers.size == 6 * n * n) { "Sai số sticker" } }

    fun copy() = CubeState(n, stickers.copyOf())

    operator fun get(i: Int): Int = stickers[i].toInt()

    fun applyInPlace(m: Move) {
        if (m.quarter % 4 == 0) return
        val perm = geo.permutation(m.axis, m.from, m.to, m.quarter)
        val old = stickers.copyOf()
        for (i in old.indices) stickers[perm[i]] = old[i]
    }

    fun applyInPlace(alg: Alg) { for (m in alg) applyInPlace(m) }

    fun apply(m: Move): CubeState = copy().also { it.applyInPlace(m) }
    fun apply(alg: Alg): CubeState = copy().also { it.applyInPlace(alg) }
    fun apply(text: String): CubeState = apply(Notation.parse(text, n))

    /** Đã giải: mỗi mặt một màu (không phụ thuộc cách cầm). */
    fun isSolved(): Boolean {
        val fs = n * n
        for (f in 0 until 6) {
            val c = stickers[f * fs]
            for (j in 1 until fs) if (stickers[f * fs + j] != c) return false
        }
        return true
    }

    /** Màu tâm của mặt (chỉ khối lẻ có tâm cố định). */
    fun centerColor(face: Int): Int = this[geo.index(face, n / 2, n / 2)]

    override fun equals(other: Any?) = other is CubeState && other.n == n && other.stickers.contentEquals(stickers)
    override fun hashCode() = stickers.contentHashCode() * 31 + n

    /** Chuỗi 6n² ký tự theo màu: chữ của mặt có màu đó khi đã giải (U R F D L B). */
    fun colorString(): String = buildString(stickers.size) { for (b in stickers) append(Geometry.FACE_LETTERS[b.toInt()]) }

    /**
     * Chuỗi facelet kiểu Kociemba (chỉ 3x3): mỗi sticker ghi bằng chữ của mặt có tâm cùng màu.
     * Dùng được với min2phase dù khối đang cầm theo hướng nào.
     */
    fun faceletString(): String {
        require(n == 3)
        val faceOfColor = IntArray(6) { -1 }
        for (f in 0 until 6) faceOfColor[centerColor(f)] = f
        return buildString(54) { for (b in stickers) append(Geometry.FACE_LETTERS[faceOfColor[b.toInt()].coerceAtLeast(0)]) }
    }

    companion object {
        fun solved(n: Int) = CubeState(n, ByteArray(6 * n * n) { (it / (n * n)).toByte() })

        /** Từ chuỗi chữ URFDLB (theo màu chuẩn của mặt). */
        fun fromColorString(n: Int, s: String): CubeState {
            require(s.length == 6 * n * n) { "Chuỗi cần ${6 * n * n} ký tự" }
            return CubeState(n, ByteArray(s.length) { i ->
                val f = Geometry.FACE_LETTERS.indexOf(s[i].uppercaseChar())
                require(f >= 0) { "Ký tự màu không hợp lệ: ${s[i]}" }
                f.toByte()
            })
        }
    }
}

/** Màu hiển thị và tên tiếng Việt của 6 màu (theo chỉ số màu). */
object CubeColors {
    val NAMES_VI = arrayOf("vàng", "cam", "xanh lá", "trắng", "đỏ", "xanh dương")
    val ARGB = longArrayOf(0xFFFFD500, 0xFFFF6A00, 0xFF009E60, 0xFFFFFFFF, 0xFFC41E3A, 0xFF0051BA)
    const val YELLOW = 0; const val ORANGE = 1; const val GREEN = 2; const val WHITE = 3; const val RED = 4; const val BLUE = 5
}
