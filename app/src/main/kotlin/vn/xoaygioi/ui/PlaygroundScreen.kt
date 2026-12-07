package vn.xoaygioi.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.render.CubeModel

/** Khối ảo tự do 3x3 / 4x4 / 5x5: vuốt hoặc bấm nút để xoay, xáo trộn, hoàn tác. */
@Composable
fun PlaygroundScreen(app: AppState, onFullscreen: () -> Unit = {}) {
    val model = app.playground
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
            if (scrambled && s.isSolved()) { message = "Tuyệt vời! Bạn đã giải xong khối ${s.n}x${s.n}."; scrambled = false }
            app.playgroundStates[s.n] = s
        }
        model.listener = mine
        onDispose { if (model.listener === mine) model.listener = null }
    }

    fun switchSize(size: Int) {
        app.playgroundStates[n] = model.state
        n = size
        val s = app.playgroundStates[size] ?: CubeState.solved(size)
        model.reset(s); cube = s; history.clear(); scrambled = !s.isSolved()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        ScreenHeader("Khối ảo", "Xoay tự do khối 3x3, 4x4, 5x5.", Modifier.padding(top = 8.dp)) {
            Segmented(listOf(3, 4, 5), n, { "${it}x$it" }) { switchSize(it) }
        }
        StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }
        BigButton("Chơi toàn màn hình", onFullscreen, Modifier.fillMaxWidth().padding(top = 12.dp), icon = Icons.Rounded.Fullscreen, kind = BtnKind.ACCENT)
        InfoBanner(message, if (message.startsWith("Tuyệt")) Tone.SUCCESS else Tone.TIP, Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            BigButton("Xáo trộn", {
                val alg = Scrambler.randomMoves(n)
                model.applyNow(alg); cube = model.state; history.clear(); scrambled = true
                app.playgroundStates[n] = cube
                message = "Đã xáo trộn. Hãy thử giải, hoặc mở tab Trợ lý để được chỉ từng bước."
            }, Modifier.weight(1f))
            BigButton("Đặt lại", {
                model.reset(CubeState.solved(n)); cube = model.state; history.clear(); scrambled = false
                app.playgroundStates[n] = cube
                message = "Khối đã về trạng thái giải xong."
            }, Modifier.weight(1f), kind = BtnKind.OUTLINE)
            BigButton("Hoàn tác", {
                val last = history.removeLastOrNull()
                if (last != null && !model.isBusy) model.enqueue(last.inverse())
            }, Modifier.weight(1f), enabled = history.isNotEmpty(), kind = BtnKind.OUTLINE)
        }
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
