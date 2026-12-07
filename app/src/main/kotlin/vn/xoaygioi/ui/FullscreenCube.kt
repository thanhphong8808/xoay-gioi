package vn.xoaygioi.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Move
import vn.xoaygioi.cube.Scrambler
import vn.xoaygioi.cube.TimerStats
import vn.xoaygioi.render.CubeModel

private val FullscreenColors = darkColorScheme(
    primary = Color(0xFF8AB4FF), onPrimary = Color(0xFF0B1E44),
    secondary = Color(0xFFFFB15C), secondaryContainer = Color(0xFF5A3200), onSecondaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF17191E), surface = Color(0xFF22252C), surfaceVariant = Color(0xFF2D313A),
    onSurface = Color(0xFFECEEF3), onSurfaceVariant = Color(0xFFB8BEC9),
)

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * Khối ảo toàn màn hình: ẩn thanh hệ thống, nền tối, xoay lớp nhanh như khối thật, tiếng lách cách + rung nhẹ mỗi nước,
 * tự bấm giờ từ nước đầu tiên sau khi xáo đến lúc giải xong, đếm số nước, lưu kỷ lục riêng.
 */
@Composable
fun FullscreenCube(app: AppState, autoScramble: Boolean, onExit: () -> Unit) {
    val model = app.playground
    val view = LocalView.current
    val context = LocalContext.current
    var n by remember { mutableIntStateOf(model.state.n) }
    var moves by remember { mutableIntStateOf(0) }
    var armed by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var startMs by remember { mutableLongStateOf(0L) }
    var lastTurnMs by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    var result by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var newRecord by remember { mutableStateOf(false) }
    var sound by remember { mutableStateOf(app.prefs.turnSound) }
    var haptic by remember { mutableStateOf(app.prefs.turnHaptic) }
    var showHelp by remember { mutableStateOf(true) }
    var solved by remember { mutableStateOf(model.state.isSolved()) }
    val history = remember { mutableStateListOf<Move>() }

    fun feedback() {
        if (sound) TurnSound.play()
        if (haptic) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun scramble() {
        val alg = Scrambler.randomMoves(n)
        model.applyNow(alg)
        app.playgroundStates[n] = model.state
        moves = 0; history.clear(); result = null; running = false; armed = true; solved = false
    }

    fun resetCube() {
        model.reset(CubeState.solved(n)); app.playgroundStates[n] = model.state
        moves = 0; history.clear(); result = null; running = false; armed = false; solved = true
    }

    fun switchSize(size: Int) {
        app.playgroundStates[n] = model.state
        n = size
        val s = app.playgroundStates[size] ?: CubeState.solved(size)
        model.reset(s); moves = 0; history.clear(); result = null; running = false; armed = false; solved = s.isSolved()
    }

    // Toàn màn hình thật: ẩn thanh trạng thái và thanh điều hướng, giữ màn hình sáng
    DisposableEffect(Unit) {
        val win = context.findActivity()?.window
        val ctrl = win?.let { WindowCompat.getInsetsController(it, view) }
        ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl?.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        val oldBg = model.background
        val oldSpeed = model.speed
        model.background = floatArrayOf(0.09f, 0.10f, 0.12f)
        model.speed = 1.8f
        model.interactive = true
        model.focus = emptySet(); model.hint = null
        TurnSound.init(context.applicationContext)
        model.requestRender()
        onDispose {
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
            model.background = oldBg; model.speed = oldSpeed; model.zoom = 1f
            model.requestRender()
        }
    }

    DisposableEffect(model) {
        val l = CubeModel.Listener { _, s, _ ->
            app.playgroundStates[s.n] = s
            solved = s.isSolved()
            if (running && solved) {
                running = false
                val time = lastTurnMs - startMs
                val best = app.prefs.virtualBest(s.n)
                newRecord = best < 0 || time < best
                if (newRecord) app.prefs.setVirtualBest(s.n, time)
                result = time to moves
            }
        }
        model.listener = l
        model.onUserTurn = { m ->
            feedback()
            moves++; history.add(m); showHelp = false
            lastTurnMs = SystemClock.elapsedRealtime()
            if (armed) { armed = false; running = true; startMs = lastTurnMs; now = startMs }
        }
        onDispose {
            if (model.listener === l) model.listener = null
            model.onUserTurn = null
        }
    }

    LaunchedEffect(Unit) { if (autoScramble) scramble() }
    LaunchedEffect(running) { while (running) { withFrameMillis { }; now = SystemClock.elapsedRealtime() } }
    BackHandler(onBack = onExit)

    MaterialTheme(colorScheme = FullscreenColors) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val landscape = maxWidth > maxHeight
            CubeSurface(model, Modifier.fillMaxSize(), description = "Khối Rubik 3D toàn màn hình", controls = false)

            // Thanh trên
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIcon(Icons.Filled.Close, "Thoát toàn màn hình", onClick = onExit)
                Spacer(Modifier.size(4.dp))
                FilterChip(selected = true, enabled = !running, onClick = { switchSize(if (n >= 5) 3 else n + 1) },
                    label = { Text("Khối ${n}x$n", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.semantics { contentDescription = "Đổi kích thước khối, đang là ${n}x$n" })
                Spacer(Modifier.weight(1f))
                RoundIcon(if (sound) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, if (sound) "Tắt tiếng xoay" else "Bật tiếng xoay") {
                    sound = !sound; app.prefs.turnSound = sound
                }
                RoundIcon(Icons.Filled.Vibration, if (haptic) "Tắt rung" else "Bật rung", dim = !haptic) {
                    haptic = !haptic; app.prefs.turnHaptic = haptic
                    if (haptic) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                RoundIcon(Icons.Filled.CenterFocusStrong, "Về góc nhìn chuẩn") { model.resetView() }
            }

            // Đồng hồ và số nước
            Column(
                if (landscape) Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 60.dp).widthIn(max = 200.dp)
                else Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
                horizontalAlignment = if (landscape) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                val elapsed = when {
                    running -> now - startMs
                    result != null -> result!!.first
                    else -> 0L
                }
                Text(TimerStats.format(elapsed), fontSize = if (landscape) 32.sp else 40.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace,
                    color = if (running) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$moves nước", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val status = when {
                    armed -> "Đã xáo. Đồng hồ chạy khi bạn xoay nước đầu tiên."
                    running -> ""
                    solved && result == null -> "Bấm Xáo trộn để bắt đầu một lượt giải."
                    !solved && result == null -> "Đang xoay tự do (bấm Xáo trộn để tính giờ)."
                    else -> ""
                }
                if (status.isNotEmpty()) Text(status, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = if (landscape) TextAlign.Start else TextAlign.Center,
                    modifier = Modifier.padding(horizontal = if (landscape) 0.dp else 24.dp))
            }

            // Hướng dẫn cử chỉ (ẩn sau nước đầu tiên)
            if (showHelp && result == null) Text(
                "Vuốt trên khối để xoay một lớp\nKéo 2 ngón để xoay góc nhìn · chụm/mở để phóng to\nChạm đúp để về góc nhìn chuẩn",
                (if (landscape) Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 76.dp).widthIn(max = 210.dp)
                else Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp, start = 24.dp, end = 24.dp))
                    .background(Color(0xAA000000), RoundedCornerShape(12.dp)).padding(10.dp),
                color = Color.White, fontSize = if (landscape) 12.sp else 13.sp, textAlign = if (landscape) TextAlign.Start else TextAlign.Center,
            )

            // Thanh dưới
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                RoundIcon(Icons.Filled.RotateLeft, "Xoay góc nhìn sang trái") { model.rotateView(-90f) }
                Button(onClick = { scramble() }, contentPadding = TightPadding) { Text("Xáo trộn", fontWeight = FontWeight.Bold) }
                RoundIcon(Icons.Filled.Undo, "Hoàn tác", enabled = history.isNotEmpty() && result == null) {
                    val last = history.removeLastOrNull()
                    if (last != null) { model.enqueue(last.inverse()); moves++; lastTurnMs = SystemClock.elapsedRealtime(); feedback() }
                }
                RoundIcon(Icons.Filled.RestartAlt, "Đặt lại khối") { resetCube() }
                RoundIcon(Icons.Filled.RotateRight, "Xoay góc nhìn sang phải") { model.rotateView(90f) }
            }

            // Kết quả lượt giải
            result?.let { (time, mv) ->
                ElevatedCard(Modifier.align(Alignment.Center).widthIn(max = 340.dp).padding(24.dp)) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Giải xong!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(TimerStats.format(time), fontSize = 44.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.secondary)
                        val tps = if (time > 0) mv * 1000.0 / time else 0.0
                        Text("$mv nước · ${"%.1f".format(tps)} nước/giây")
                        val best = app.prefs.virtualBest(n)
                        Text(if (newRecord) "Kỷ lục mới cho khối ${n}x$n!" else "Kỷ lục ${n}x$n: ${TimerStats.format(best)}",
                            fontWeight = if (newRecord) FontWeight.Bold else FontWeight.Normal,
                            color = if (newRecord) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp)) {
                            Button(onClick = { scramble() }, contentPadding = TightPadding) { Text("Xáo tiếp") }
                            OutlinedButton(onClick = { result = null }, contentPadding = TightPadding) { Text("Đóng") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, enabled: Boolean = true, dim: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.size(44.dp).background(Color(0x66000000), RoundedCornerShape(22.dp)),
    ) {
        Icon(icon, contentDescription = label, tint = when {
            !enabled -> Color(0x55FFFFFF)
            dim -> Color(0x88FFFFFF)
            else -> Color.White
        })
    }
}
