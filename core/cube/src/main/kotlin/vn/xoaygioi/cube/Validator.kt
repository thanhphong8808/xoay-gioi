package vn.xoaygioi.cube

import vn.xoaygioi.cube.Geometry.Companion.B
import vn.xoaygioi.cube.Geometry.Companion.D
import vn.xoaygioi.cube.Geometry.Companion.L
import vn.xoaygioi.cube.Geometry.Companion.U

/** Kiểm tra một trạng thái khối có giải được không, trả lỗi dễ hiểu kèm các sticker liên quan. */
object Validator {

    enum class Code { COLOR_COUNT, CENTERS, CORNER_INVALID, CORNER_DUPLICATE, EDGE_INVALID, EDGE_DUPLICATE, TWIST, FLIP, PARITY, WING, CENTER_ORBIT }

    data class Issue(val code: Code, val message: String, val stickers: List<Int> = emptyList())

    data class Result(val issues: List<Issue>) {
        val ok get() = issues.isEmpty()
        val first get() = issues.firstOrNull()
    }

    fun validate(s: CubeState): Result {
        val n = s.n
        val issues = ArrayList<Issue>()
        val names = CubeColors.NAMES_VI

        // 1. Đếm màu
        val counts = IntArray(6)
        for (b in s.stickers) counts[b.toInt()]++
        for (c in 0 until 6) if (counts[c] != n * n) {
            val st = s.stickers.indices.filter { s[it] == c }
            issues.add(Issue(Code.COLOR_COUNT, "Màu ${names[c]} có ${counts[c]} ô, cần ${n * n} ô.", if (counts[c] > n * n) st else emptyList()))
        }
        if (issues.isNotEmpty()) return Result(issues)

        val p = Pieces.of(n)

        // 2. Hệ quy chiếu: màu của từng mặt
        val faceColor = IntArray(6)
        if (n % 2 == 1) {
            for (f in 0 until 6) faceColor[f] = s.centerColor(f)
            val centers = (0 until 6).map { s.geo.index(it, n / 2, n / 2) }
            if (faceColor.toSet().size != 6 || (0 until 3).any { faceColor[it + 3] != (faceColor[it] + 3) % 6 }) {
                return Result(listOf(Issue(Code.CENTERS, "Các ô tâm không đúng: mỗi mặt một màu, trắng đối vàng, xanh lá đối xanh dương, đỏ đối cam.", centers)))
            }
        } else {
            val ulb = p.corners[2]
            faceColor[U] = s[ulb[0]]; faceColor[L] = s[ulb[1]]; faceColor[B] = s[ulb[2]]
            faceColor[D] = (faceColor[U] + 3) % 6; faceColor[Geometry.R] = (faceColor[L] + 3) % 6; faceColor[Geometry.F] = (faceColor[B] + 3) % 6
            if (faceColor.toSet().size != 6) return Result(listOf(Issue(Code.CORNER_INVALID, "Góc trên-trái-sau có tổ hợp màu không tồn tại.", ulb.toList())))
        }
        val isUD = { c: Int -> c == faceColor[U] || c == faceColor[D] }

        // 3. Góc
        val solvedCorners = p.corners.map { slot -> IntArray(3) { faceColor[faceOfSticker(s, slot[it])] } }
        val cornerPerm = IntArray(8) { -1 }
        var twistSum = 0
        var cornersOk = true
        for ((j, slot) in p.corners.withIndex()) {
            val a = IntArray(3) { s[slot[it]] }
            val t = (0..2).firstOrNull { isUD(a[it]) }
            val rotated = if (t == null) null else IntArray(3) { a[(it + t) % 3] }
            val id = if (rotated == null) -1 else solvedCorners.indexOfFirst { it.contentEquals(rotated) }
            if (id < 0) {
                issues.add(Issue(Code.CORNER_INVALID, "Góc này có tổ hợp màu không tồn tại (kiểm tra lại 3 ô của góc).", slot.toList()))
                cornersOk = false; continue
            }
            if (cornerPerm.contains(id)) {
                issues.add(Issue(Code.CORNER_DUPLICATE, "Có hai góc giống hệt nhau.", slot.toList()))
                cornersOk = false; continue
            }
            cornerPerm[j] = id
            twistSum += t!!
        }
        if (cornersOk && twistSum % 3 != 0) {
            issues.add(Issue(Code.TWIST, "Có một góc bị vặn lệch. Có thể khối từng bị vặn góc, hoặc một ô góc bị nhập sai màu."))
        }

        // 4. Cạnh giữa (khối lẻ)
        var edgesOk = n % 2 == 1
        val edgePerm = IntArray(12) { -1 }
        if (n % 2 == 1) {
            val solvedEdges = p.edges.map { slot -> IntArray(2) { faceColor[faceOfSticker(s, slot[it])] } }
            var flipSum = 0
            for ((j, slot) in p.edges.withIndex()) {
                val a = IntArray(2) { s[slot[it]] }
                var id = solvedEdges.indexOfFirst { it.contentEquals(a) }
                var flip = 0
                if (id < 0) { id = solvedEdges.indexOfFirst { it[0] == a[1] && it[1] == a[0] }; flip = 1 }
                if (id < 0) {
                    issues.add(Issue(Code.EDGE_INVALID, "Cạnh này có cặp màu không tồn tại.", slot.toList()))
                    edgesOk = false; continue
                }
                if (edgePerm.contains(id)) {
                    issues.add(Issue(Code.EDGE_DUPLICATE, "Có hai cạnh giống hệt nhau.", slot.toList()))
                    edgesOk = false; continue
                }
                edgePerm[j] = id
                flipSum += flip
            }
            if (edgesOk && flipSum % 2 != 0) issues.add(Issue(Code.FLIP, "Có một cạnh bị lật ngược. Có thể khối từng bị tháo ra, hoặc một ô cạnh bị nhập sai màu."))
        }
        if (cornersOk && edgesOk && parity(cornerPerm) != parity(edgePerm)) {
            issues.add(Issue(Code.PARITY, "Có hai mảnh bị đổi chỗ cho nhau. Có thể khối từng bị tháo lắp sai, hoặc nhập nhầm màu."))
        }

        // 5. Wing (4x4, 5x5): tập cặp màu có hướng phải trùng với khối đã giải
        if (p.wings.isNotEmpty()) {
            val solved = CubeState.solved(n)
            val expected = p.wings.map { solved[it[0]] * 6 + solved[it[1]] }.groupingBy { it }.eachCount()
            val actual = p.wings.map { s[it[0]] * 6 + s[it[1]] }
            val seen = HashMap<Int, Int>()
            for ((j, key) in actual.withIndex()) {
                val c = (seen[key] ?: 0) + 1
                seen[key] = c
                if (c > (expected[key] ?: 0)) {
                    issues.add(Issue(Code.WING, "Ô cạnh này có vẻ nhập sai màu hoặc sai hướng mặt.", p.wings[j].toList()))
                }
            }
        }

        // 6. Tâm theo quỹ đạo
        for (orbit in p.centerOrbits) {
            if (orbit.size <= 6) continue // tâm cố định đã kiểm ở trên
            val per = orbit.size / 6
            val cc = IntArray(6)
            for (i in orbit) cc[s[i]]++
            for (c in 0 until 6) if (cc[c] != per) {
                issues.add(Issue(Code.CENTER_ORBIT, "Ô tâm màu ${names[c]} không khớp: có ${cc[c]} ô loại này, cần $per.", orbit.filter { s[it] == c }))
            }
        }
        return Result(issues)
    }

    private fun faceOfSticker(s: CubeState, i: Int) = s.geo.faceOf(i)

    /** Chẵn lẻ của hoán vị (0 chẵn, 1 lẻ). */
    fun parity(perm: IntArray): Int {
        val seen = BooleanArray(perm.size)
        var swaps = 0
        for (i in perm.indices) {
            if (seen[i]) continue
            var j = i; var len = 0
            while (!seen[j]) { seen[j] = true; j = perm[j]; len++ }
            swaps += len - 1
        }
        return swaps and 1
    }

}
