package vn.xoaygioi.solver

import cs.min2phase.Search
import cs.min2phase.Tools
import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Notation
import kotlin.random.Random
import kotlin.random.asJavaRandom

/** Giải nhanh 3x3 bằng min2phase (thuật toán hai pha Kociemba, tác giả Chen Shuang, giấy phép MIT). */
object QuickSolver {

    @Volatile private var ready = false

    /** Tạo bảng tra (~200 ms). Gọi sớm ở luồng nền. */
    fun init() {
        if (ready) return
        synchronized(this) { if (!ready) { Search.init(); ready = true } }
    }

    /** Lời giải ~20 nước theo hướng cầm hiện tại, hoặc null nếu trạng thái không hợp lệ. */
    fun solve(state: CubeState, maxLength: Int = 21): Alg? {
        require(state.n == 3)
        if (state.isSolved()) return emptyList()
        init()
        val res = Search().solution(state.faceletString(), maxLength, 100_000_000L, 0, 0)
        if (res.startsWith("Error")) return null
        val alg = Notation.parse(res.trim(), 3)
        // Tự kiểm chứng trước khi trả về
        return if (state.apply(alg).isSolved()) alg else null
    }

    /** Trạng thái 3x3 ngẫu nhiên đều (random-state), tâm ở hướng chuẩn. */
    fun randomState(rnd: Random = Random.Default): CubeState {
        val s = Tools.randomCube(rnd.asJavaRandom())
        return CubeState.fromColorString(3, s)
    }

    /** Chuỗi xáo random-state: lời giải của trạng thái ngẫu nhiên, đảo ngược. */
    fun randomScramble(rnd: Random = Random.Default): Alg {
        init()
        val target = randomState(rnd)
        val sol = solve(target) ?: return emptyList()
        return sol.asReversed().map { it.inverse() }
    }

    /** Chuỗi facelet mà min2phase tạo từ chuỗi xáo (dùng để kiểm tra chéo trong test). */
    fun referenceFacelets(scramble: String): String = Tools.fromScramble(scramble)
}
