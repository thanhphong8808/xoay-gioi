package vn.xoaygioi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Khối ảo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            for (size in 3..5) FilterChip(selected = n == size, onClick = { switchSize(size) }, label = { Text("${size}x$size") })
        }
        CubeSurface(model, Modifier.fillMaxWidth().aspectRatioSquare())
        Button(onClick = onFullscreen, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Chơi toàn màn hình", fontWeight = FontWeight.Bold)
        }
        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = {
                val alg = Scrambler.randomMoves(n)
                model.applyNow(alg); cube = model.state; history.clear(); scrambled = true
                app.playgroundStates[n] = cube
                message = "Đã xáo trộn. Hãy thử giải, hoặc mở tab Trợ lý để được chỉ từng bước."
            }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Xáo trộn") }
            OutlinedButton(onClick = {
                model.reset(CubeState.solved(n)); cube = model.state; history.clear(); scrambled = false
                app.playgroundStates[n] = cube
                message = "Khối đã về trạng thái giải xong."
            }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Đặt lại") }
            OutlinedButton(onClick = {
                val last = history.removeLastOrNull()
                if (last != null && !model.isBusy) model.enqueue(last.inverse())
            }, enabled = history.isNotEmpty(), modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Hoàn tác") }
        }
        MovePad(n) { t ->
            val m = Notation.move(t, n)
            model.enqueue(m, byUser = true)
        }
        OutlinedButton(onClick = { showNet = !showNet }, modifier = Modifier.padding(top = 8.dp)) {
            Text(if (showNet) "Ẩn hình khai triển 2D" else "Xem hình khai triển 2D")
        }
        if (showNet) CubeNet(cube.n, IntArray(cube.stickers.size) { cube[it] }, Modifier.padding(top = 8.dp))
    }
}

fun Modifier.aspectRatioSquare(): Modifier = this.aspectRatio(1f)
