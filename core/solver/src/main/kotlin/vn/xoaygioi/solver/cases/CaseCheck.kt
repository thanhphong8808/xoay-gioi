package vn.xoaygioi.solver.cases

import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Pieces
import vn.xoaygioi.solver.LblSolver

/** Mục tiêu của một tình huống: khối phải đạt trạng thái nào thì tính là làm đúng. */
enum class Goal {
    /** Tầng 1 xong (mặt trắng + một hàng quanh). */
    FIRST_LAYER,
    /** Hai tầng dưới xong. */
    F2L,
    /** Thập tự vàng (4 cạnh vàng hướng lên), 2 tầng dưới giữ nguyên. */
    TOP_CROSS,
    /** Cả mặt trên vàng, 2 tầng dưới giữ nguyên. */
    TOP_ORIENTED,
    /** Mặt trên vàng và 4 góc đúng thứ tự (mỗi bên có "đèn pha"). */
    CORNERS_PERMUTED,
    /** Bài 1.5: 4 cạnh vàng khớp tâm bên. */
    YELLOW_EDGES,
    /** Bài 1.6: 4 góc vàng đúng chỗ (có thể còn xoay lệch). */
    CORNERS_POSITIONED,
    /** Giải xong khối (cho phép lệch một lần xoay mặt trên). */
    SOLVED,
}

/** Kiểm tra trạng thái và nhận dạng tình huống (chỉ khối 3x3, cầm chuẩn: vàng trên, xanh lá trước). */
object CaseCheck {
    private val G = Geometry.of(3)
    private val P = Pieces.of(3)
    private const val U = Geometry.U
    private val AUF = listOf("", "U", "U2", "U'").map { Notation.parse(it, 3) }
    private val Y = listOf("", "y", "y2", "y'").map { Notation.parse(it, 3) }
    private val SIDES = intArrayOf(Geometry.R, Geometry.F, Geometry.L, Geometry.B)

    fun topOriented(s: CubeState) = (0 until 9).all { s[G.index(U, it / 3, it % 3)] == s.centerColor(U) }
    fun edgesOriented(s: CubeState) = listOf(1 to 0, 0 to 1, 2 to 1, 1 to 2).count { (r, c) -> s[G.index(U, r, c)] == s.centerColor(U) }

    /** Số mặt bên có "đèn pha": 2 góc tầng trên cùng màu. */
    fun headlights(s: CubeState) = SIDES.count { f -> s[G.index(f, 0, 0)] == s[G.index(f, 0, 2)] }

    fun solvedUpToAuf(s: CubeState) = AUF.any { s.apply(it).isSolved() }

    fun reached(goal: Goal, s: CubeState): Boolean = when (goal) {
        Goal.FIRST_LAYER -> LblSolver.firstLayerDone(s)
        Goal.F2L -> LblSolver.twoLayersDone(s)
        Goal.TOP_CROSS -> LblSolver.yellowCrossDone(s)
        Goal.TOP_ORIENTED -> LblSolver.twoLayersDone(s) && topOriented(s)
        Goal.CORNERS_PERMUTED -> LblSolver.twoLayersDone(s) && topOriented(s) && headlights(s) == 4
        Goal.YELLOW_EDGES -> LblSolver.yellowEdgesDone(s)
        Goal.CORNERS_POSITIONED -> LblSolver.cornersPositioned(s)
        Goal.SOLVED -> solvedUpToAuf(s)
    } || solvedUpToAuf(s)

    /**
     * Mặt nạ hướng tầng trên kiểu bảng OLL: 9 ô mặt trên (hàng 0 sát mặt sau) + dải sau (trái→phải),
     * dải trái (sau→trước), dải phải (sau→trước), dải trước (trái→phải). 1 = màu mặt trên.
     */
    fun topMask(s: CubeState): IntArray {
        val y = s.centerColor(U)
        val ids = topLayout()
        return IntArray(ids.size) { if (s[ids[it]] == y) 1 else 0 }
    }

    /** Chỉ số sticker theo thứ tự của [topMask]. */
    fun topLayout(): IntArray {
        val B = Geometry.B; val L = Geometry.L; val R = Geometry.R; val F = Geometry.F
        return intArrayOf(
            *IntArray(9) { G.index(U, it / 3, it % 3) },
            G.index(B, 0, 2), G.index(B, 0, 1), G.index(B, 0, 0),
            G.index(L, 0, 0), G.index(L, 0, 1), G.index(L, 0, 2),
            G.index(R, 0, 2), G.index(R, 0, 1), G.index(R, 0, 0),
            G.index(F, 0, 0), G.index(F, 0, 1), G.index(F, 0, 2),
        )
    }

    /** Dạng chuẩn của mặt nạ OLL (bỏ qua xoay mặt trên). */
    fun ollKey(s: CubeState): String = AUF.minOf { topMask(s.apply(it)).joinToString("") }

    /** Đổi màu để 6 tâm về màu chuẩn (sau khi xoay cả khối). */
    private fun recolor(s: CubeState): CubeState {
        val map = IntArray(6)
        for (f in 0 until 6) map[s.centerColor(f)] = f
        return CubeState(3, ByteArray(54) { map[s[it]].toByte() })
    }

    /** Dạng chuẩn của tình huống tầng trên: như nhau nếu chỉ khác nhau một lần xoay mặt trên trước hoặc sau. */
    fun llKey(s: CubeState): String = Y.minOf { r -> val t = recolor(s.apply(r)); AUF.minOf { t.apply(it).colorString() } }

    // ------------------------------------------------------------------ F2L (khe trước-phải)

    private val frCorner = P.corners[4]   // DFR
    private val frEdge = P.edges[8]       // FR
    private val pairColors = setOf(CubeColors.WHITE, CubeColors.GREEN, CubeColors.ORANGE)
    private val cubies: List<IntArray> = P.corners + P.edges

    /** Các sticker đang thuộc cặp góc–cạnh của khe trước-phải. */
    fun pairStickers(s: CubeState): Set<Int> {
        val out = HashSet<Int>()
        for (c in cubies) {
            val cols = c.map { s[it] }.toSet()
            if (cols == pairColors || cols == setOf(CubeColors.GREEN, CubeColors.ORANGE)) out.addAll(c.toList())
        }
        return out
    }

    fun f2lKey(s: CubeState): String = AUF.minOf { a ->
        val t = s.apply(a)
        val p = pairStickers(t)
        (0 until 54).joinToString("") { if (it in p) "${t[it]}" else "-" }
    }

    enum class F2lGroup(val title: String, val hint: String) {
        BASIC("Chèn cơ bản", "Góc và cạnh đã sẵn sàng, chỉ cần 3–4 nước. Đây là các \"viên gạch\" của mọi tình huống khác."),
        WHITE_SIDE("Cả hai ở tầng trên, ô trắng nhìn ngang", "Đưa góc và cạnh thành một cặp rồi chèn. Nhìn màu trên của góc và cạnh: giống nhau hay khác nhau."),
        WHITE_UP("Cả hai ở tầng trên, ô trắng hướng lên", "Ô trắng của góc nằm trên mặt vàng. Thường phải tách rồi ghép lại."),
        EDGE_SLOT("Góc ở trên, cạnh nằm trong khe", "Cạnh đã ở khe trước-phải (đúng hoặc ngược màu)."),
        CORNER_SLOT("Góc nằm trong khe, cạnh ở trên", "Góc đã ở khe (đúng hoặc bị xoay), cạnh ở tầng trên."),
        BOTH_SLOT("Cả hai nằm trong khe", "Góc và/hoặc cạnh nằm đúng khe nhưng sai hướng."),
    }

    fun f2lGroup(s: CubeState, algLength: Int): F2lGroup {
        val cornerInSlot = frCorner.map { s[it] }.toSet() == pairColors
        val edgeInSlot = frEdge.map { s[it] }.toSet() == setOf(CubeColors.GREEN, CubeColors.ORANGE)
        return when {
            cornerInSlot && edgeInSlot -> F2lGroup.BOTH_SLOT
            cornerInSlot -> F2lGroup.CORNER_SLOT
            edgeInSlot -> F2lGroup.EDGE_SLOT
            algLength <= 4 -> F2lGroup.BASIC
            pairStickers(s).any { G.faceOf(it) == U && s[it] == CubeColors.WHITE } -> F2lGroup.WHITE_UP
            else -> F2lGroup.WHITE_SIDE
        }
    }
}
