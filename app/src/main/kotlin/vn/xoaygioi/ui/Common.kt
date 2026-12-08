package vn.xoaygioi.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded._3dRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.data.Prefs
import vn.xoaygioi.render.CubeGLView
import vn.xoaygioi.render.CubeModel

/** Toàn bộ trạng thái dùng chung giữa các tab (giữ khi chuyển tab). */
class AppState(context: Context) {
    val prefs = Prefs(context)
    val playground = CubeModel(CubeState.solved(3))
    val assistant = CubeModel(CubeState.solved(3))
    val lesson = CubeModel(CubeState.solved(3))
    /** Hình 3D nhỏ chỉ mặt cần quét bằng camera. */
    val scanGuide = CubeModel(CubeState.solved(3)).also { it.interactive = false }
    /** Trạng thái khối ảo theo kích thước, để đổi qua lại không mất. */
    val playgroundStates = HashMap<Int, CubeState>()
    /** Các nước đã làm trên khối ảo theo kích thước (để trợ giúp đi ngược với 4x4, 5x5). */
    val playgroundTrails = HashMap<Int, List<vn.xoaygioi.cube.Move>?>()
    /** Khối dùng để luyện tình huống trong thư viện công thức. */
    val trainer = CubeModel(CubeState.solved(3))
    /** Yêu cầu mở thư viện tình huống (từ tab Học). */
    var openLibrary by androidx.compose.runtime.mutableStateOf(false)
}

/**
 * Khối 3D trong Compose, kèm hàng nút xoay góc nhìn để xem đủ 4 mặt bên, mặt trên và mặt dưới.
 * Xoay góc nhìn không làm thay đổi khối, chỉ đổi chỗ đứng nhìn.
 */
@Composable
fun CubeSurface(model: CubeModel, modifier: Modifier = Modifier, description: String = "Khối Rubik 3D", controls: Boolean = true) {
    val lifecycle = LocalLifecycleOwner.current
    val holder = remember { arrayOfNulls<CubeGLView>(1) }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> holder[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> holder[0]?.onPause()
                else -> {}
            }
        }
        lifecycle.lifecycle.addObserver(obs)
        onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }
    Box(modifier) {
        AndroidView(
            factory = { ctx -> CubeGLView(ctx, model).also { holder[0] = it } },
            // chừa chỗ cho thanh nút bên dưới để khối không bị che
            modifier = Modifier.fillMaxSize().padding(bottom = if (controls) 54.dp else 0.dp).semantics { contentDescription = description },
            onRelease = { it.onPause() },
        )
        if (controls) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                    .clip(CircleShape).background(glassColor()).padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ViewButton(Icons.Rounded.RotateLeft, "Xoay khối sang trái") { model.rotateView(-90f) }
                ViewButton(Icons.Rounded.KeyboardArrowUp, "Nghiêng để xem mặt trên") { model.rotateView(0f, 35f) }
                ViewButton(Icons.Rounded._3dRotation, "Xoay một vòng để xem 4 mặt bên") { model.rotateView(360f, 0f, 3600) }
                ViewButton(Icons.Rounded.KeyboardArrowDown, "Nghiêng để xem mặt dưới") { model.rotateView(0f, -35f) }
                ViewButton(Icons.Rounded.RotateRight, "Xoay khối sang phải") { model.rotateView(90f) }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(glassColor())) {
                ViewButton(Icons.Rounded.CenterFocusStrong, "Về góc nhìn chuẩn") { model.resetView() }
            }
        }
    }
}

@Composable
private fun glassColor() = if (Xg.extra.dark) Color(0xCC1A1F2B) else Color(0xD9FFFFFF)

@Composable
private fun ViewButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}

/** Mô tả tiếng Việt cho một nước đi. */
object MoveText {
    fun describe(label: String): String {
        var core = label
        val two = core.endsWith("2") || core.endsWith("2'")
        val prime = !two && core.endsWith("'")
        core = core.trimEnd('\'').trimEnd('2')
        val letter = core.lastOrNull { it.isLetter() && it != 'w' } ?: return label
        val wide = core.contains('w')
        val depth = core.takeWhile { it.isDigit() }.toIntOrNull()
        val (name, cw, ccw) = when (letter) {
            'R' -> Triple("Mặt phải", "đẩy lên trên", "kéo xuống dưới")
            'L' -> Triple("Mặt trái", "kéo xuống dưới", "đẩy lên trên")
            'U' -> Triple("Mặt trên", "gạt sang trái", "gạt sang phải")
            'D' -> Triple("Mặt dưới", "gạt sang phải", "gạt sang trái")
            'F' -> Triple("Mặt trước", "xoay theo chiều kim đồng hồ", "xoay ngược chiều kim đồng hồ")
            'B' -> Triple("Mặt sau", "xoay theo chiều kim đồng hồ (nhìn từ phía sau)", "xoay ngược chiều kim đồng hồ (nhìn từ phía sau)")
            'M' -> Triple("Lớp giữa dọc", "kéo xuống (như L)", "đẩy lên (như L')")
            'E' -> Triple("Lớp giữa ngang", "gạt sang phải (như D)", "gạt sang trái (như D')")
            'S' -> Triple("Lớp giữa song song mặt trước", "xoay như F", "xoay như F'")
            'x' -> Triple("Lật cả khối", "mặt trước lên trên", "mặt trên ra trước")
            'y' -> Triple("Xoay cả khối", "mặt phải ra trước", "mặt trái ra trước")
            'z' -> Triple("Nghiêng cả khối", "sang phải (như F)", "sang trái (như F')")
            else -> return label
        }
        val prefix = when {
            wide -> "${depth ?: 2} lớp ngoài – "
            depth != null -> "Lớp thứ $depth tính từ "
            else -> ""
        }
        val subject = if (depth != null && !wide) prefix + name.lowercase() else prefix + name
        val action = when { two -> "xoay nửa vòng (2 lần)"; prime -> ccw; else -> cw }
        return "$subject: $action"
    }
}

/** Bàn phím nước đi (dùng khi vuốt khó chính xác), kiểu phím bấm. */
@Composable
fun MovePad(n: Int, enabled: Boolean = true, onMove: (String) -> Unit) {
    val faces = listOf("R", "L", "U", "D", "F", "B")
    val rows = buildList {
        add(faces.take(3).flatMap { listOf(it, "$it'") })
        add(faces.drop(3).flatMap { listOf(it, "$it'") })
        if (n > 3) add(listOf("Rw", "Rw'", "Uw", "Uw'", "Fw", "Fw'"))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            for (t in row) KeyCap(t, Modifier.weight(1f), fontSize = if (t.length > 2) 14.sp else 16.sp, enabled = enabled, minWidth = 0.dp, height = 46.dp) { onMove(t) }
        }
    }
}

fun stickerColor(c: Int): Color = if (c < 0) Color(0xFFC9CED8) else Color(CubeColors.ARGB[c])

/**
 * Hình khai triển 2D (chữ thập): U ở trên, L F R B ở giữa, D ở dưới.
 * [colors]: màu từng sticker (-1 = chưa tô). [onTap] null = chỉ xem.
 */
@Composable
fun CubeNet(n: Int, colors: IntArray, modifier: Modifier = Modifier, errors: Set<Int> = emptySet(), onTap: ((Int) -> Unit)? = null) {
    val geo = Geometry.of(n)
    val layout = mapOf(Geometry.U to (1 to 0), Geometry.L to (0 to 1), Geometry.F to (1 to 1), Geometry.R to (2 to 1), Geometry.B to (3 to 1), Geometry.D to (1 to 2))
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cell = (maxWidth - 12.dp) / (4 * n)
        Box(Modifier.size(width = cell * (4 * n) + 12.dp, height = cell * (3 * n) + 8.dp)) {
            // nền mờ cho từng mặt
            val faceBg = MaterialTheme.colorScheme.surfaceContainerHigh
            for ((_, pos) in layout) Box(Modifier.offset(x = cell * (pos.first * n) + 4.dp * pos.first, y = cell * (pos.second * n) + 4.dp * pos.second)
                .size(cell * n).background(faceBg, RoundedCornerShape(6.dp)))
            for ((face, pos) in layout) {
                val (gx, gy) = pos
                for (r in 0 until n) for (c in 0 until n) {
                    val i = geo.index(face, r, c)
                    val x = cell * (gx * n + c) + 4.dp * gx
                    val y = cell * (gy * n + r) + 4.dp * gy
                    val base = Modifier.padding(start = x, top = y).size(cell).padding(1.5.dp)
                        .background(stickerColor(colors[i]), RoundedCornerShape(4.dp))
                        .border(if (i in errors) 3.dp else 0.6.dp, if (i in errors) Color(0xFFE5484D) else Color(0x33000000), RoundedCornerShape(4.dp))
                    Box(if (onTap != null) base.clickable { onTap(i) } else base, contentAlignment = Alignment.Center) {
                        if (colors[i] < 0) Text("?", fontSize = 10.sp, color = Color(0xFF5A6070))
                    }
                }
            }
        }
    }
}

/** Lề trong gọn cho nút đặt cạnh nhau, tránh chữ bị xuống dòng trên máy màn hình hẹp. */
val TightPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp)

fun parseOrNull(text: String, n: Int) = try { Notation.parse(text, n) } catch (e: Exception) { null }

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
}
