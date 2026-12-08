package vn.xoaygioi.solver.cases

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import vn.xoaygioi.cube.AlgTools
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.cube.inverse
import vn.xoaygioi.solver.LblSolver
import kotlin.random.Random

/**
 * Kiểm chứng toàn bộ thư viện tình huống bằng mô hình khối của app:
 * công thức đúng, số tình huống đúng, không trùng, nhóm đúng, và tên khớp với nguồn độc lập thứ hai.
 */
class CaseLibraryTest {

    private val solved = CubeState.solved(3)
    private fun set(id: String) = CaseLibrary.set(id)!!

    @Test fun stripRotationsKeepsEffect() {
        val rnd = Random(7)
        val rots = listOf("", "x", "x2", "x'", "z", "z'", "y", "y'", "y2", "x y", "x y'", "x y2", "x' y", "x' y'", "x' y2",
            "z y", "z y'", "z y2", "z' y", "z' y'", "z' y2", "x2 y", "x2 y'", "x2 y2").map { Notation.parse(it, 3) }
        val tokens = listOf("R", "U", "F", "L", "D", "B", "r", "u", "f", "M", "E", "S", "x", "y", "z")
        repeat(300) {
            val text = (1..14).joinToString(" ") { tokens[rnd.nextInt(tokens.size)] + listOf("", "'", "2")[rnd.nextInt(3)] }
            val alg = Notation.parse(text, 3)
            val stripped = AlgTools.stripRotations(alg, 3)
            assertTrue(stripped.none { it.isRotation(3) })
            val start = solved.apply(Scrambler.randomMoves(3, 20, rnd))
            val a = start.apply(alg); val b = start.apply(stripped)
            assertTrue("$text", rots.any { b.apply(it) == a })
        }
    }

    @Test fun everyCaseIsSolvedByItsAlgorithm() {
        for (s in CaseLibrary.sets) for (c in s.cases) {
            assertTrue("${c.id}: công thức làm lệch hướng cầm", AlgTools.keepsCenters(c.moves, 3))
            assertTrue("${c.id}: tình huống + công thức chưa giải xong", c.setup.apply(c.moves).isSolved())
            assertTrue("${c.id}: tình huống đã đạt mục tiêu ngay từ đầu", !CaseCheck.reached(c.goal, c.setup))
            assertTrue("${c.id}: hiển thị không khớp nước đi", Notation.parse(c.display, 3).size == c.moves.size)
        }
        val ids = CaseLibrary.sets.flatMap { s -> s.cases.map { it.id } }
        assertEquals("trùng id", ids.size, ids.toSet().size)
    }

    @Test fun lastLayerCasesKeepFirstTwoLayers() {
        for (id in listOf("4lll", "oll", "pll")) for (c in set(id).cases) {
            assertTrue("${c.id}: phá 2 tầng dưới", LblSolver.twoLayersDone(c.setup))
        }
        for (c in set("pll").cases + set("4lll").groups[3].cases + set("4lll").groups[2].cases)
            assertTrue("${c.id}: mặt trên chưa vàng", CaseCheck.topOriented(c.setup))
        for (c in set("4lll").groups[1].cases) assertEquals("${c.id}", 4, CaseCheck.edgesOriented(c.setup))
    }

    @Test fun counts() {
        assertEquals(41, set("f2l").cases.size)
        assertEquals(57, set("oll").cases.size)
        assertEquals(21, set("pll").cases.size)
        assertEquals(16, set("4lll").cases.size)
        assertEquals(41, set("f2l").cases.map { CaseCheck.f2lKey(it.setup) }.toSet().size)
        assertEquals(57, set("oll").cases.map { CaseCheck.ollKey(it.setup) }.toSet().size)
        assertEquals(21, set("pll").cases.map { CaseCheck.llKey(it.setup) }.toSet().size)
        assertEquals(7, set("4lll").groups[1].cases.map { CaseCheck.ollKey(it.setup) }.toSet().size)
    }

    @Test fun f2lGroupsHaveTheRightSizes() {
        val sizes = set("f2l").groups.associate { it.title to it.cases.size }
        val want = mapOf(CaseCheck.F2lGroup.BASIC to 4, CaseCheck.F2lGroup.WHITE_SIDE to 12, CaseCheck.F2lGroup.WHITE_UP to 8,
            CaseCheck.F2lGroup.EDGE_SLOT to 6, CaseCheck.F2lGroup.CORNER_SLOT to 6, CaseCheck.F2lGroup.BOTH_SLOT to 5)
        for ((g, n) in want) assertEquals(g.title, n, sizes[g.title])
        for (c in set("f2l").cases) {
            val s = c.setup
            assertTrue("${c.id}: thập tự", LblSolver.crossDone(s))
            assertTrue("${c.id}: đã xong sẵn", !LblSolver.twoLayersDone(s))
            // 3 khe còn lại không bị động tới
            val other = CubeState.solved(3)
            val geo = Geometry.of(3)
            for (i in 0 until 54) {
                val y = geo.py[i]; val x = geo.px[i]; val z = geo.pz[i]
                if (y < 2 && !(x == 2 && z == 2)) assertEquals("${c.id}: sticker $i", other[i], s[i])
            }
        }
    }

    /** Hình mẫu OLL từ bộ dữ liệu độc lập (SyntaxBlitz/oll-trainer, MIT): 9 ô trên + dải sau, trái, phải, trước. */
    private val ollPictures = listOf("000010000010111111010", "000010000011111010011", "001010000110011010011", "001010000010110011110", "000011011110011100000", "000110110011100011000", "010110100100000110011", "010011001001110000110", "010011100001110001010", "010110001100001110010", "100110010010001110001", "001011010010110001100", "000111100110000100011", "000111001011100000110", "000111001110001100010", "000111100011100001010", "100010001011011010010", "001010001010111010010", "101010000010011011010", "101010101010010010010", "010111010000101101000", "010111010001101000001", "010111111101000000000", "011111011100000000100", "110111011001001000000", "010111011001100000100", "010111110100000100001", "111110101000000010010", "101110010010001011000", "101011010010011001000", "100110110011000010001", "001011011110010000100", "001111001110000000110", "000111101010100100010", "100011011010010100100", "100110011010000110100", "001110110110000011000", "001011110010110000001", "001111100110000001010", "100111001011001000010", "101011010010010000101", "101110010010000010101", "100110110010000111000", "001011011010111000000", "001111001010101000010", "110010110000010111000", "010011000100010101110", "010110000001101010011", "000110010110000111100", "000011010011111000001", "000111000110000101110", "010010010100010111100", "010110000000101111010", "010011000000111101010", "010010010000111111000", "000111000010101101010", "101111101010000000010")

    private fun stateFromMask(mask: String): CubeState {
        val st = solved.copy()
        val ids = CaseCheck.topLayout()
        for ((k, i) in ids.withIndex()) st.stickers[i] = (if (mask[k] == '1') CubeColors.YELLOW else CubeColors.WHITE).toByte()
        return st
    }

    @Test fun ollNumbersMatchIndependentPictures() {
        for (n in 1..57) {
            val c = CaseLibrary.case("oll-$n")!!
            assertEquals("OLL $n khác hình mẫu", CaseCheck.ollKey(stateFromMask(ollPictures[n - 1])), CaseCheck.ollKey(c.setup))
        }
    }

    @Test fun ollShapesPerGroup() {
        // số cạnh vàng / số góc vàng trên mặt trên của từng số OLL (theo danh sách chuẩn)
        val want = HashMap<Int, Pair<String, Int>>()
        fun put(e: String, k: Int, vararg ns: Int) { for (x in ns) want[x] = e to k }
        put("dot", 0, 1, 2); put("dot", 1, 3, 4); put("dot", 2, 17, 18, 19); put("dot", 4, 20)
        put("L", 1, 5, 6, 7, 8, 9, 10, 11, 12); put("line", 1, 13, 14, 15, 16)
        put("cross", 0, 21, 22); put("cross", 2, 23, 24, 25); put("cross", 1, 26, 27)
        put("L", 4, 28); put("line", 4, 57)
        put("L", 2, 29, 30, 31, 32, 35, 36, 37, 38, 41, 42, 43, 44)
        put("line", 2, 33, 34, 39, 40, 45, 46)
        put("L", 0, 47, 48, 49, 50, 53, 54); put("line", 0, 51, 52, 55, 56)
        val g = Geometry.of(3)
        for (n in 1..57) {
            val s = CaseLibrary.case("oll-$n")!!.setup
            val y = s.centerColor(Geometry.U)
            val e = listOf(0 to 1, 1 to 2, 2 to 1, 1 to 0).map { (r, c) -> s[g.index(Geometry.U, r, c)] == y }
            val shape = when (e.count { it }) {
                0 -> "dot"; 4 -> "cross"
                2 -> if (e[0] == e[2]) "line" else "L"
                else -> "?"
            }
            val corners = listOf(0 to 0, 0 to 2, 2 to 0, 2 to 2).count { (r, c) -> s[g.index(Geometry.U, r, c)] == y }
            assertEquals("OLL $n", want[n], shape to corners)
        }
    }

    /** Thuật toán thứ hai cho từng PLL, lấy từ nguồn khác (SpeedCubeShop, CubeSkills, SpeedSolving wiki). */
    private val pllSecond = mapOf(
        "Aa" to "l' U R' D2 R U' R' D2 R2 x'", "Ab" to "x R2' D2 R U R' D2 R U' R x'",
        "Ua" to "R U' R U R U R U' R' U' R2", "Ub" to "R2 U R U R' U' R' U' R' U R'",
        "Ja" to "L' U' L F L' U' L U L F' L2 U L", "Jb" to "R U R' F' R U R' U' R' F R2 U' R'",
        "Ra" to "L U2 L' U2 L F' L' U' L U L F L2", "Rb" to "R' U2 R U2 R' F R U R' U' R' F' R2",
        "Z" to "M2 U M2 U M' U2 M2 U2 M'", "H" to "M2 U' M2 U2 M2 U' M2", "T" to "R U R' U' R' F R2 U' R' U' R U R' F'",
        "Y" to "F R U' R' U' R U R' F' R U R' U' R' F R F'", "V" to "R' U R' U' y R' F' R2 U' R' U R' F R F",
        "Nb" to "R' U L' U2 R U' L R' U L' U2 R U' L", "Na" to "L U' R U2 L' U R' L U' R U2 L' U R'",
        "Ga" to "R2 u R' U R' U' R u' R2 y' R' U R", "Gb" to "F' U' F R2 u R' U R U' R u' R2'",
        "Gc" to "R2 U' R U' R U R' U R2 D' U R U' R' D U'", "Gd" to "R U R' y' R2 u' R U' R' U R' u R2",
        "E" to "R2 U R' U' y R U R' U' R U R' U' R U R' y' R U' R2", "F" to "R' U' F' R U R' U' R' F R2 U' R' U' R U R' U R",
    )

    private fun recolor(s: CubeState): CubeState {
        val map = IntArray(6); for (f in 0 until 6) map[s.centerColor(f)] = f
        return CubeState(3, ByteArray(54) { map[s[it]].toByte() })
    }

    @Test fun pllNamesMatchSecondAlgorithm() {
        assertEquals(21, pllSecond.size)
        for ((name, alt) in pllSecond) {
            val c = CaseLibrary.case("pll-$name")!!
            val other = recolor(solved.apply(Notation.parse(alt, 3).inverse()))
            assertEquals("$name: thuật toán thứ hai giải tình huống khác", CaseCheck.llKey(other), CaseCheck.llKey(c.setup))
        }
    }

    @Test fun pllGroups() {
        val g = set("pll").groups
        for (c in g[0].cases) assertEquals(c.id, 4, CaseCheck.headlights(c.setup))
        for (c in g[1].cases) assertTrue(c.id, listOf("", "U", "U2", "U'").any { a ->
            val t = c.setup.apply(a); val geo = Geometry.of(3)
            listOf(Geometry.R, Geometry.F, Geometry.L, Geometry.B).all { f -> t[geo.index(f, 0, 1)] == t.centerColor(f) } })
        for (c in g[2].cases) assertEquals(c.id, 1, CaseCheck.headlights(c.setup))
        for (c in g[3].cases) assertEquals(c.id, 0, CaseCheck.headlights(c.setup))
        // 4LLL: bước đổi góc
        assertEquals(1, CaseCheck.headlights(CaseLibrary.case("4-cp-adj")!!.setup))
        assertEquals(0, CaseCheck.headlights(CaseLibrary.case("4-cp-diag")!!.setup))
    }

    @Test fun beginnerCasesLookAsNamed() {
        val g = Geometry.of(3)
        fun whiteAtUfr(id: String): Int {
            val s = CaseLibrary.case(id)!!.setup
            return listOf(g.index(Geometry.U, 2, 2), g.index(Geometry.F, 0, 2), g.index(Geometry.R, 0, 0)).first { s[it] == CubeColors.WHITE }
                .let { g.faceOf(it) }
        }
        assertEquals(Geometry.R, whiteAtUfr("b-c1"))
        assertEquals(Geometry.U, whiteAtUfr("b-c3"))
        assertEquals(Geometry.F, whiteAtUfr("b-c5"))
        for (id in listOf("b-c1", "b-c3", "b-c5")) assertTrue(id, LblSolver.crossDone(CaseLibrary.case(id)!!.setup))
        for (id in listOf("b-e-r", "b-e-l")) assertTrue(id, LblSolver.firstLayerDone(CaseLibrary.case(id)!!.setup))
        val line = CaseLibrary.case("b-x-line")!!.setup; val l = CaseLibrary.case("b-x-l")!!.setup
        assertEquals(2, CaseCheck.edgesOriented(line)); assertEquals(2, CaseCheck.edgesOriented(l))
        // chữ L ở góc trái-sau (UB và UL vàng), đường thẳng nằm ngang (UL và UR vàng) như bài học
        val y = 0
        assertTrue(l[g.index(Geometry.U, 0, 1)] == y && l[g.index(Geometry.U, 1, 0)] == y)
        assertTrue(line[g.index(Geometry.U, 1, 0)] == y && line[g.index(Geometry.U, 1, 2)] == y)
        assertTrue(LblSolver.yellowCrossDone(CaseLibrary.case("b-ye")!!.setup))
        assertTrue(LblSolver.yellowEdgesDone(CaseLibrary.case("b-cp")!!.setup))
        val co = CaseLibrary.case("b-co")!!.setup
        assertTrue(LblSolver.twoLayersDone(co)); assertTrue(LblSolver.cornersPositioned(co))
    }

    @Test fun printSummary() {
        for (s in CaseLibrary.sets) {
            println("== ${s.title}: ${s.cases.size}")
            for (gr in s.groups) println("  ${gr.title}: ${gr.cases.joinToString(" ") { it.name }}")
        }
        for (c in CaseLibrary.sets.flatMap { it.cases }.filter { it.rotated }) println("  ${c.id}: ${c.original}  →  ${c.display}")
    }
}
