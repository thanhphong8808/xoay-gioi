package vn.xoaygioi.cube

import org.junit.Assert.assertEquals
import org.junit.Test

class MiscTest {

    @Test fun labelForMatchesParser() {
        for (n in listOf(2, 3, 4, 5)) {
            for (axis in 0..2) for (from in 0 until n) for (to in from until n) for (q in 1..3) {
                val label = Notation.labelFor(n, axis, from, to, q)
                if (label.startsWith("[")) continue
                val parsed = Notation.move(label, n)
                val m = Move(axis, from, to, q, label)
                assertEquals("n=$n $label", CubeState.solved(n).apply("R U F2").apply(m), CubeState.solved(n).apply("R U F2").apply(parsed))
            }
        }
        assertEquals("R", Notation.labelFor(3, 0, 2, 2, 3))
        assertEquals("L", Notation.labelFor(3, 0, 0, 0, 1))
        assertEquals("M'", Notation.labelFor(3, 0, 1, 1, 3))
        assertEquals("S", Notation.labelFor(3, 2, 1, 1, 3))
        assertEquals("2R", Notation.labelFor(4, 0, 2, 2, 3))
        assertEquals("2L'", Notation.labelFor(4, 0, 1, 1, 3))
        assertEquals("y'", Notation.labelFor(5, 1, 0, 4, 1))
        assertEquals("Rw", Notation.labelFor(5, 0, 3, 4, 3))
        assertEquals("3Rw2", Notation.labelFor(5, 0, 2, 4, 2))
    }

    private fun s(ms: Long, p: Penalty = Penalty.OK) = Solve(ms, p)

    @Test fun averages() {
        val five = listOf(s(10_000), s(12_000), s(11_000), s(30_000), s(9_000))
        assertEquals(TimerStats.Avg.Time(11_000), TimerStats.average(five, 5))
        val oneDnf = listOf(s(10_000), s(12_000, Penalty.DNF), s(11_000), s(13_000), s(9_000))
        assertEquals(TimerStats.Avg.Time(11_333), TimerStats.average(oneDnf, 5))
        val twoDnf = listOf(s(10_000, Penalty.DNF), s(12_000, Penalty.DNF), s(11_000), s(13_000), s(9_000))
        assertEquals(TimerStats.Avg.Dnf, TimerStats.average(twoDnf, 5))
        val plus2 = listOf(s(10_000), s(10_000, Penalty.PLUS2), s(10_000), s(10_000), s(10_000))
        assertEquals(TimerStats.Avg.Time(10_000), TimerStats.average(plus2, 5))
        assertEquals(TimerStats.Avg.NotEnough, TimerStats.average(five, 12))
        assertEquals(5, TimerStats.trimCount(100))
        assertEquals(3, TimerStats.trimCount(50))
        assertEquals(1, TimerStats.trimCount(12))
        assertEquals(9_000L, TimerStats.best(five))
        assertEquals("1:02.34", TimerStats.format(62_345L))
        assertEquals("9.05", TimerStats.format(9_050L))
        assertEquals(Penalty.OK, TimerStats.inspectionPenalty(15_000))
        assertEquals(Penalty.PLUS2, TimerStats.inspectionPenalty(16_000))
        assertEquals(Penalty.DNF, TimerStats.inspectionPenalty(17_500))
    }
}
