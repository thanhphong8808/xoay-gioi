package vn.xoaygioi.cube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class CubeTest {

    private val sizes = listOf(2, 3, 4, 5)

    @Test fun everyMoveFourTimesIsIdentity() {
        for (n in sizes) {
            val g = Geometry.of(n)
            for (axis in 0..2) for (from in 0 until n) for (to in from until n) {
                val m = Move(axis, from, to, 1, "?")
                var s = CubeState.solved(n).apply("R U F") // trạng thái bất kỳ để thấy rõ thay đổi
                val start = s.copy()
                repeat(4) { s = s.apply(m) }
                assertEquals("n=$n axis=$axis $from..$to", start, s)
                // Hoán vị phải là song ánh
                val perm = g.permutation(axis, from, to, 1)
                assertEquals(perm.size, perm.toSet().size)
            }
        }
    }

    @Test fun sexyMoveSixTimesIsIdentity() {
        for (n in listOf(3, 4, 5)) {
            val s = CubeState.solved(n).apply("(R U R' U')6")
            assertTrue("n=$n", s.isSolved())
            assertFalse(CubeState.solved(n).apply("(R U R' U')3").isSolved())
        }
    }

    @Test fun knownMoveEffects() {
        // R đưa mặt F lên U: sau R, cột phải mặt U mang màu xanh lá (F)
        val s = CubeState.solved(3).apply("R")
        val g = s.geo
        for (r in 0..2) assertEquals(Geometry.F, s[g.index(Geometry.U, r, 2)])
        // U đưa mặt F sang L
        val u = CubeState.solved(3).apply("U")
        for (c in 0..2) assertEquals(Geometry.F, u[g.index(Geometry.L, 0, c)])
        // F đưa mặt U sang R
        val f = CubeState.solved(3).apply("F")
        for (r in 0..2) assertEquals(Geometry.U, f[g.index(Geometry.R, r, 0)])
        // D đưa F sang R, L đưa U sang F, B đưa U sang L
        val d = CubeState.solved(3).apply("D")
        for (c in 0..2) assertEquals(Geometry.F, d[g.index(Geometry.R, 2, c)])
        val l = CubeState.solved(3).apply("L")
        for (r in 0..2) assertEquals(Geometry.U, l[g.index(Geometry.F, r, 0)])
        val b = CubeState.solved(3).apply("B")
        for (r in 0..2) assertEquals(Geometry.U, b[g.index(Geometry.L, r, 0)])
    }

    @Test fun scrambleThenInverseIsSolved() {
        val rnd = Random(42)
        for (n in sizes) repeat(300) {
            val alg = Scrambler.randomMoves(n, rnd = rnd)
            val s = CubeState.solved(n).apply(alg)
            assertFalse(s.isSolved() && alg.size > 3)
            assertTrue(s.apply(alg.inverse()).isSolved())
        }
    }

    @Test fun notationEquivalences() {
        fun same(n: Int, a: String, b: String) =
            assertEquals("$a == $b (n=$n)", CubeState.solved(n).apply("R U2 F' $a"), CubeState.solved(n).apply("R U2 F' $b"))
        same(3, "r", "R M'")
        same(3, "M", "R L' x'")
        same(3, "E", "U D' y'")
        same(3, "S", "F' B z")
        same(4, "Rw", "R 2R")
        same(4, "r", "Rw")
        same(4, "Uw2", "U2 2U2")
        same(5, "3Rw", "R 2R 3R")
        same(5, "3r", "3Rw")
        same(5, "M", "3R'")
        same(4, "x", "Rw Lw'")
        same(3, "R2'", "R2")
        same(3, "R3", "R'")
        same(3, "(R U)2", "R U R U")
        same(3, "((R U)2 F)2", "R U R U F R U R U F")
        assertEquals("Rw", Notation.move("r", 4).label)
        assertEquals("3Rw'", Notation.move("3r'", 5).label)
        assertEquals("Uw2", Notation.move("Uw2", 4).label)
        assertEquals("R'", Notation.move("R", 3).inverse().label)
        assertEquals("R", Notation.move("R'", 3).inverse().label)
        assertEquals("R2", Notation.move("R2", 3).inverse().label)
    }

    @Test fun parserErrors() {
        for (bad in listOf("(R U", "R U)", "Q", "R4", "3Rw", "2M")) {
            val n = if (bad == "3Rw") 2 else 3
            try { Notation.parse(bad, n); fail("phải báo lỗi: $bad") } catch (e: Notation.ParseException) { assertTrue(e.message!!.isNotEmpty()) }
        }
    }

    @Test fun validatorAcceptsReachableStates() {
        val rnd = Random(7)
        for (n in listOf(3, 4, 5)) repeat(200) {
            val s = CubeState.solved(n).apply(Scrambler.randomMoves(n, rnd = rnd))
            val r = Validator.validate(s)
            assertTrue("n=$n ${r.issues}", r.ok)
            // Cầm khối theo hướng khác vẫn hợp lệ
            assertTrue(Validator.validate(s.apply("x y2 z'")).ok)
        }
    }

    @Test fun validatorCatchesBadStates() {
        val g = Geometry.of(3)
        val p = Pieces.of(3)
        val base = CubeState.solved(3).apply("R U F' L2 D B'")

        fun mutate(f: (ByteArray) -> Unit) = base.copy().also { f(it.stickers) }

        // Vặn một góc
        val c = p.corners[0]
        val twisted = mutate { st -> val a = st[c[0]]; st[c[0]] = st[c[1]]; st[c[1]] = st[c[2]]; st[c[2]] = a }
        assertEquals(Validator.Code.TWIST, Validator.validate(twisted).first?.code)
        // Lật một cạnh
        val e = p.edges[0]
        val flipped = mutate { st -> val a = st[e[0]]; st[e[0]] = st[e[1]]; st[e[1]] = a }
        assertEquals(Validator.Code.FLIP, Validator.validate(flipped).first?.code)
        // Đổi chỗ hai cạnh
        val e2 = p.edges[1]
        val swapped = mutate { st -> for (i in 0..1) { val a = st[e[i]]; st[e[i]] = st[e2[i]]; st[e2[i]] = a } }
        val sr = Validator.validate(swapped)
        assertEquals(Validator.Code.PARITY, sr.first?.code)
        // Sai số màu
        val wrong = mutate { st -> st[g.index(Geometry.U, 0, 0)] = ((st[g.index(Geometry.U, 0, 0)] + 1) % 6).toByte() }
        assertEquals(Validator.Code.COLOR_COUNT, Validator.validate(wrong).first?.code)
        // 4x4: đảo hai sticker của một wing
        val p4 = Pieces.of(4)
        val s4 = CubeState.solved(4).apply("R Uw F' 2L")
        val w = p4.wings[0]
        val badWing = s4.copy().also { val a = it.stickers[w[0]]; it.stickers[w[0]] = it.stickers[w[1]]; it.stickers[w[1]] = a }
        assertFalse(Validator.validate(badWing).ok)
        assertTrue(Validator.validate(badWing).issues.any { it.code == Validator.Code.WING })
    }

    @Test fun pieceTablesHaveRightSizes() {
        assertEquals(8, Pieces.of(3).corners.size)
        assertEquals(12, Pieces.of(3).edges.size)
        assertEquals(0, Pieces.of(3).wings.size)
        assertEquals(24, Pieces.of(4).wings.size)
        assertEquals(24, Pieces.of(5).wings.size)
        assertEquals(12, Pieces.of(5).edges.size)
        assertEquals(listOf(24), Pieces.of(4).centerOrbits.map { it.size })
        assertEquals(setOf(24, 6), Pieces.of(5).centerOrbits.map { it.size }.toSet())
        // mọi sticker thuộc đúng một mảnh
        for (n in listOf(3, 4, 5)) {
            val p = Pieces.of(n)
            val all = p.corners.flatMap { it.toList() } + p.edges.flatMap { it.toList() } + p.wings.flatMap { it.toList() } + p.centerOrbits.flatten() +
                (if (n % 2 == 1) (0 until 6).map { Geometry.of(n).index(it, n / 2, n / 2) } else emptyList())
            assertEquals("n=$n", 6 * n * n, all.toSet().size)
        }
    }
}
