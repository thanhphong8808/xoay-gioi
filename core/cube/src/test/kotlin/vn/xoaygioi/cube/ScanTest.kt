package vn.xoaygioi.cube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.xoaygioi.cube.scan.ColorMath
import vn.xoaygioi.cube.scan.FaceSampler
import vn.xoaygioi.cube.scan.Hungarian
import vn.xoaygioi.cube.scan.LiveClassifier
import vn.xoaygioi.cube.scan.PixelSource
import vn.xoaygioi.cube.scan.ScanPlan
import vn.xoaygioi.cube.scan.ScanSolver
import vn.xoaygioi.cube.scan.SyntheticFrame
import kotlin.random.Random

class ScanTest {

    private fun randomState(rnd: Random) = CubeState.solved(3).apply(Scrambler.randomMoves(3, 30, rnd))

    @Test fun hungarianFindsMinimum() {
        val cost = arrayOf(doubleArrayOf(4.0, 1.0, 3.0), doubleArrayOf(2.0, 0.0, 5.0), doubleArrayOf(3.0, 2.0, 2.0))
        val m = Hungarian.solve(cost)
        assertEquals(5.0, m.indices.sumOf { cost[it][m[it]] }, 1e-9)
        assertEquals(setOf(0, 1, 2), m.toSet())
    }

    @Test fun liveClassifierKnowsStandardColors() {
        for (bright in listOf(0.55f, 0.8f, 1.0f)) for ((c, rgb) in SyntheticFrame.BASE.withIndex()) {
            val px = ColorMath.pack((ColorMath.r(rgb) * bright).toInt(), (ColorMath.g(rgb) * bright).toInt(), (ColorMath.b(rgb) * bright).toInt())
            assertEquals("màu ${CubeColors.NAMES_VI[c]} độ sáng $bright", c, LiveClassifier.classify(px))
        }
        assertEquals(null, LiveClassifier.classify(0x101012)) // thân đen
    }

    /** Toạ độ lấy mẫu phải khớp khi ảnh bị xoay 0/90/180/270 độ. */
    @Test fun samplerHandlesRotation() {
        val rnd = Random(3)
        val s = randomState(rnd)
        val frame = SyntheticFrame(s, Geometry.F, rnd, 120, 160, brightness = 1f, tint = floatArrayOf(1f, 1f, 1f), noise = 0)
        // ảnh đứng thẳng làm nguồn rotation 0
        val upright = object : PixelSource {
            override val width = 120; override val height = 160
            override fun rgb(x: Int, y: Int) = frame.upright[y * 120 + x]
        }
        val a = FaceSampler.sample(upright, 0).map { LiveClassifier.classify(it) }
        val b = FaceSampler.sample(frame, SyntheticFrame.ROTATION).map { LiveClassifier.classify(it) }
        val g = Geometry.of(3)
        val expected = (0 until 9).map { s[g.index(Geometry.F, it / 3, it % 3)] }
        assertEquals(expected, a)
        assertEquals(expected, b)
        // xoay 180 và 270 dựng từ ảnh đứng
        val r180 = object : PixelSource {
            override val width = 120; override val height = 160
            override fun rgb(x: Int, y: Int) = frame.upright[(159 - y) * 120 + (119 - x)]
        }
        assertEquals(expected, FaceSampler.sample(r180, 180).map { LiveClassifier.classify(it) })
        val r270 = object : PixelSource {
            override val width = 160; override val height = 120
            // bộ đệm cần xoay 270° (= ngược chiều 90°) để đứng: điểm (x, y) là điểm (y, 159 - x) của ảnh đứng
            override fun rgb(x: Int, y: Int) = frame.upright[(159 - x) * 120 + y]
        }
        assertEquals(expected, FaceSampler.sample(r270, 270).map { LiveClassifier.classify(it) })
    }

    private fun scan(s: CubeState, rnd: Random, brightLo: Float, brightHi: Float, tint: Float, noise: Int): ScanSolver.Result {
        val faces = Array(6) { IntArray(9) }
        for (f in ScanPlan.ORDER) {
            val frame = SyntheticFrame(s, f, rnd, 90, 120,
                brightness = brightLo + rnd.nextFloat() * (brightHi - brightLo),
                tint = FloatArray(3) { 1f - tint + rnd.nextFloat() * 2 * tint }, noise = noise)
            faces[f] = FaceSampler.sample(frame, SyntheticFrame.ROTATION)
        }
        return ScanSolver.assemble(faces)
    }

    @Test fun assemblesExactStateUnderNormalLight() {
        val rnd = Random(11)
        repeat(400) {
            val s = randomState(rnd)
            val r = scan(s, rnd, 0.6f, 1.15f, 0.10f, 14)
            assertEquals(s, r.state)
            assertTrue(Validator.validate(r.state).ok)
        }
    }

    /** Ánh sáng khắc nghiệt: lệch sáng mạnh giữa các mặt, ám màu ±18%: vẫn phải đúng ít nhất 97% số khối. */
    @Test fun robustUnderHarshLight() {
        val rnd = Random(12)
        var ok = 0
        val total = 300
        repeat(total) {
            val s = randomState(rnd)
            if (scan(s, rnd, 0.4f, 1.25f, 0.18f, 24).state == s) ok++
        }
        println("Ánh sáng khắc nghiệt: đúng $ok/$total khối")
        assertTrue("chỉ đúng $ok/$total", ok >= total * 0.97)
    }

    @Test fun planCoversEveryFaceOnce() {
        assertEquals((0 until 6).toSet(), ScanPlan.ORDER.toSet())
        for (i in 0 until 6) assertTrue(ScanPlan.instruction(i).isNotBlank())
    }
}
