package vn.xoaygioi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Validator
import vn.xoaygioi.cube.text
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.QuickSolver
import vn.xoaygioi.solver.SolveStep
import vn.xoaygioi.solver.Stage

private enum class Phase { CHOOSE, SCAN, PAINT, CONFIRM, MODE, LOADING, GUIDE }

/** Một phiên hướng dẫn: danh sách bước, vị trí hiện tại, mức gợi ý. */
private class Session(start: CubeState, val steps: List<SolveStep>, val quick: Boolean) {
    var stepIdx by mutableIntStateOf(0)
    var moveIdx by mutableIntStateOf(0)
    var hint by mutableIntStateOf(1)
    var cube by mutableStateOf(start)
    val step: SolveStep? get() = steps.getOrNull(stepIdx)
    val done get() = stepIdx >= steps.size
}

/** Theo dõi vị trí các sticker sau một chuỗi nước. */
fun track(indices: List<Int>, moves: Alg, n: Int): Set<Int> {
    val geo = Geometry.of(n)
    var cur = indices
    for (m in moves) { val p = geo.permutation(m.axis, m.from, m.to, m.quarter); cur = cur.map { p[it] } }
    return cur.toSet()
}

@Composable
fun AssistantScreen(app: AppState, start: String?) {
    val model = app.assistant
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.CHOOSE) }
    var candidate by remember { mutableStateOf(CubeState.solved(3)) }
    var paint by remember { mutableStateOf(emptyPaint()) }
    var paintColor by remember { mutableIntStateOf(CubeColors.WHITE) }
    var errors by remember { mutableStateOf(emptySet<Int>()) }
    var info by remember { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<Session?>(null) }
    /** Ô app chưa chắc màu sau khi quét camera (viền đỏ để người chơi so lại). */
    var scanUncertain by remember { mutableStateOf(emptySet<Int>()) }
    LaunchedEffect(Unit) { model.interactive = false }

    fun startGuide(s: CubeState, quick: Boolean, hint: Int = 1) {
        phase = Phase.LOADING
        model.reset(s)
        scope.launch {
            val steps = withContext(Dispatchers.Default) { if (quick) quickSteps(s) else LblSolver.solve(s) }
            session = Session(s, steps, quick).also { it.hint = if (quick) 4 else hint }
            phase = Phase.GUIDE
        }
    }

    fun confirm(s: CubeState) {
        val r = Validator.validate(s)
        if (r.ok) { candidate = s; model.reset(s); errors = emptySet(); info = null; phase = Phase.CONFIRM }
        else {
            errors = r.issues.flatMap { it.stickers }.toSet() + scanUncertain
            info = (if (scanUncertain.isNotEmpty()) "Quét xong nhưng có ô app chưa chắc màu (viền đỏ). " else "") + (r.first?.message ?: "")
            paint = IntArray(54) { s[it] }; phase = Phase.PAINT
        }
    }

    LaunchedEffect(start) {
        if (start == "scan" || start == "scan_demo") phase = Phase.SCAN
        if (start == "guide") {
            val s = withContext(Dispatchers.Default) { QuickSolver.randomState() }
            startGuide(s, quick = false, hint = 4)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Text("Trợ lý giải khối 3x3", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        when (phase) {
            Phase.CHOOSE -> {
                Text("Nhập trạng thái khối của bạn, app sẽ dẫn bạn giải từng bước.", Modifier.padding(vertical = 8.dp))
                info?.let { InfoBox(it) }
                ChoiceCard("Quét bằng camera", "Đưa lần lượt 6 mặt vào khung, app tự nhận màu và tự chụp. Nhanh nhất!") {
                    scanUncertain = emptySet(); info = null; phase = Phase.SCAN
                }
                ChoiceCard("Tô màu theo khối thật", "Cầm khối tâm trắng ở dưới, tâm xanh lá hướng về bạn, rồi tô 6 mặt.") {
                    scanUncertain = emptySet(); paint = emptyPaint(); errors = emptySet(); info = null; phase = Phase.PAINT
                }
                ChoiceCard("Lấy khối 3x3 từ tab Khối ảo", "Dùng khối bạn vừa xoay hoặc xáo trong tab Khối ảo.") {
                    scanUncertain = emptySet()
                    val s = app.playgroundStates[3] ?: app.playground.state.takeIf { it.n == 3 }
                    if (s == null || s.isSolved()) info = "Khối 3x3 trong tab Khối ảo đang giải xong. Hãy xáo trộn ở đó trước."
                    else confirm(s)
                }
                ChoiceCard("Xáo ngẫu nhiên để luyện", "App tạo một khối xáo trộn ngẫu nhiên. Bạn xáo khối thật giống vậy hoặc làm trên khối ảo.") {
                    scanUncertain = emptySet()
                    scope.launch { confirm(withContext(Dispatchers.Default) { QuickSolver.randomState() }) }
                }
            }
            Phase.SCAN -> ScanPanel(app, demo = start == "scan_demo",
                onDone = { r -> scanUncertain = r.uncertain; confirm(r.state) },
                onCancel = { phase = Phase.CHOOSE },
                onManual = { paint = emptyPaint(); errors = emptySet(); info = null; phase = Phase.PAINT })
            Phase.PAINT -> PaintPanel(paint, paintColor, errors, info,
                onPick = { paintColor = it },
                onTap = { i ->
                    val g = Geometry.of(3)
                    if (g.rowOf(i) == 1 && g.colOf(i) == 1) return@PaintPanel
                    paint = paint.copyOf().also { it[i] = paintColor }; errors = errors - i
                },
                onClear = { paint = emptyPaint(); errors = emptySet(); info = null },
                onCheck = {
                    val missing = paint.count { it < 0 }
                    if (missing > 0) { info = "Còn $missing ô chưa tô."; errors = paint.indices.filter { paint[it] < 0 }.toSet() }
                    else confirm(CubeState(3, ByteArray(54) { paint[it].toByte() }))
                },
                onBack = { phase = Phase.CHOOSE })
            Phase.CONFIRM -> {
                Text("Khối của bạn trông như thế này phải không? Xoay khối ảo để so sánh.", Modifier.padding(vertical = 8.dp))
                CubeSurface(model, Modifier.fillMaxWidth().aspectRatioSquare())
                if (scanUncertain.isNotEmpty()) InfoBox("Các ô viền đỏ là ô app chưa chắc màu. Hãy so với khối thật; nếu sai, bấm Sửa lại để chạm đổi màu.")
                CubeNet(3, IntArray(54) { candidate[it] }, Modifier.padding(vertical = 8.dp), errors = scanUncertain)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { phase = Phase.MODE }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Đúng rồi, tiếp tục") }
                    OutlinedButton(onClick = { paint = IntArray(54) { candidate[it] }; phase = Phase.PAINT }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Sửa lại") }
                }
            }
            Phase.MODE -> {
                Text("Chọn cách hướng dẫn:", Modifier.padding(vertical = 8.dp))
                val stage = LblSolver.detectStage(candidate)
                ChoiceCard("Hướng dẫn 7 bước", "Theo đúng cách đã học (giải theo tầng). Khối của bạn đang ở: ${stage.title}.") { startGuide(candidate, quick = false) }
                ChoiceCard("Giải nhanh (~20 nước)", "Chỉ khôi phục khối, ít nước nhất. Không dạy theo bước.") { startGuide(candidate, quick = true) }
                TextButton(onClick = { phase = Phase.CHOOSE }) { Text("Quay lại") }
            }
            Phase.LOADING -> Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(28.dp)); Spacer(Modifier.size(12.dp)); Text("Đang tìm lời giải…")
            }
            Phase.GUIDE -> session?.let { s ->
                GuidePanel(app, s,
                    onReenter = { paint = IntArray(54) { s.cube[it] }; info = "Tô lại cho giống khối thật của bạn, rồi bấm Kiểm tra."; errors = emptySet(); phase = Phase.PAINT },
                    onNew = { session = null; phase = Phase.CHOOSE; model.focus = emptySet(); model.hint = null })
            }
        }
    }
}

private fun emptyPaint(): IntArray {
    val g = Geometry.of(3)
    return IntArray(54) { i -> if (g.rowOf(i) == 1 && g.colOf(i) == 1) g.faceOf(i) else -1 }
}

/** Lời giải min2phase chia thành các nhóm 4 nước. */
private fun quickSteps(s: CubeState): List<SolveStep> {
    val sol = QuickSolver.solve(s) ?: return emptyList()
    return sol.chunked(4).mapIndexed { i, part ->
        val a = i * 4 + 1; val b = i * 4 + part.size
        SolveStep(Stage.DONE, "Nước $a–$b / ${sol.size}", "Làm lần lượt các nước dưới đây. Giữ nguyên cách cầm: tâm như hình.", part, part.text())
    }
}

@Composable
private fun InfoBox(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer) {
    Card(colors = CardDefaults.cardColors(containerColor = color), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text, Modifier.padding(12.dp))
    }
}

@Composable
private fun ChoiceCard(title: String, subtitle: String, enabled: Boolean = true, onClick: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 5.dp).let { if (enabled) it.clickable(onClick = onClick) else it }) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaintPanel(
    paint: IntArray, color: Int, errors: Set<Int>, info: String?,
    onPick: (Int) -> Unit, onTap: (Int) -> Unit, onClear: () -> Unit, onCheck: () -> Unit, onBack: () -> Unit,
) {
    Text("Cầm khối: tâm trắng ở dưới, tâm xanh lá hướng về bạn. Chọn màu rồi chạm vào ô để tô.", Modifier.padding(vertical = 6.dp))
    Text("Mặt trên: nghiêng khối để mặt trên hướng về bạn. Mặt dưới: lật để mặt dưới hướng về bạn, mặt trước lên trên. Mặt sau: xoay khối nửa vòng.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    info?.let { InfoBox(it, MaterialTheme.colorScheme.errorContainer) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        for (c in listOf(CubeColors.WHITE, CubeColors.YELLOW, CubeColors.GREEN, CubeColors.BLUE, CubeColors.RED, CubeColors.ORANGE)) {
            val count = paint.count { it == c }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(40.dp).background(stickerColor(c), CircleShape)
                    .border(if (c == color) 4.dp else 1.dp, if (c == color) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .clickable { onPick(c) })
                Text("$count/9", fontSize = 11.sp, color = if (count > 9) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    CubeNet(3, paint, errors = errors, onTap = onTap)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        Button(onClick = onCheck, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Kiểm tra") }
        OutlinedButton(onClick = onClear, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Xoá hết") }
        TextButton(onClick = onBack) { Text("Quay lại") }
    }
    Text("Mẹo: tên màu của ô đang chọn là ${CubeColors.NAMES_VI[color]}.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun GuidePanel(app: AppState, s: Session, onReenter: () -> Unit, onNew: () -> Unit) {
    val model = app.assistant
    val step = s.step

    // Cập nhật làm nổi bật / nước sắp làm theo mức gợi ý
    LaunchedEffect(s.stepIdx, s.moveIdx, s.hint) {
        val st = s.step
        if (st == null) { model.focus = emptySet(); model.hint = null; return@LaunchedEffect }
        model.focus = if (st.focus.isNotEmpty()) track(st.focus, st.moves.take(s.moveIdx), 3) else emptySet()
        model.hint = if (s.hint >= 4) st.moves.getOrNull(s.moveIdx) else null
    }

    fun advance() { s.stepIdx++; s.moveIdx = 0; s.hint = if (s.quick) 4 else 1 }
    fun doMove() {
        val st = s.step ?: return
        val m = st.moves[s.moveIdx]
        model.enqueue(m); s.cube = s.cube.apply(m); s.moveIdx++
        if (s.moveIdx >= st.moves.size) advance()
    }
    fun back() {
        val st = s.step ?: return
        if (s.moveIdx == 0) return
        s.moveIdx--
        val m = st.moves[s.moveIdx].inverse()
        model.enqueue(m); s.cube = s.cube.apply(m)
    }
    fun finishStep() {
        val st = s.step ?: return
        val rest = st.moves.drop(s.moveIdx)
        model.enqueue(rest); s.cube = s.cube.apply(rest)
        advance()
    }

    if (s.done) {
        CubeSurface(model, Modifier.fillMaxWidth().aspectRatioSquare())
        InfoBox("Khối đã được giải! Bạn làm tốt lắm.", MaterialTheme.colorScheme.tertiaryContainer)
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("Giải khối khác") }
        return
    }
    step!!
    val total = s.steps.size
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        AssistChip(onClick = {}, label = {
            Text(if (s.quick) "Giải nhanh" else "Bước ${step.stage.lesson}/7 · ${step.stage.title}", fontWeight = FontWeight.Bold)
        })
        Spacer(Modifier.size(8.dp))
        if (!s.quick) Text(LblSolver.progress(s.cube), style = MaterialTheme.typography.bodySmall)
    }
    LinearProgressIndicator(progress = { s.stepIdx.toFloat() / total }, modifier = Modifier.fillMaxWidth())
    CubeSurface(model, Modifier.fillMaxWidth().aspectRatioSquare())

    ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(step.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (s.hint >= 2) Text(step.detail, Modifier.padding(top = 4.dp))
            if (s.hint >= 3) Text("Các nước: ${step.moves.text()}", Modifier.padding(top = 6.dp), fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary)
            if (s.hint >= 4) {
                val m = step.moves[s.moveIdx]
                Spacer(Modifier.height(8.dp))
                Text("Nước ${s.moveIdx + 1}/${step.moves.size}", style = MaterialTheme.typography.labelMedium)
                Text(m.label, fontSize = 40.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.secondary)
                Text(MoveText.describe(m.label))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = ::back, enabled = s.moveIdx > 0, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("◀ Lùi") }
                    Button(onClick = ::doMove, modifier = Modifier.weight(2f), contentPadding = TightPadding) { Text("Đã xoay xong ▶") }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.hint < 4) FilledTonalButton(onClick = { s.hint++ }, modifier = Modifier.weight(1f), contentPadding = TightPadding) {
            Text(when (s.hint) { 1 -> "Gợi ý thêm"; 2 -> "Cho xem các nước"; else -> "Chỉ từng nước" })
        }
        Button(onClick = ::finishStep, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Tôi đã làm xong bước này") }
    }
    TextButton(onClick = onReenter) { Text("Khối thật của tôi khác hình này") }
    TextButton(onClick = onNew) { Text("Bắt đầu lại") }
    Text("Bước ${s.stepIdx + 1}/$total của lời giải", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
