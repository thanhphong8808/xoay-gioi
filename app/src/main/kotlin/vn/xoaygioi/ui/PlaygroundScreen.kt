package vn.xoaygioi.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.cases.CaseLibrary

/** Khối ảo tự do 3x3 / 4x4 / 5x5: vuốt hoặc bấm nút để xoay, xáo trộn, hoàn tác, nhờ giải, luyện tình huống. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaygroundScreen(app: AppState, onFullscreen: () -> Unit = {}, start: String? = null) {
    val deep = start?.takeIf { it.startsWith("library") || it.startsWith("case") }
    var library by rememberSaveable { mutableStateOf(deep != null) }
    LaunchedEffect(app.openLibrary) { if (app.openLibrary) { library = true; app.openLibrary = false } }
    if (library) {
        CaseLibraryScreen(app,
            startCase = when (deep) { "case" -> "pll-T"; "case_f2l" -> "f2l-10"; else -> null },
            startSet = deep?.substringAfter("library_", "")?.takeIf { it.isNotEmpty() && deep.startsWith("library_") },
            onClose = { library = false })
        return
    }
    val model = app.playground
    val scope = rememberCoroutineScope()
    val helper = remember { SolveHelper(model, scope) }
    var helpOn by rememberSaveable { mutableStateOf(false) }
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(helpOn, helper.plan == null) { if (helpOn) { delay(250); bring.bringIntoView() } }
    var n by remember { mutableIntStateOf(model.state.n) }
    var cube by remember { mutableStateOf(model.state) }
    val history = remember { mutableStateListOf<Move>() }
    var showNet by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Vuốt trên khối để xoay một lớp. Muốn xem mặt khác: bấm mũi tên dưới khối, vuốt ra ngoài khối hoặc kéo bằng 2 ngón. Chạm đúp để về góc nhìn chuẩn.") }
    var scrambled by remember { mutableStateOf(false) }

    DisposableEffect(model) {
        val mine = CubeModel.Listener { m, s, byUser ->
            cube = s
            if (byUser) history.add(m)
            if (scrambled && s.isSolved()) { message = "Tuyệt vời! Khối ${s.n}x${s.n} đã giải xong."; scrambled = false }
            app.playgroundStates[s.n] = s
            if (helpOn) helper.onState(s)
        }
        model.listener = mine
        onDispose { if (model.listener === mine) model.listener = null; helper.close() }
    }
    LaunchedEffect(Unit) {
        if (start == "solvehelp" && model.state.isSolved()) {
            model.applyNow(Scrambler.randomMoves(3)); cube = model.state; scrambled = true; app.playgroundStates[3] = cube
        }
        if (start == "solvehelp") helpOn = true
        if (helpOn) helper.onState(model.state)
    }

    fun switchSize(size: Int) {
        app.playgroundStates[n] = model.state
        app.playgroundTrails[n] = model.trailSnapshot()
        n = size
        val s = app.playgroundStates[size] ?: CubeState.solved(size)
        model.reset(s, app.playgroundTrails[size] ?: if (s.isSolved()) emptyList() else null)
        cube = s; history.clear(); scrambled = !s.isSolved()
        if (helpOn) helper.onState(s)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        ScreenHeader("Khối ảo", "Xoay tự do khối 3x3, 4x4, 5x5.", Modifier.padding(top = 8.dp)) {
            Segmented(listOf(3, 4, 5), n, { "${it}x$it" }) { switchSize(it) }
        }
        StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            BigButton("Xáo trộn", {
                val alg = Scrambler.randomMoves(n)
                model.applyNow(alg); cube = model.state; history.clear(); scrambled = true
                app.playgroundStates[n] = cube
                message = "Đã xáo trộn. Hãy thử giải, hoặc bấm Nhờ giải để được chỉ từng bước."
                if (helpOn) helper.onState(cube)
            }, Modifier.weight(1f), icon = Icons.Rounded.Shuffle)
            BigButton(if (helpOn) "Tắt trợ giúp" else "Nhờ giải", {
                helpOn = !helpOn
                if (helpOn) helper.onState(model.state) else helper.close()
            }, Modifier.weight(1f), icon = Icons.Rounded.Lightbulb, kind = if (helpOn) BtnKind.OUTLINE else BtnKind.TONAL)
        }
        if (helpOn) Box(Modifier.bringIntoViewRequester(bring)) { SolveHelperCard(helper, n, onClose = { helpOn = false; helper.close() }) }
        else InfoBanner(message, if (message.startsWith("Tuyệt")) Tone.SUCCESS else Tone.TIP, Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            BigButton("Đặt lại", {
                model.reset(CubeState.solved(n)); cube = model.state; history.clear(); scrambled = false
                app.playgroundStates[n] = cube
                message = "Khối đã về trạng thái giải xong."
                if (helpOn) helper.onState(cube)
            }, Modifier.weight(1f), kind = BtnKind.OUTLINE)
            BigButton("Hoàn tác", {
                val last = history.removeLastOrNull()
                if (last != null && !model.isBusy) model.enqueue(last.inverse())
            }, Modifier.weight(1f), enabled = history.isNotEmpty(), kind = BtnKind.OUTLINE)
        }
        BigButton("Chơi toàn màn hình", onFullscreen, Modifier.fillMaxWidth().padding(top = 8.dp), icon = Icons.Rounded.Fullscreen, kind = BtnKind.ACCENT)
        MethodCard(Icons.Rounded.AutoStories, "Luyện theo tình huống",
            "${CaseLibrary.sets.sumOf { it.cases.size }} tình huống có hình và công thức: người mới, 4LLL, F2L, OLL, PLL.",
            MaterialTheme.colorScheme.tertiary, badge = "MỚI") { helpOn = false; helper.close(); library = true }
        SectionLabel("Bàn phím nước đi")
        MovePad(n) { t ->
            val m = Notation.move(t, n)
            model.enqueue(m, byUser = true)
        }
        TextButton(onClick = { showNet = !showNet }, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(if (showNet) "Ẩn hình khai triển 2D" else "Xem hình khai triển 2D")
        }
        if (showNet) XCard(Modifier.padding(top = 4.dp), padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
            CubeNet(cube.n, IntArray(cube.stickers.size) { cube[it] })
        }
        Spacer(Modifier.size(20.dp))
    }
}

fun Modifier.aspectRatioSquare(): Modifier = this.aspectRatio(1f)
