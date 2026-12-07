package vn.xoaygioi.solver

import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Pieces
import vn.xoaygioi.cube.text

/** Các bước của phương pháp giải theo tầng (Cấp 1 trong lộ trình). */
enum class Stage(val title: String, val lesson: Int) {
    HOLD("Cầm khối đúng hướng", 1),
    DAISY("Bông hoa", 1),
    CROSS("Thập tự trắng", 1),
    WHITE_CORNERS("Góc trắng", 2),
    MIDDLE_EDGES("Cạnh tầng 2", 3),
    YELLOW_CROSS("Thập tự vàng", 4),
    YELLOW_EDGES("Khớp cạnh vàng", 5),
    YELLOW_CORNERS_POSITION("Đặt góc vàng đúng chỗ", 6),
    YELLOW_CORNERS_ORIENT("Xoay góc vàng", 7),
    DONE("Hoàn thành", 7),
}

/** Một bước hướng dẫn: tiêu đề, lời giải thích, các nước cần làm, tên thuật toán và sticker cần làm nổi bật. */
data class SolveStep(
    val stage: Stage,
    val title: String,
    val detail: String,
    val moves: Alg,
    val algorithm: String? = null,
    val focus: List<Int> = emptyList(),
)

/**
 * Bộ giải 3x3 theo đúng 7 bước đã dạy (tâm trắng ở dưới). Lời giải dài hơn min2phase nhưng mỗi bước khớp bài học.
 * Mọi chuỗi được mô phỏng trên bản sao; kết quả cuối luôn được kiểm tra đã giải.
 */
object LblSolver {
    private val P = Pieces.of(3)
    private val G = Geometry.of(3)
    private val search by lazy { StickerSearch(3) }

    // Chỉ số ô góc/cạnh theo Kociemba
    private const val URF = 0
    private const val DFR = 4
    private const val UF = 1
    private const val FR = 8

    const val SEXY = "R U R' U'"
    const val RIGHT_ALG = "U R U' R' U' F' U F"
    const val LEFT_ALG = "U' L' U L U F U' F'"
    const val YELLOW_CROSS_ALG = "F R U R' U' F'"
    const val SUNE = "R U R' U R U2 R'"
    const val CORNER_CYCLE = "U R U' L' U R' U' L"
    const val CORNER_TWIST = "R' D' R D"

    private fun name(c: Int) = CubeColors.NAMES_VI[c]

    // ---------------------------------------------------------------- nhận biết tiến độ

    private fun faceColors(s: CubeState) = IntArray(6) { s.centerColor(it) }

    private fun edgeSolved(s: CubeState, slot: Int): Boolean {
        val e = P.edges[slot]
        return e.all { s[it] == s.centerColor(G.faceOf(it)) }
    }

    private fun cornerSolved(s: CubeState, slot: Int): Boolean {
        val c = P.corners[slot]
        return c.all { s[it] == s.centerColor(G.faceOf(it)) }
    }

    fun whiteOnBottom(s: CubeState) = s.centerColor(Geometry.D) == CubeColors.WHITE
    fun crossDone(s: CubeState) = whiteOnBottom(s) && (4..7).all { edgeSolved(s, it) }
    fun firstLayerDone(s: CubeState) = crossDone(s) && (4..7).all { cornerSolved(s, it) }
    fun twoLayersDone(s: CubeState) = firstLayerDone(s) && (8..11).all { edgeSolved(s, it) }
    fun yellowCrossDone(s: CubeState) = twoLayersDone(s) && (0..3).all { s[P.edges[it][0]] == s.centerColor(Geometry.U) }
    private val AUF = listOf("", "U", "U2", "U'").map { Notation.parse(it, 3) }

    /** Đúng khi lệch tối đa một lần xoay mặt trên (bước cuối sẽ căn lại). */
    private fun upToAuf(s: CubeState, pred: (CubeState) -> Boolean) = AUF.any { pred(s.apply(it)) }

    private fun cornerInPlace(s: CubeState, slot: Int) =
        P.corners[slot].map { s[it] }.toSet() == P.corners[slot].map { s.centerColor(G.faceOf(it)) }.toSet()

    fun yellowEdgesDone(s: CubeState) = yellowCrossDone(s) && upToAuf(s) { t -> (0..3).all { edgeSolved(t, it) } }
    fun cornersPositioned(s: CubeState) = yellowCrossDone(s) &&
        upToAuf(s) { t -> (0..3).all { edgeSolved(t, it) } && (0..3).all { cornerInPlace(t, it) } }

    fun petals(s: CubeState) = (0..3).count { s[P.edges[it][0]] == CubeColors.WHITE }
    private fun crossSolved(s: CubeState) = (4..7).count { edgeSolved(s, it) }

    /** Dùng bông hoa khi mọi cạnh trắng đã là cánh hoa hoặc đã đúng chỗ, hoặc khi thập tự mới có dưới 2 cạnh đúng. */
    private fun usesDaisy(s: CubeState) = petals(s) + crossSolved(s) == 4 || crossSolved(s) < 2

    /** Bước đầu tiên chưa xong. */
    fun detectStage(s: CubeState): Stage = when {
        s.isSolved() -> Stage.DONE
        !whiteOnBottom(s) -> Stage.HOLD
        midOrientation(s) -> Stage.YELLOW_CORNERS_ORIENT
        !crossDone(s) -> if (usesDaisy(s) && petals(s) + crossSolved(s) < 4) Stage.DAISY else Stage.CROSS
        !firstLayerDone(s) -> Stage.WHITE_CORNERS
        !twoLayersDone(s) -> Stage.MIDDLE_EDGES
        !yellowCrossDone(s) -> Stage.YELLOW_CROSS
        !yellowEdgesDone(s) -> Stage.YELLOW_EDGES
        !cornersPositioned(s) -> Stage.YELLOW_CORNERS_POSITION
        else -> Stage.YELLOW_CORNERS_ORIENT
    }

    /** Đang ở giữa bước 7 (tầng dưới tạm rối vì R' D' R D) nhưng làm tiếp bước 7 sẽ giải xong. */
    private fun midOrientation(s: CubeState): Boolean {
        if (yellowEdgesDone(s)) return false
        return try { val b = Builder(s); orientCorners(b); b.state.isSolved() } catch (e: RuntimeException) { false }
    }

    /** Tiến độ của bước hiện tại để hiển thị, ví dụ "3/4 cạnh". */
    fun progress(s: CubeState): String = when (detectStage(s)) {
        Stage.DAISY -> "${petals(s)}/4 cánh hoa"
        Stage.CROSS -> "${(4..7).count { edgeSolved(s, it) }}/4 cạnh"
        Stage.WHITE_CORNERS -> "${(4..7).count { cornerSolved(s, it) }}/4 góc"
        Stage.MIDDLE_EDGES -> "${(8..11).count { edgeSolved(s, it) }}/4 cạnh"
        Stage.YELLOW_CROSS -> "${(0..3).count { s[P.edges[it][0]] == s.centerColor(Geometry.U) }}/4 cạnh vàng"
        Stage.YELLOW_EDGES -> "${AUF.maxOf { a -> val t = s.apply(a); (0..3).count { edgeSolved(t, it) } }}/4 cạnh khớp"
        Stage.YELLOW_CORNERS_POSITION -> "${AUF.maxOf { a -> val t = s.apply(a); if ((0..3).all { edgeSolved(t, it) }) (0..3).count { cornerInPlace(t, it) } else 0 }}/4 góc đúng chỗ"
        Stage.YELLOW_CORNERS_ORIENT -> "${(0..3).count { s[P.corners[it][0]] == s.centerColor(Geometry.U) }}/4 góc vàng hướng lên"
        else -> ""
    }

    // ---------------------------------------------------------------- giải

    class Builder(var state: CubeState) {
        val steps = ArrayList<SolveStep>()
        fun add(stage: Stage, title: String, detail: String, alg: Alg, algorithm: String? = null, focus: List<Int> = emptyList()) {
            if (alg.isEmpty()) return
            steps.add(SolveStep(stage, title, detail, alg, algorithm, focus))
            state = state.apply(alg)
        }
        fun add(stage: Stage, title: String, detail: String, text: String, algorithm: String? = null, focus: List<Int> = emptyList()) =
            add(stage, title, detail, Notation.parse(text, 3), algorithm, focus)
    }

    /** Lời giải đầy đủ theo 7 bước từ trạng thái [start] (phải hợp lệ). Mỗi bước ≤ vài nước để dễ làm theo. */
    fun solve(start: CubeState, stopAfter: Stage = Stage.DONE): List<SolveStep> {
        require(start.n == 3)
        val b = Builder(start)
        if (detectStage(start) == Stage.YELLOW_CORNERS_ORIENT && !cornersPositioned(start)) {
            orientCorners(b)
            check(b.state.isSolved()) { "LBL không giải xong" }
            return b.steps
        }
        hold(b)
        if (stopAfter == Stage.HOLD) return b.steps
        cross(b)
        if (stopAfter <= Stage.CROSS) return b.steps
        whiteCorners(b)
        if (stopAfter == Stage.WHITE_CORNERS) return b.steps
        middleEdges(b)
        if (stopAfter == Stage.MIDDLE_EDGES) return b.steps
        macroStage(b, Stage.YELLOW_CROSS, YELLOW_CROSS_ALG, allowRotation = false, ::yellowCrossDone)
        if (stopAfter == Stage.YELLOW_CROSS) return b.steps
        macroStage(b, Stage.YELLOW_EDGES, SUNE, allowRotation = true, ::yellowEdgesDone)
        if (stopAfter == Stage.YELLOW_EDGES) return b.steps
        macroStage(b, Stage.YELLOW_CORNERS_POSITION, CORNER_CYCLE, allowRotation = true, ::cornersPositioned)
        if (stopAfter == Stage.YELLOW_CORNERS_POSITION) return b.steps
        orientCorners(b)
        check(b.state.isSolved()) { "LBL không giải xong" }
        return b.steps
    }

    /** Trạng thái sau khi làm hết các bước. */
    fun result(start: CubeState, steps: List<SolveStep>): CubeState = steps.fold(start) { s, st -> s.apply(st.moves) }

    private val ROTATIONS = listOf("", "x", "x2", "x'", "z", "z'", "y", "y'", "y2", "x y", "x y'", "x y2", "x' y", "x' y'", "x' y2",
        "z y", "z y'", "z y2", "z' y", "z' y'", "z' y2", "x2 y", "x2 y'", "x2 y2")

    private fun hold(b: Builder) {
        if (whiteOnBottom(b.state)) return
        // Ưu tiên giữ nguyên mặt trước nếu được
        val best = ROTATIONS.map { Notation.parse(it, 3) }.filter { b.state.apply(it).centerColor(Geometry.D) == CubeColors.WHITE }
            .minByOrNull { it.size }!!
        b.add(Stage.HOLD, "Cầm khối: tâm trắng ở dưới", "Xoay cả khối để tâm trắng nằm ở mặt dưới. Từ giờ giữ nguyên cách cầm này.", best)
    }

    private fun stickerOfColor(s: CubeState, slot: IntArray, color: Int) = slot.first { s[it] == color }

    /** Ô cạnh đang chứa mảnh có hai màu a, b. */
    private fun findEdge(s: CubeState, a: Int, b: Int) = P.edges.indexOfFirst { e -> setOf(s[e[0]], s[e[1]]) == setOf(a, b) }
    private fun findCorner(s: CubeState, colors: Set<Int>) = P.corners.indexOfFirst { c -> c.map { s[it] }.toSet() == colors }

    private fun cross(b: Builder) {
        if (crossDone(b.state)) return
        val sideColors = listOf(Geometry.R, Geometry.F, Geometry.L, Geometry.B).map { b.state.centerColor(it) }
        val useDaisy = usesDaisy(b.state)
        if (useDaisy) {
            // 1a. Bông hoa: 4 cạnh trắng quanh tâm vàng, mặt trắng hướng lên
            val petalGoal = setOf(G.index(Geometry.U, 0, 1), G.index(Geometry.U, 1, 0), G.index(Geometry.U, 1, 2), G.index(Geometry.U, 2, 1))
            while (petals(b.state) + crossSolved(b.state) < 4) {
                val s = b.state
                val placed = (0..3).filter { s[P.edges[it][0]] == CubeColors.WHITE }.map { P.edges[it][0] }
                val keep = (4..7).filter { edgeSolved(s, it) }.map { P.edges[it][0] }
                var best: Pair<Int, Alg>? = null
                for (c in sideColors) {
                    val slot = findEdge(s, CubeColors.WHITE, c)
                    val w = stickerOfColor(s, P.edges[slot], CubeColors.WHITE)
                    if (w in placed || w in keep) continue
                    val alg = search.solve((placed + keep + w).toIntArray(),
                        List(placed.size) { petalGoal } + keep.map { setOf(it) } + listOf(petalGoal), 9) ?: continue
                    if (best == null || alg.size < best.second.size) best = c to alg
                }
                val (c, alg) = best ?: error("Không tìm được cánh hoa")
                val slot = findEdge(s, CubeColors.WHITE, c)
                b.add(Stage.DAISY, "Cánh hoa trắng–${name(c)}",
                    "Đưa cạnh trắng–${name(c)} lên mặt vàng, ô trắng hướng lên. Các cánh đã có có thể xoay quanh mặt trên nhưng vẫn phải hướng lên.",
                    alg, focus = P.edges[slot].toList())
            }
            // 1b. Hạ từng cánh xuống đúng chỗ
            while (!crossDone(b.state)) {
                val s = b.state
                var bestMoves: String? = null; var bestColor = -1; var bestFace = -1
                for (u in listOf("", "U", "U2", "U'")) {
                    val t = s.apply(u)
                    for (slot in 0..3) {
                        val e = P.edges[slot]
                        if (t[e[0]] != CubeColors.WHITE) continue
                        val face = G.faceOf(e[1])
                        if (t[e[1]] == t.centerColor(face) && (bestMoves == null || u.length < bestMoves.length)) {
                            bestMoves = u; bestColor = t[e[1]]; bestFace = face
                        }
                    }
                    if (bestMoves != null) break
                }
                val f = Geometry.FACE_LETTERS[bestFace]
                val pre = bestMoves!!
                val slot = findEdge(s, CubeColors.WHITE, bestColor)
                b.add(Stage.CROSS, "Hạ cánh trắng–${name(bestColor)}",
                    (if (pre.isEmpty()) "" else "Xoay mặt trên ($pre) để cánh trắng–${name(bestColor)} nằm ngay trên tâm ${name(bestColor)}. ") +
                        "Rồi xoay mặt đó 2 lần (${f}2) để cạnh xuống đáy.",
                    "$pre ${f}2".trim(), focus = P.edges[slot].toList())
            }
        } else {
            // Thập tự trực tiếp, giữ nguyên các cạnh đã đúng
            while (!crossDone(b.state)) {
                val s = b.state
                val solvedW = (4..7).filter { edgeSolved(s, it) }.map { P.edges[it][0] }
                var best: Pair<Int, Alg>? = null
                for (c in sideColors) {
                    val slot = findEdge(s, CubeColors.WHITE, c)
                    if (slot in 4..7 && edgeSolved(s, slot)) continue
                    val w = stickerOfColor(s, P.edges[slot], CubeColors.WHITE)
                    val face = (0 until 6).first { s.centerColor(it) == c }
                    val goalSlot = P.edges.indexOfFirst { e -> G.faceOf(e[0]) == Geometry.D && G.faceOf(e[1]) == face }
                    val goals = solvedW.map { setOf(it) } + listOf(setOf(P.edges[goalSlot][0]))
                    val alg = search.solve((solvedW + w).toIntArray(), goals, 10) ?: continue
                    if (best == null || alg.size < best.second.size) best = c to alg
                }
                val (c, alg) = best ?: error("Không tìm được cạnh thập tự")
                val slot = findEdge(s, CubeColors.WHITE, c)
                b.add(Stage.CROSS, "Cạnh trắng–${name(c)}",
                    "Đưa cạnh trắng–${name(c)} xuống đáy, ô trắng ở dưới, ô ${name(c)} khớp với tâm ${name(c)}. Các cạnh đã xong vẫn giữ nguyên.",
                    alg, focus = P.edges[slot].toList())
            }
        }
    }

    /** Tìm cách xoay cả khối (y) để ô đích nằm ở vị trí [targetSlot] (theo chỉ số Kociemba). */
    private fun yTo(s: CubeState, test: (CubeState) -> Boolean): String =
        listOf("", "y", "y'", "y2").first { test(s.apply(it)) }

    private fun whiteCorners(b: Builder) {
        var guard = 0
        while (!firstLayerDone(b.state)) {
            check(guard++ < 20)
            val s = b.state
            val unsolved = (0 until 4).map { s.centerColor(listOf(Geometry.R, Geometry.F, Geometry.L, Geometry.B)[it]) }
                .zipWithNext().plus(Pair(s.centerColor(Geometry.B), s.centerColor(Geometry.R)))
                .map { (a, c) -> setOf(CubeColors.WHITE, a, c) }
                .filter { cs -> val slot = findCorner(s, cs); !(slot in 4..7 && cornerSolved(s, slot)) }
            // Ưu tiên góc đang ở tầng trên
            val target = unsolved.firstOrNull { findCorner(s, it) in 0..3 } ?: unsolved.first()
            val others = (target - CubeColors.WHITE).toList()
            val slot = findCorner(s, target)
            val label = "trắng–${name(others[0])}–${name(others[1])}"
            if (slot in 4..7) {
                // Góc kẹt ở tầng dưới: đưa nó lên trước
                val rot = yTo(s) { t -> findCorner(t, target) == DFR }
                b.add(Stage.WHITE_CORNERS, "Xoay khối tới góc $label",
                    "Góc $label đang nằm sai ở tầng dưới. Xoay cả khối ($rot) để nó nằm ở góc trước-phải-dưới.",
                    rot, focus = P.corners[slot].toList())
                val t = b.state
                if (isTargetSlot(t, DFR, target)) {
                    repeatUntil(b, target, label)
                } else {
                    b.add(Stage.WHITE_CORNERS, "Lấy góc $label lên", "Làm $SEXY một lần để đưa góc lên tầng trên.", SEXY, "R U R' U'", P.corners[DFR].toList())
                }
                continue
            }
            val rot = yTo(s) { t -> isTargetSlot(t, DFR, target) }
            if (rot.isNotEmpty()) b.add(Stage.WHITE_CORNERS, "Xoay khối tới ô của góc $label",
                "Xoay cả khối ($rot) để ô cần lấp (giữa tâm ${name(others[0])} và ${name(others[1])}) nằm ở góc trước-phải-dưới.", rot,
                focus = P.corners[findCorner(s, target)].toList())
            val t = b.state
            val u = listOf("", "U", "U2", "U'").first { findCorner(t.apply(it), target) == URF }
            if (u.isNotEmpty()) b.add(Stage.WHITE_CORNERS, "Đưa góc $label lên trên ô đích",
                "Xoay mặt trên ($u) để góc $label nằm ngay trên ô đích (góc trước-phải-trên).", u, focus = P.corners[findCorner(t, target)].toList())
            repeatUntil(b, target, label)
        }
    }

    private fun isTargetSlot(s: CubeState, slot: Int, colors: Set<Int>) =
        P.corners[slot].map { s.centerColor(G.faceOf(it)) }.toSet() == colors

    private fun repeatUntil(b: Builder, target: Set<Int>, label: String) {
        var reps = 0
        var t = b.state
        while (!cornerSolved(t, DFR) && reps < 6) { t = t.apply(SEXY); reps++ }
        check(cornerSolved(t, DFR)) { "Không chèn được góc $label" }
        if (reps == 0) return
        b.add(Stage.WHITE_CORNERS, "Chèn góc $label",
            "Lặp lại $SEXY $reps lần cho đến khi góc $label vào đúng chỗ, ô trắng nằm dưới.",
            "($SEXY)$reps", "R U R' U' × $reps", P.corners[findCorner(b.state, target)].toList())
    }

    private fun middleEdges(b: Builder) {
        var guard = 0
        while (!twoLayersDone(b.state)) {
            check(guard++ < 20)
            val s = b.state
            val yellow = s.centerColor(Geometry.U)
            val inTop = (0..3).firstOrNull { slot -> P.edges[slot].none { s[it] == yellow } }
            if (inTop != null) {
                val e = P.edges[inTop]
                val top = s[e[0]]; val side = s[e[1]]
                val rot = yTo(s) { t -> t.centerColor(Geometry.F) == side }
                if (rot.isNotEmpty()) b.add(Stage.MIDDLE_EDGES, "Xoay khối: tâm ${name(side)} ở trước",
                    "Cạnh ${name(side)}–${name(top)} cần vào tầng giữa. Xoay cả khối ($rot) để tâm ${name(side)} hướng về bạn.", rot, focus = e.toList())
                val t = b.state
                val u = listOf("", "U", "U2", "U'").first { val x = t.apply(it); findEdge(x, top, side) == UF && x[P.edges[UF][1]] == side }
                if (u.isNotEmpty()) b.add(Stage.MIDDLE_EDGES, "Tạo chữ T ${name(side)}",
                    "Xoay mặt trên ($u) để ô ${name(side)} của cạnh nằm ngay trên tâm ${name(side)}.", u, focus = P.edges[findEdge(t, top, side)].toList())
                val x = b.state
                if (top == x.centerColor(Geometry.R)) {
                    b.add(Stage.MIDDLE_EDGES, "Đưa cạnh sang phải", "Ô trên cùng là ${name(top)}, trùng tâm bên phải: dùng thuật toán sang phải.",
                        RIGHT_ALG, RIGHT_ALG, P.edges[UF].toList())
                } else {
                    b.add(Stage.MIDDLE_EDGES, "Đưa cạnh sang trái", "Ô trên cùng là ${name(top)}, trùng tâm bên trái: dùng thuật toán sang trái.",
                        LEFT_ALG, LEFT_ALG, P.edges[UF].toList())
                }
            } else {
                val bad = (8..11).first { !edgeSolved(s, it) }
                val e = P.edges[bad]
                val colors = e.map { s[it] }
                val rot = yTo(s) { t -> findEdge(t, colors[0], colors[1]) == FR }
                b.add(Stage.MIDDLE_EDGES, "Lấy cạnh kẹt ra",
                    (if (rot.isEmpty()) "" else "Xoay cả khối ($rot) để cạnh sai nằm ở bên phải phía trước. ") +
                        "Cạnh ${name(colors[0])}–${name(colors[1])} nằm sai chỗ ở tầng giữa: làm thuật toán sang phải để đẩy nó lên tầng trên.",
                    "$rot $RIGHT_ALG".trim(), RIGHT_ALG, e.toList())
            }
        }
    }

    /**
     * Bước tầng cuối dùng một thuật toán: tìm (Dijkstra) cách kết hợp xoay mặt trên / xoay khối với thuật toán đó cho đến khi đạt mục tiêu.
     * Mỗi lần dùng thuật toán thành một bước riêng để người chơi làm theo.
     */
    private fun macroStage(b: Builder, stage: Stage, alg: String, allowRotation: Boolean, goal: (CubeState) -> Boolean) {
        if (goal(b.state)) return
        val algMoves = Notation.parse(alg, 3)
        val adjust = listOf("U", "U2", "U'") + if (allowRotation) listOf("y", "y2", "y'") else emptyList()
        data class Node(val s: CubeState, val cost: Int, val path: List<String>)
        val start = Node(b.state, 0, emptyList())
        val pq = java.util.PriorityQueue<Node>(compareBy { it.cost })
        val seen = HashMap<CubeState, Int>()
        pq.add(start); seen[start.s] = 0
        var result: Node? = null
        var expanded = 0
        while (pq.isNotEmpty() && expanded < 50_000) {
            val cur = pq.poll()
            if (goal(cur.s)) { result = cur; break }
            expanded++
            val last = cur.path.lastOrNull()
            val options = when {
                last == null || last == "ALG" -> adjust + "ALG"
                last.startsWith("U") -> adjust.filter { it.startsWith("y") } + "ALG"
                else -> listOf("ALG")
            }
            for (o in options) {
                val ns = if (o == "ALG") cur.s.apply(algMoves) else cur.s.apply(o)
                val nc = cur.cost + if (o == "ALG") 10 else if (o.startsWith("y")) 2 else 1
                if ((seen[ns] ?: Int.MAX_VALUE) <= nc) continue
                seen[ns] = nc
                pq.add(Node(ns, nc, cur.path + o))
            }
        }
        val path = result?.path ?: error("Không tìm được lời giải cho ${stage.title}")
        // Gom thành bước: [điều chỉnh] + thuật toán; điều chỉnh cuối cùng thành bước riêng
        var pending = ""
        for (o in path) {
            if (o != "ALG") { pending = "$pending $o".trim(); continue }
            val adj = pending
            b.add(stage, stageStepTitle(stage),
                stageExplain(stage, b.state) + (if (adj.isEmpty()) "" else " Trước tiên xoay $adj để đặt khối đúng vị trí.") + " Rồi làm $alg.",
                "$adj $alg".trim(), alg)
            pending = ""
        }
        if (pending.isNotEmpty()) b.add(stage, "Căn mặt trên", "Xoay $pending để các cạnh khớp màu với tâm.", pending)
    }

    private fun stageStepTitle(stage: Stage) = when (stage) {
        Stage.YELLOW_CROSS -> "Làm thập tự vàng"
        Stage.YELLOW_EDGES -> "Khớp cạnh vàng (Sune)"
        Stage.YELLOW_CORNERS_POSITION -> "Đổi chỗ góc vàng"
        else -> stage.title
    }

    private fun stageExplain(stage: Stage, s: CubeState): String = when (stage) {
        Stage.YELLOW_CROSS -> {
            val y = s.centerColor(Geometry.U)
            val up = (0..3).filter { s[P.edges[it][0]] == y }
            when (up.size) {
                0 -> "Mặt trên mới có chấm vàng ở giữa."
                2 -> if (up.toSet() == setOf(0, 2) || up.toSet() == setOf(1, 3)) "Mặt trên có đường thẳng vàng: giữ đường thẳng nằm ngang." else "Mặt trên có hình chữ L vàng: giữ chữ L ở góc trái-sau."
                else -> "Tiếp tục tạo dấu cộng vàng."
            }
        }
        Stage.YELLOW_EDGES -> "Mục tiêu: 4 cạnh vàng khớp màu với tâm bên cạnh. Giữ hai cạnh đã khớp ở phía sau và bên phải."
        Stage.YELLOW_CORNERS_POSITION -> "Mục tiêu: mỗi góc vàng nằm đúng chỗ (chưa cần xoay đúng). Giữ góc đã đúng chỗ ở trước-phải-trên."
        else -> ""
    }

    private fun orientCorners(b: Builder) {
        val yellow = b.state.centerColor(Geometry.U)
        for (i in 0 until 4) {
            var reps = 0
            var t = b.state
            while (t[P.corners[URF][0]] != yellow && reps < 6) { t = t.apply(CORNER_TWIST); reps++ }
            check(t[P.corners[URF][0]] == yellow)
            if (reps > 0) b.add(Stage.YELLOW_CORNERS_ORIENT, "Xoay góc trước-phải-trên",
                "Lặp $CORNER_TWIST $reps lần cho đến khi ô vàng của góc này hướng lên. Tầng dưới sẽ tạm rối: đừng xoay cả khối, làm tiếp sẽ tự về.",
                "($CORNER_TWIST)$reps", "R' D' R D × $reps", P.corners[URF].toList())
            if (i < 3 && (0 until 4).any { b.state[P.corners[it][0]] != yellow })
                b.add(Stage.YELLOW_CORNERS_ORIENT, "Chuyển sang góc tiếp theo",
                    "Chỉ xoay mặt trên (U) để đưa góc tiếp theo vào vị trí trước-phải-trên. Không xoay cả khối.", "U")
        }
        val u = listOf("", "U", "U2", "U'").first { b.state.apply(it).isSolved() }
        b.add(Stage.YELLOW_CORNERS_ORIENT, "Căn mặt trên", "Xoay mặt trên ($u) để hoàn thành khối.", u)
    }

    /** Một bước gợi ý từ trạng thái hiện tại (dùng cho Trợ lý và luyện tập). */
    fun nextStep(s: CubeState): SolveStep? = if (s.isSolved()) null else solve(s).firstOrNull()

    /** Thông tin gọn dùng khi gỡ lỗi. */
    fun describe(steps: List<SolveStep>) = steps.joinToString("\n") { "[${it.stage}] ${it.title}: ${it.moves.text()}" }
}
