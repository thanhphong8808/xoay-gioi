package vn.xoaygioi.cube

/** Một lượt giải: thời gian (ms) và phạt theo luật WCA. */
data class Solve(val timeMs: Long, val penalty: Penalty = Penalty.OK, val scramble: String = "", val at: Long = 0L) {
    /** Thời gian tính điểm, null nếu DNF. */
    val effective: Long? get() = when (penalty) { Penalty.OK -> timeMs; Penalty.PLUS2 -> timeMs + 2000; Penalty.DNF -> null }
}

enum class Penalty { OK, PLUS2, DNF }

/** Thống kê kiểu WCA: ao5/ao12 bỏ 1 nhanh nhất và 1 chậm nhất; ao50/ao100 bỏ 5% mỗi đầu. DNF tính là chậm nhất. */
object TimerStats {

    sealed interface Avg {
        data object NotEnough : Avg
        data object Dnf : Avg
        data class Time(val ms: Long) : Avg
    }

    fun trimCount(size: Int) = if (size < 12) 1 else kotlin.math.ceil(size * 0.05).toInt()

    /** Trung bình của [size] lượt gần nhất trong [solves] (lượt mới nhất ở cuối danh sách). */
    fun average(solves: List<Solve>, size: Int): Avg {
        if (solves.size < size) return Avg.NotEnough
        val window = solves.takeLast(size).map { it.effective }
        val trim = trimCount(size)
        val dnf = window.count { it == null }
        if (dnf > trim) return Avg.Dnf
        val sorted = window.sortedWith(compareBy(nullsLast()) { it })
        val kept = sorted.subList(trim, size - trim).map { it!! }
        return Avg.Time(Math.round(kept.average()))
    }

    fun best(solves: List<Solve>): Long? = solves.mapNotNull { it.effective }.minOrNull()

    /** Luật quan sát: bắt đầu sau 15 giây bị +2, sau 17 giây là DNF. */
    fun inspectionPenalty(inspectionMs: Long): Penalty = when {
        inspectionMs <= 15_000 -> Penalty.OK
        inspectionMs <= 17_000 -> Penalty.PLUS2
        else -> Penalty.DNF
    }

    /** 12.34 hoặc 1:02.34 */
    fun format(ms: Long?): String {
        if (ms == null) return "DNF"
        val cs = (ms / 10) % 100
        val totalS = ms / 1000
        val m = totalS / 60
        val sec = totalS % 60
        return if (m > 0) "%d:%02d.%02d".format(m, sec, cs) else "%d.%02d".format(sec, cs)
    }

    fun format(a: Avg): String = when (a) { Avg.NotEnough -> "–"; Avg.Dnf -> "DNF"; is Avg.Time -> format(a.ms) }
}
