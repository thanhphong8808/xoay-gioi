package vn.xoaygioi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.AlgTools
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.inverse
import vn.xoaygioi.cube.text
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.QuickSolver

/**
 * Trợ giúp giải ngay trên khối ảo. Khối 3x3: chỉ từng bước theo cách 7 bước đã học, hoặc lời giải ngắn nhất.
 * Khối 4x4/5x5: đưa khối về bằng cách đi ngược các nước đã xoay. Người chơi tự xoay cũng được: app tự nhận ra
 * và chỉ tiếp nước kế; nếu xoay khác đi thì app tính lại.
 */
class SolveHelper(private val model: CubeModel, private val scope: CoroutineScope) {

    enum class Mode(val label: String) { LBL("Theo 7 bước"), QUICK("Ít nước nhất"), REVERSE("Đi ngược") }

    /** Một đoạn hướng dẫn: tiêu đề, giải thích, các nước, và trạng thái sau mỗi nước để nhận ra người chơi đang ở đâu. */
    class Plan(val title: String, val detail: String, val stage: String?, val moves: Alg, val start: CubeState, val focus: List<Int>) {
        val expected: List<CubeState> = moves.runningFold(start) { s, m -> s.apply(m) }
    }

    var mode by mutableStateOf(Mode.LBL)
    var plan by mutableStateOf<Plan?>(null); private set
    var progress by mutableIntStateOf(0); private set
    var computing by mutableStateOf(false); private set
    var solved by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var autoplay by mutableStateOf(false); private set
    private var job: Job? = null

    fun modesFor(n: Int) = if (n == 3) listOf(Mode.LBL, Mode.QUICK) else listOf(Mode.REVERSE)

    /** Gọi mỗi khi khối đổi (sau mỗi nước, khi đặt lại, khi đổi kích thước). */
    fun onState(s: CubeState) {
        if (s.n == 3 && mode == Mode.REVERSE) mode = Mode.LBL
        if (s.n != 3) mode = Mode.REVERSE
        error = null
        if (s.isSolved()) {
            job?.cancel(); plan = null; solved = true; computing = false; autoplay = false
            model.hint = null; model.focus = emptySet(); model.speed = 1f
            return
        }
        solved = false
        val p = plan
        if (p != null && p.start.n == s.n) {
            val idx = p.expected.indexOfLast { it == s }
            if (idx in 0 until p.moves.size) { progress = idx; updateVisuals(); return }
        }
        recompute(s)
    }

    fun recompute(s: CubeState = model.state) {
        job?.cancel()
        computing = true
        val m = mode
        job = scope.launch {
            val np = withContext(Dispatchers.Default) { build(s, m) }
            if (model.state != s) return@launch   // khối đã đổi, lần gọi sau sẽ tính lại
            computing = false
            if (np == null) { plan = null; error = errorText(s.n); model.hint = null; return@launch }
            plan = np; progress = 0
            updateVisuals()
        }
    }

    private fun errorText(n: Int) = if (n == 3) "Không tìm được lời giải cho khối này." else
        "Không biết khối này đã được xoay thế nào (ví dụ vừa mở lại app). Bấm Đặt lại rồi Xáo trộn để dùng trợ giúp."

    private fun build(s: CubeState, m: Mode): Plan? = when {
        s.n == 3 && m == Mode.LBL -> LblSolver.nextStep(s)?.let { st ->
            Plan(st.title, st.detail, "Bước ${st.stage.lesson}/7 · ${st.stage.title} · ${LblSolver.progress(s)}", st.moves, s, st.focus)
        }
        s.n == 3 -> QuickSolver.solve(s)?.let { Plan("Lời giải ngắn nhất", "Thuật toán máy tính (Kociemba) tìm cách giải ít nước nhất. Không theo bước nào, chỉ để xem nhanh.", null, it, s, emptyList()) }
        else -> model.trailSnapshot()?.let { t ->
            val back = AlgTools.simplify(t.inverse(), s.n)
            if (!s.apply(back).isSolved()) null
            else Plan("Đi ngược các nước đã xoay", "App chưa có bài dạy giải ${s.n}x${s.n}, nên trợ giúp đưa khối về như cũ bằng cách làm ngược lại các nước bạn đã xoay.", null, back, s, emptyList())
        }
    }

    private fun updateVisuals() {
        val p = plan ?: return
        model.hint = p.moves.getOrNull(progress)
        model.focus = if (p.focus.isNotEmpty()) track(p.focus, p.moves.take(progress), p.start.n) else emptySet()
    }

    /** Làm giúp nước kế tiếp. */
    fun doNext() {
        val p = plan ?: return
        val i = progress + model.pending
        if (i < p.moves.size) model.enqueue(p.moves[i])
    }

    /** Làm hết đoạn đang hướng dẫn. */
    fun doStep() {
        val p = plan ?: return
        val i = progress + model.pending
        if (i < p.moves.size) model.enqueue(p.moves.subList(i, p.moves.size))
    }

    /** Giải hết cho xem (nhanh hơn bình thường). */
    fun solveAll() {
        val s = model.state
        if (s.isSolved() || model.pending > 0) return
        autoplay = true
        computing = true
        val m = mode
        job?.cancel()
        job = scope.launch {
            val moves = withContext(Dispatchers.Default) {
                when {
                    s.n == 3 && m == Mode.LBL -> LblSolver.solve(s).flatMap { it.moves }
                    else -> build(s, m)?.moves
                }
            }
            computing = false
            if (moves == null || model.state != s) { autoplay = false; return@launch }
            model.speed = 2.2f
            model.enqueue(moves)
        }
    }

    fun close() {
        job?.cancel(); plan = null; computing = false; autoplay = false
        model.hint = null; model.focus = emptySet(); model.speed = 1f
    }
}

@Composable
fun SolveHelperCard(h: SolveHelper, n: Int, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    XCard(Modifier.padding(top = 10.dp), color = cs.primaryContainer.copy(alpha = if (Xg.extra.dark) 0.30f else 0.45f), border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TRỢ GIÚP GIẢI", style = MaterialTheme.typography.labelMedium, color = cs.primary, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Tắt trợ giúp giải") }
        }
        val modes = h.modesFor(n)
        if (modes.size > 1) Segmented(modes, h.mode, { it.label }, modifier = Modifier.padding(bottom = 10.dp)) {
            if (h.mode != it) { h.mode = it; h.recompute() }
        }
        val p = h.plan
        when {
            h.solved -> InfoBanner("Khối đã giải xong! Bấm Xáo trộn để chơi tiếp.", Tone.SUCCESS)
            h.error != null -> InfoBanner(h.error!!, Tone.WARN)
            p == null || h.computing && !h.autoplay -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp))
                Text("Đang tính lời giải…", style = MaterialTheme.typography.bodyMedium)
            }
            else -> {
                val p = p ?: return@XCard
                p.stage?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
                Text(p.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 2.dp))
                Text(p.detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                if (p.moves.size <= 40) AlgKeys(p.moves.text(), Modifier.padding(top = 10.dp), small = true, highlightIndex = h.progress, done = h.progress)
                val next = p.moves.getOrNull(h.progress)
                if (next != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    Box(Modifier.clearAndSetSemantics { contentDescription = "Nước nên làm: ${next.label}" }) {
                        KeyCap(next.label, fontSize = 24.sp, highlighted = true, minWidth = 60.dp, height = 56.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Nước ${h.progress + 1}/${p.moves.size}" + if (h.autoplay) " · đang giải giúp" else "",
                            style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        Text(MoveText.describe(next.label), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (!h.autoplay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                        BigButton("Làm 1 nước", { h.doNext() }, Modifier.weight(1f), icon = Icons.Rounded.SkipNext, kind = BtnKind.TONAL)
                        BigButton(if (h.mode == SolveHelper.Mode.LBL) "Làm hết bước này" else "Làm hết", { h.doStep() }, Modifier.weight(1f),
                            icon = Icons.Rounded.FastForward, kind = BtnKind.TONAL)
                    }
                    BigButton("Giải hết cho tôi xem", { h.solveAll() }, Modifier.padding(top = 8.dp).fillMaxWidth(), icon = Icons.Rounded.Bolt, kind = BtnKind.OUTLINE)
                    Text("Bạn cũng có thể tự xoay theo phím sáng: app tự nhận ra và chỉ tiếp nước sau. Xoay khác đi thì app tính lại.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
