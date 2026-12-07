package vn.xoaygioi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        ScreenHeader("Trợ lý giải khối 3x3", when (phase) {
            Phase.CHOOSE -> "Cho app biết khối của bạn đang thế nào, app sẽ dẫn bạn giải từng bước."
            Phase.SCAN -> "Quét lần lượt 6 mặt. App tự nhận màu và tự chụp."
            Phase.PAINT -> "Tô màu từng ô cho giống khối thật."
            Phase.CONFIRM -> "Kiểm tra lại trước khi bắt đầu."
            Phase.MODE -> "Chọn cách hướng dẫn phù hợp với bạn."
            Phase.LOADING -> null
            Phase.GUIDE -> null
        }, Modifier.padding(top = 8.dp))
        when (phase) {
            Phase.CHOOSE -> {
                info?.let { InfoBanner(it, Tone.WARN) }
                MethodCard(Icons.Rounded.PhotoCamera, "Quét bằng camera", "Đưa lần lượt 6 mặt vào khung, app tự nhận màu và tự chụp.", cs.primary, badge = "NHANH NHẤT") {
                    scanUncertain = emptySet(); info = null; phase = Phase.SCAN
                }
                MethodCard(Icons.Rounded.Palette, "Tô màu theo khối thật", "Cầm khối tâm trắng ở dưới, tâm xanh lá hướng về bạn, rồi tô 6 mặt.", cs.secondary) {
                    scanUncertain = emptySet(); paint = emptyPaint(); errors = emptySet(); info = null; phase = Phase.PAINT
                }
                MethodCard(Icons.Rounded.ViewInAr, "Lấy khối 3x3 từ tab Khối ảo", "Dùng khối bạn vừa xoay hoặc xáo trộn trên khối ảo.", cs.tertiary) {
                    scanUncertain = emptySet()
                    val s = app.playgroundStates[3] ?: app.playground.state.takeIf { it.n == 3 }
                    if (s == null || s.isSolved()) info = "Khối 3x3 trong tab Khối ảo đang giải xong. Hãy xáo trộn ở đó trước."
                    else confirm(s)
                }
                MethodCard(Icons.Rounded.Shuffle, "Xáo ngẫu nhiên để luyện", "App tạo một khối xáo trộn. Bạn xáo khối thật giống vậy hoặc làm trên khối ảo.", Palette.Red) {
                    scanUncertain = emptySet()
                    scope.launch { confirm(withContext(Dispatchers.Default) { QuickSolver.randomState() }) }
                }
                InfoBanner("Cách cầm chuẩn khi giải: tâm trắng ở dưới, tâm xanh lá hướng về bạn.", Tone.TIP, Modifier.padding(top = 8.dp, bottom = 20.dp))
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
                StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }
                Text("Khối của bạn trông như thế này phải không? Xoay khối ảo để so sánh.", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 10.dp))
                if (scanUncertain.isNotEmpty()) InfoBanner("Các ô viền đỏ là ô app chưa chắc màu. Hãy so với khối thật; nếu sai, bấm Sửa lại để chạm đổi màu.", Tone.WARN)
                XCard(Modifier.padding(vertical = 8.dp), padding = PaddingValues(12.dp)) {
                    CubeNet(3, IntArray(54) { candidate[it] }, errors = scanUncertain)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 20.dp)) {
                    BigButton("Đúng rồi, tiếp tục", { phase = Phase.MODE }, Modifier.weight(1.5f))
                    BigButton("Sửa lại", { paint = IntArray(54) { candidate[it] }; phase = Phase.PAINT }, Modifier.weight(1f), icon = Icons.Rounded.Edit, kind = BtnKind.OUTLINE)
                }
            }
            Phase.MODE -> {
                val stage = LblSolver.detectStage(candidate)
                MethodCard(Icons.Rounded.School, "Hướng dẫn 7 bước", "Theo đúng cách đã học (giải theo tầng). Khối của bạn đang ở: ${stage.title}.",
                    cs.primary, badge = "KHUYÊN DÙNG") { startGuide(candidate, quick = false) }
                MethodCard(Icons.Rounded.Bolt, "Giải nhanh (~20 nước)", "Chỉ khôi phục khối, ít nước nhất. Không dạy theo bước.", cs.secondary) { startGuide(candidate, quick = true) }
                TextButton(onClick = { phase = Phase.CHOOSE }) { Text("Quay lại") }
            }
            Phase.LOADING -> XCard(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp); Spacer(Modifier.size(14.dp))
                    Text("Đang tìm lời giải…", style = MaterialTheme.typography.titleSmall)
                }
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
private fun PaintPanel(
    paint: IntArray, color: Int, errors: Set<Int>, info: String?,
    onPick: (Int) -> Unit, onTap: (Int) -> Unit, onClear: () -> Unit, onCheck: () -> Unit, onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    InfoBanner("Cầm khối: tâm trắng ở dưới, tâm xanh lá hướng về bạn. Chọn màu rồi chạm vào ô để tô.", Tone.INFO)
    Text("Mặt trên: nghiêng khối để mặt trên hướng về bạn. Mặt dưới: lật để mặt dưới hướng về bạn, mặt trước lên trên. Mặt sau: xoay khối nửa vòng.",
        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
    info?.let { InfoBanner(it, Tone.ERROR) }
    XCard(Modifier.padding(vertical = 8.dp), padding = PaddingValues(12.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            for (c in listOf(CubeColors.WHITE, CubeColors.YELLOW, CubeColors.GREEN, CubeColors.BLUE, CubeColors.RED, CubeColors.ORANGE)) {
                val count = paint.count { it == c }
                val sel = c == color
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(44.dp).border(if (sel) 3.dp else 0.dp, if (sel) cs.primary else Color.Transparent, CircleShape).padding(4.dp)
                        .clip(CircleShape).background(stickerColor(c)).border(1.dp, Color(0x33000000), CircleShape)
                        .clickable { onPick(c) }, contentAlignment = Alignment.Center) {
                        if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (c == CubeColors.WHITE || c == CubeColors.YELLOW) Color(0xFF12152A) else Color.White,
                            modifier = Modifier.size(18.dp))
                    }
                    Text("$count/9", style = MaterialTheme.typography.labelSmall, color = if (count > 9) cs.error else cs.onSurfaceVariant)
                }
            }
        }
        CubeNet(3, paint, errors = errors, onTap = onTap)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton("Kiểm tra", onCheck, Modifier.weight(1f), icon = Icons.Rounded.Check)
        BigButton("Xoá hết", onClear, Modifier.weight(1f), kind = BtnKind.OUTLINE)
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
        Text("Đang chọn màu ${CubeColors.NAMES_VI[color]}.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = onBack) { Text("Quay lại") }
    }
}

@Composable
private fun GuidePanel(app: AppState, s: Session, onReenter: () -> Unit, onNew: () -> Unit) {
    val model = app.assistant
    val step = s.step
    val cs = MaterialTheme.colorScheme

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
        StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }
        InfoBanner("Khối đã được giải! Bạn làm tốt lắm.", Tone.SUCCESS, Modifier.padding(top = 8.dp))
        BigButton("Giải khối khác", onNew, Modifier.fillMaxWidth().padding(bottom = 20.dp), icon = Icons.Rounded.Refresh)
        return
    }
    step!!
    val total = s.steps.size
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
        Pill(if (s.quick) "GIẢI NHANH" else "BƯỚC ${step.stage.lesson}/7", cs.primary, cs.onPrimary)
        Spacer(Modifier.size(8.dp))
        Text(if (s.quick) "Lời giải ngắn nhất" else step.stage.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
        if (!s.quick) Text(LblSolver.progress(s.cube), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
    }
    ProgressLine(s.stepIdx.toFloat() / total, Modifier.padding(bottom = 10.dp))
    StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }

    XCard(Modifier.padding(vertical = 10.dp)) {
        Text(step.title, style = MaterialTheme.typography.titleLarge)
        if (s.hint >= 2) Text(step.detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        if (s.hint >= 3) {
            Text("Các nước của bước", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            AlgKeys(step.moves.text(), small = true, highlightIndex = if (s.hint >= 4) s.moveIdx else -1)
        }
        if (s.hint >= 4) {
            val m = step.moves[s.moveIdx]
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp)) {
                KeyCap(m.label, fontSize = 30.sp, highlighted = true, minWidth = 76.dp, height = 70.dp)
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Nước ${s.moveIdx + 1}/${step.moves.size}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Text(MoveText.describe(m.label), style = MaterialTheme.typography.titleSmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                BigButton("Lùi", ::back, Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.Undo, enabled = s.moveIdx > 0, kind = BtnKind.OUTLINE)
                BigButton("Đã xoay xong", ::doMove, Modifier.weight(2f), icon = Icons.Rounded.Check)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.hint < 4) BigButton(when (s.hint) { 1 -> "Gợi ý thêm"; 2 -> "Cho xem các nước"; else -> "Chỉ từng nước" }, { s.hint++ }, Modifier.weight(1f),
            icon = Icons.Rounded.Lightbulb, kind = BtnKind.TONAL)
        BigButton("Tôi đã làm xong bước này", ::finishStep, Modifier.weight(1f), kind = if (s.hint >= 4) BtnKind.OUTLINE else BtnKind.PRIMARY)
    }
    Column(Modifier.padding(top = 4.dp)) {
        TextButton(onClick = onReenter) { Text("Khối thật của tôi khác hình này") }
        TextButton(onClick = onNew) { Text("Bắt đầu lại") }
    }
    Text("Bước ${s.stepIdx + 1}/$total của lời giải", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 20.dp))
}
