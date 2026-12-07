package vn.xoaygioi.solver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.cube.text
import kotlin.random.Random

class SolverTest {

    private val count = (System.getProperty("solver.count") ?: "3000").toInt()

    /** Mô hình khối của app phải trùng tuyệt đối với min2phase cho mọi chuỗi xáo. */
    @Test fun moveModelMatchesMin2phase() {
        val rnd = Random(1)
        repeat(500) {
            val alg = Scrambler.randomMoves(3, 25, rnd)
            val ours = CubeState.solved(3).apply(alg).colorString()
            assertEquals(alg.text(), QuickSolver.referenceFacelets(alg.text()), ours)
        }
    }

    @Test fun quickSolverSolvesRandomStates() {
        val rnd = Random(2)
        var total = 0
        repeat(count) {
            val s = QuickSolver.randomState(rnd)
            val sol = QuickSolver.solve(s)
            assertNotNull(sol)
            assertTrue(s.apply(sol!!).isSolved())
            assertTrue("dài ${sol.size}", sol.size <= 21)
            total += sol.size
        }
        println("min2phase: trung bình ${"%.1f".format(total.toDouble() / count)} nước")
    }

    @Test fun quickSolverWorksInAnyHold() {
        val s = CubeState.solved(3).apply("R U2 F' L D2 B x y'")
        val sol = QuickSolver.solve(s)!!
        assertTrue(s.apply(sol).isSolved())
    }

    @Test fun lblSolvesRandomStatesInAnyHold() {
        val rnd = Random(3)
        val holds = listOf("", "x", "x2", "z", "z'", "x' y", "y2")
        var maxStep = 0
        var total = 0
        repeat(count) { i ->
            val s = QuickSolver.randomState(rnd).apply(holds[i % holds.size])
            val steps = LblSolver.solve(s)
            val end = LblSolver.result(s, steps)
            assertTrue("không giải xong:\n${LblSolver.describe(steps)}", end.isSolved())
            for (st in steps) maxStep = maxOf(maxStep, st.moves.size)
            total += steps.sumOf { it.moves.size }
        }
        println("LBL: trung bình ${total / count} nước, bước dài nhất $maxStep nước")
        assertTrue("bước quá dài: $maxStep", maxStep <= 40)
    }

    @Test fun stagesAdvanceInOrder() {
        val rnd = Random(4)
        repeat(300) {
            val s = QuickSolver.randomState(rnd)
            val steps = LblSolver.solve(s)
            var cur = s
            var stage = LblSolver.detectStage(cur)
            for (st in steps) {
                cur = cur.apply(st.moves)
                val next = LblSolver.detectStage(cur)
                assertTrue("lùi bước: $stage -> $next sau ${st.title}", next.ordinal >= stage.ordinal || (stage == Stage.DAISY && next == Stage.CROSS))
                stage = next
            }
            assertEquals(Stage.DONE, stage)
        }
    }

    @Test fun stopAfterGivesPracticeStates() {
        val rnd = Random(5)
        repeat(200) {
            val s = QuickSolver.randomState(rnd)
            val afterCross = LblSolver.result(s, LblSolver.solve(s, Stage.CROSS))
            assertTrue(LblSolver.crossDone(afterCross))
            val afterF2 = LblSolver.result(s, LblSolver.solve(s, Stage.MIDDLE_EDGES))
            assertTrue(LblSolver.twoLayersDone(afterF2))
        }
    }

    @Test fun lessonAlgorithmsDoWhatTheySay() {
        val solved = CubeState.solved(3)
        // Mỗi thuật toán tầng cuối giữ nguyên hai tầng dưới
        for (alg in listOf(LblSolver.YELLOW_CROSS_ALG, LblSolver.SUNE, LblSolver.CORNER_CYCLE, LblSolver.RIGHT_ALG, LblSolver.LEFT_ALG)) {
            val s = solved.apply(alg)
            if (alg == LblSolver.RIGHT_ALG || alg == LblSolver.LEFT_ALG) {
                assertTrue(alg, LblSolver.firstLayerDone(s))
            } else {
                assertTrue(alg, LblSolver.twoLayersDone(s))
            }
        }
        // Sune lặp 6 lần, R' D' R D lặp 6 lần, R U R' U' lặp 6 lần đều về như cũ
        assertTrue(solved.apply("(${LblSolver.SUNE})6").isSolved())
        assertTrue(solved.apply("(${LblSolver.CORNER_TWIST})6").isSolved())
        assertTrue(solved.apply("(${LblSolver.SEXY})6").isSolved())
        // Chu trình góc lặp 3 lần về như cũ
        assertTrue(solved.apply("(${LblSolver.CORNER_CYCLE})3").isSolved())
        assertTrue(Notation.parse(LblSolver.RIGHT_ALG, 3).size == 8)
    }
}
