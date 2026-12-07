package vn.xoaygioi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import vn.xoaygioi.cube.Penalty
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.cube.Solve
import vn.xoaygioi.cube.TimerStats
import vn.xoaygioi.cube.text
import vn.xoaygioi.solver.QuickSolver

private enum class TState { IDLE, INSPECTING, HOLDING, READY, RUNNING }

@Composable
fun TimerScreen(app: AppState) {
    var n by remember { mutableIntStateOf(3) }
    var solves by remember(n) { mutableStateOf(app.prefs.solves(n)) }
    var scramble by remember { mutableStateOf("") }
    var scrambleSeq by remember { mutableIntStateOf(0) }
    var inspection by remember { mutableStateOf(app.prefs.inspection) }
    var state by remember { mutableStateOf(TState.IDLE) }
    var prevState by remember { mutableStateOf(TState.IDLE) }
    var startMs by remember { mutableLongStateOf(0L) }
    var inspectStart by remember { mutableLongStateOf(0L) }
    var inspectionPenalty by remember { mutableStateOf(Penalty.OK) }
    var now by remember { mutableLongStateOf(0L) }
    var lastTime by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(n, scrambleSeq) {
        scramble = "Đang tạo xáo trộn…"
        scramble = withContext(Dispatchers.Default) {
            if (n == 3) QuickSolver.randomScramble().text() else Scrambler.randomMoves(n).text()
        }
    }
    LaunchedEffect(state) {
        while (state == TState.RUNNING || state == TState.INSPECTING || state == TState.HOLDING) {
            withFrameMillis { }
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(state) {
        if (state == TState.HOLDING) { delay(300); if (state == TState.HOLDING) state = TState.READY }
    }

    fun save(list: List<Solve>) { solves = list; app.prefs.saveSolves(n, list) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Timer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            for (size in 3..5) FilterChip(selected = n == size, enabled = state == TState.IDLE, onClick = { n = size }, label = { Text("${size}x$size") })
        }
        Text(scramble, fontFamily = FontFamily.Monospace, fontSize = if (n == 3) 18.sp else 14.sp, modifier = Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Quan sát 15 giây (luật WCA)", Modifier.weight(1f))
            Switch(checked = inspection, enabled = state == TState.IDLE, onCheckedChange = { inspection = it; app.prefs.inspection = it })
        }
        val display = when (state) {
            TState.RUNNING -> TimerStats.format(now - startMs)
            TState.INSPECTING, TState.HOLDING, TState.READY -> if (prevState == TState.INSPECTING || state == TState.INSPECTING) {
                val left = 15 - ((now - inspectStart) / 1000)
                if (left > 0) "$left" else if (left > -2) "+2" else "DNF"
            } else "0.00"
            TState.IDLE -> TimerStats.format(lastTime ?: 0L)
        }
        val color = when (state) { TState.HOLDING -> Color(0xFFD32F2F); TState.READY -> Color(0xFF2E7D32); else -> MaterialTheme.colorScheme.onSurface }
        Box(
            Modifier.fillMaxWidth().height(220.dp).padding(vertical = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
                .semantics { contentDescription = "Vùng bấm giờ: giữ rồi thả để bắt đầu, chạm để dừng" }
                .pointerInput(inspection, n) {
                    awaitEachGesture {
                        awaitFirstDown()
                        val t = System.currentTimeMillis()
                        when (state) {
                            TState.RUNNING -> {
                                val time = t - startMs
                                lastTime = time
                                val p = if (inspection) inspectionPenalty else Penalty.OK
                                save(solves + Solve(time, p, scramble, t))
                                state = TState.IDLE; scrambleSeq++
                                waitForUpOrCancellation(); return@awaitEachGesture
                            }
                            TState.IDLE -> if (inspection) {
                                waitForUpOrCancellation()
                                inspectStart = System.currentTimeMillis(); now = inspectStart; state = TState.INSPECTING; prevState = TState.INSPECTING
                                return@awaitEachGesture
                            } else { prevState = TState.IDLE; state = TState.HOLDING }
                            TState.INSPECTING -> { prevState = TState.INSPECTING; state = TState.HOLDING }
                            else -> {}
                        }
                        waitForUpOrCancellation()
                        val up = System.currentTimeMillis()
                        if (state == TState.READY) {
                            inspectionPenalty = if (prevState == TState.INSPECTING) TimerStats.inspectionPenalty(up - inspectStart) else Penalty.OK
                            startMs = up; now = up; state = TState.RUNNING
                        } else state = prevState
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(display, fontSize = 64.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = color)
                Text(when (state) {
                    TState.IDLE -> if (inspection) "Chạm để bắt đầu quan sát" else "Giữ ngón tay, chờ chữ xanh rồi thả để bắt đầu"
                    TState.INSPECTING -> "Đang quan sát. Giữ ngón tay rồi thả để bắt đầu giải"
                    TState.HOLDING -> "Giữ tiếp…"
                    TState.READY -> "Thả ra để bắt đầu!"
                    TState.RUNNING -> "Chạm bất kỳ đâu để dừng"
                }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            Stat("Tốt nhất", if (solves.isEmpty()) "–" else TimerStats.format(TimerStats.best(solves)))
            Stat("ao5", TimerStats.format(TimerStats.average(solves, 5)))
            Stat("ao12", TimerStats.format(TimerStats.average(solves, 12)))
            Stat("Số lượt", solves.size.toString())
        }
        SectionTitle("Các lượt gần đây")
        if (solves.isEmpty()) Text("Chưa có lượt nào.", style = MaterialTheme.typography.bodySmall)
        for ((idx, s) in solves.withIndex().reversed().take(30)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${idx + 1}.", Modifier.padding(end = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(TimerStats.format(s.effective) + if (s.penalty == Penalty.PLUS2) "+" else "", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                for (p in listOf(Penalty.OK, Penalty.PLUS2, Penalty.DNF)) {
                    AssistChip(onClick = { save(solves.toMutableList().also { it[idx] = s.copy(penalty = p) }) },
                        label = { Text(when (p) { Penalty.OK -> "OK"; Penalty.PLUS2 -> "+2"; Penalty.DNF -> "DNF" }, fontSize = 12.sp,
                            fontWeight = if (s.penalty == p) FontWeight.Black else FontWeight.Normal) },
                        modifier = Modifier.padding(horizontal = 2.dp))
                }
                TextButton(onClick = { save(solves.toMutableList().also { it.removeAt(idx) }) }) { Text("Xoá") }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}
