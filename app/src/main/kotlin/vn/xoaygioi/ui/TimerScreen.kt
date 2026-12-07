package vn.xoaygioi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        ScreenHeader("Timer", "Bấm giờ luyện tốc độ, lưu thành tích theo từng khối.", Modifier.padding(top = 8.dp)) {
            Segmented(listOf(3, 4, 5), n, { "${it}x$it" }, enabled = state == TState.IDLE) { n = it }
        }
        XCard(padding = PaddingValues(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CÔNG THỨC XÁO ${n}x$n", style = MaterialTheme.typography.labelMedium, color = cs.primary, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { scrambleSeq++ }, enabled = state == TState.IDLE) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Đổi công thức xáo khác")
                }
            }
            Text(scramble, style = MaterialTheme.typography.titleMedium, fontSize = if (n == 3) 18.sp else 15.sp, lineHeight = if (n == 3) 27.sp else 23.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, modifier = Modifier.padding(end = 10.dp))
        }
        XCard(Modifier.padding(top = 10.dp), padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.Visibility, cs.primary, 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Quan sát 15 giây (luật WCA)", style = MaterialTheme.typography.titleSmall)
                    Text("Xem khối trước khi giải; quá giờ bị +2 hoặc DNF", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Switch(checked = inspection, enabled = state == TState.IDLE, onCheckedChange = { inspection = it; app.prefs.inspection = it })
            }
        }
        val display = when (state) {
            TState.RUNNING -> TimerStats.format(now - startMs)
            TState.INSPECTING, TState.HOLDING, TState.READY -> if (prevState == TState.INSPECTING || state == TState.INSPECTING) {
                val left = 15 - ((now - inspectStart) / 1000)
                if (left > 0) "$left" else if (left > -2) "+2" else "DNF"
            } else "0.00"
            TState.IDLE -> TimerStats.format(lastTime ?: 0L)
        }
        val color = when (state) {
            TState.HOLDING -> Color(0xFFFF8A8A)
            TState.READY -> Color(0xFF6CF0B0)
            TState.INSPECTING -> Palette.Yellow
            else -> Color.White
        }
        Box(
            Modifier.fillMaxWidth().padding(vertical = 12.dp).height(236.dp)
                .clip(RoundedCornerShape(32.dp)).background(Xg.extra.hero)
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
            // vòng trang trí mờ
            Box(Modifier.matchParentSize().drawBehind {
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.95f, center = Offset(size.width * 0.92f, size.height * 0.05f))
                drawCircle(Color.White.copy(alpha = 0.05f), radius = size.height * 0.5f, center = Offset(size.width * 0.05f, size.height))
            })
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimerDigits(display, 68.sp, color)
                Text(when (state) {
                    TState.IDLE -> if (inspection) "Chạm để bắt đầu quan sát" else "Giữ ngón tay, chờ chữ xanh rồi thả để bắt đầu"
                    TState.INSPECTING -> "Đang quan sát. Giữ ngón tay rồi thả để bắt đầu giải"
                    TState.HOLDING -> "Giữ tiếp…"
                    TState.READY -> "Thả ra để bắt đầu!"
                    TState.RUNNING -> "Chạm bất kỳ đâu để dừng"
                }, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Tốt nhất", if (solves.isEmpty()) "–" else TimerStats.format(TimerStats.best(solves)), Modifier.weight(1f), accent = Xg.extra.success)
            StatTile("ao5", TimerStats.format(TimerStats.average(solves, 5)), Modifier.weight(1f))
            StatTile("ao12", TimerStats.format(TimerStats.average(solves, 12)), Modifier.weight(1f))
            StatTile("Số lượt", solves.size.toString(), Modifier.weight(1f))
        }
        SectionLabel("Các lượt gần đây")
        XCard(padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), modifier = Modifier.padding(bottom = 20.dp)) {
            if (solves.isEmpty()) Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = cs.outline)
                Spacer(Modifier.width(10.dp))
                Text("Chưa có lượt nào.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            val shown = solves.withIndex().reversed().take(30)
            for ((k, iv) in shown.withIndex()) {
                val (idx, s) = iv
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text("${idx + 1}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.width(28.dp))
                    Text(TimerStats.format(s.effective) + if (s.penalty == Penalty.PLUS2) "+" else "", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold, color = if (s.penalty == Penalty.DNF) cs.error else cs.onSurface, modifier = Modifier.weight(1f))
                    Segmented(listOf(Penalty.OK, Penalty.PLUS2, Penalty.DNF), s.penalty,
                        { when (it) { Penalty.OK -> "OK"; Penalty.PLUS2 -> "+2"; Penalty.DNF -> "DNF" } }, compact = true) { p ->
                        save(solves.toMutableList().also { it[idx] = s.copy(penalty = p) })
                    }
                    IconButton(onClick = { save(solves.toMutableList().also { it.removeAt(idx) }) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xoá lượt ${idx + 1}", tint = cs.onSurfaceVariant)
                    }
                }
                if (k < shown.size - 1) HorizontalDivider(color = Xg.extra.cardBorder)
            }
        }
    }
}
