package vn.xoaygioi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.solver.cases.AlgCase
import vn.xoaygioi.solver.cases.CaseCheck
import vn.xoaygioi.solver.cases.Diagram
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val BODY = Color(0xFF1B1F2E)

/** Hình minh hoạ tình huống (vẽ từ chính trạng thái nên luôn khớp với công thức). */
@Composable
fun CaseDiagram(case: AlgCase, size: Dp, modifier: Modifier = Modifier) {
    val grey = if (Xg.extra.dark) Color(0xFF3B4258) else Color(0xFFD3D7E2)
    val m = modifier.size(size).semantics { contentDescription = "Hình tình huống ${case.title}" }
    when (case.diagram) {
        Diagram.ISO_PAIR, Diagram.ISO_FULL, Diagram.ISO_WHITE, Diagram.ISO_F2L -> IsoCube(case.setup, case.diagram, grey, m)
        else -> TopView(case.setup, case.diagram, grey, m)
    }
}

/** Vị trí 8 mảnh tầng trên trên lưới 3x3 nhìn từ trên (hàng 0 = phía sau). */
private data class Slot(val row: Int, val col: Int, val stickers: IntArray)

private val G = Geometry.of(3)

private val topSlots: List<Slot> by lazy {
    val out = ArrayList<Slot>()
    for (r in 0..2) for (c in 0..2) {
        if (r == 1 && c == 1) continue
        val u = G.index(Geometry.U, r, c)
        // các sticker còn lại của mảnh: cùng toạ độ mảnh
        val x = G.px[u]; val y = G.py[u]; val z = G.pz[u]
        val others = (0 until 54).filter { it != u && G.px[it] == x && G.py[it] == y && G.pz[it] == z }
        out.add(Slot(r, c, (listOf(u) + others).toIntArray()))
    }
    out
}

/** Mảnh ở ô [from] thuộc về ô nào (so màu mặt bên với tâm). */
private fun homeOf(s: CubeState, slot: Slot): Slot? {
    val cols = slot.stickers.map { s[it] }.toSet()
    return topSlots.firstOrNull { t -> t.stickers.size == slot.stickers.size && t.stickers.map { s.centerColor(G.faceOf(it)) }.toSet() == cols }
}

@Composable
private fun TopView(s: CubeState, mode: Diagram, grey: Color, modifier: Modifier) {
    val arrowColor = if (Xg.extra.dark) Color(0xFFE8EAF2) else Color(0xFF12152A)
    val arrows = remember(s, mode) {
        if (mode != Diagram.TOP_PERM && mode != Diagram.TOP_CORNERS && mode != Diagram.TOP_EDGE_PERM) emptyList()
        else topSlots.mapNotNull { from ->
            val isCorner = from.stickers.size == 3
            if (mode == Diagram.TOP_CORNERS && !isCorner) return@mapNotNull null
            if (mode == Diagram.TOP_EDGE_PERM && isCorner) return@mapNotNull null
            val to = homeOf(s, from) ?: return@mapNotNull null
            if (to == from) null else from to to
        }
    }
    Canvas(modifier) {
        val w = size.minDimension
        val strip = w * 0.075f
        val gap = w * 0.03f
        val face = w - 2 * (strip + gap)
        val cell = face / 3
        val ox = (size.width - w) / 2 + strip + gap
        val oy = (size.height - w) / 2 + strip + gap
        val yellow = s.centerColor(Geometry.U)

        fun colorOf(i: Int, corner: Boolean): Color? {
            val c = s[i]
            return when (mode) {
                Diagram.TOP_ORIENT -> if (c == yellow) stickerColor(c) else null
                Diagram.TOP_EDGES -> if (!corner && c == yellow) stickerColor(c) else null
                Diagram.TOP_CORNERS -> if (corner) stickerColor(c) else null
                Diagram.TOP_EDGE_PERM -> if (!corner) stickerColor(c) else null
                else -> stickerColor(c)
            }
        }

        // mặt trên
        drawRoundRect(BODY, Offset(ox - gap * 0.6f, oy - gap * 0.6f), Size(face + gap * 1.2f, face + gap * 1.2f), CornerRadius(cell * 0.18f))
        val pad = cell * 0.06f
        for (r in 0..2) for (c in 0..2) {
            val i = G.index(Geometry.U, r, c)
            val corner = r != 1 && c != 1
            val col = if (r == 1 && c == 1) stickerColor(s[i]) else colorOf(i, corner) ?: grey
            drawRoundRect(col, Offset(ox + c * cell + pad, oy + r * cell + pad), Size(cell - 2 * pad, cell - 2 * pad), CornerRadius(cell * 0.14f))
        }
        // dải mặt bên: sau, trái, phải, trước (thứ tự giống CaseCheck.topLayout)
        val ids = CaseCheck.topLayout()
        for (k in 0 until 12) {
            val i = ids[9 + k]
            val pos = k % 3
            val corner = pos != 1
            val col = colorOf(i, corner) ?: continue
            val (o, sz) = when (k / 3) {
                0 -> Offset(ox + pos * cell + pad, oy - gap - strip) to Size(cell - 2 * pad, strip)
                1 -> Offset(ox - gap - strip, oy + pos * cell + pad) to Size(strip, cell - 2 * pad)
                2 -> Offset(ox + face + gap, oy + pos * cell + pad) to Size(strip, cell - 2 * pad)
                else -> Offset(ox + pos * cell + pad, oy + face + gap) to Size(cell - 2 * pad, strip)
            }
            drawRoundRect(col, o, sz, CornerRadius(strip * 0.4f))
        }
        // mũi tên: mảnh đi từ ô này tới ô kia (vẽ viền trắng, thân, đầu theo 3 lượt để mũi tên 2 chiều không che nhau)
        val segs = arrows.map { (a, b) ->
            Offset(ox + (a.col + 0.5f) * cell, oy + (a.row + 0.5f) * cell) to Offset(ox + (b.col + 0.5f) * cell, oy + (b.row + 0.5f) * cell)
        }
        for (pass in 0..2) for ((p0, p1) in segs) arrow(p0, p1, cell, arrowColor, pass)
    }
}

private fun DrawScope.arrow(p0: Offset, p1: Offset, cell: Float, color: Color, pass: Int) {
    val ang = atan2(p1.y - p0.y, p1.x - p0.x)
    val len = hypot(p1.x - p0.x, p1.y - p0.y)
    val trim = cell * 0.22f
    if (len <= 2 * trim) return
    val dx = cos(ang); val dy = sin(ang)
    val a = Offset(p0.x + dx * trim, p0.y + dy * trim)
    val b = Offset(p1.x - dx * trim, p1.y - dy * trim)
    val sw = cell * 0.075f
    if (pass == 0) { drawLine(Color.White.copy(alpha = 0.85f), a, b, sw * 2.2f, cap = StrokeCap.Round); return }
    if (pass == 1) { drawLine(color, a, b, sw, cap = StrokeCap.Round); return }
    val head = cell * 0.24f
    val path = Path().apply {
        moveTo(b.x + dx * head * 0.35f, b.y + dy * head * 0.35f)
        lineTo(b.x - dx * head + -dy * head * 0.6f, b.y - dy * head + dx * head * 0.6f)
        lineTo(b.x - dx * head - -dy * head * 0.6f, b.y - dy * head - dx * head * 0.6f)
        close()
    }
    drawPath(path, color, style = Fill)
}

/** Các sticker cùng mảnh với sticker i. */
private val cubieOf: List<List<Int>> by lazy {
    (0 until 54).map { i -> (0 until 54).filter { G.px[it] == G.px[i] && G.py[it] == G.py[i] && G.pz[it] == G.pz[i] } }
}

/** Khối nhìn chéo thấy 3 mặt U, F, R; tuỳ [mode] chỉ tô một số mảnh để dễ nhìn. */
@Composable
private fun IsoCube(s: CubeState, mode: Diagram, grey: Color, modifier: Modifier) {
    val shown: Set<Int>? = remember(s, mode) {
        when (mode) {
            Diagram.ISO_PAIR -> CaseCheck.pairStickers(s)
            Diagram.ISO_WHITE -> (0 until 54).filter { i -> cubieOf[i].any { s[it] == s.centerColor(Geometry.D) } }.toSet()
            Diagram.ISO_F2L -> (0 until 54).filter { i -> cubieOf[i].none { s[it] == s.centerColor(Geometry.U) } }.toSet()
            else -> null
        }
    }
    Canvas(modifier) {
        val unit = size.minDimension / 6.6f
        val c30 = 0.8660254f
        val center = Offset(size.width / 2, size.height / 2)
        fun p(x: Float, y: Float, z: Float) = Offset(
            center.x + ((x - 1.5f) - (z - 1.5f)) * c30 * unit,
            center.y + (((x - 1.5f) + (z - 1.5f)) * 0.5f - (y - 1.5f)) * unit,
        )
        fun quad(a: Offset, b: Offset, c: Offset, d: Offset, color: Color, inset: Float) {
            val cx = (a.x + b.x + c.x + d.x) / 4; val cy = (a.y + b.y + c.y + d.y) / 4
            fun sh(o: Offset) = Offset(cx + (o.x - cx) * (1 - inset), cy + (o.y - cy) * (1 - inset))
            val path = Path().apply { val q = listOf(sh(a), sh(b), sh(c), sh(d)); moveTo(q[0].x, q[0].y); for (k in 1..3) lineTo(q[k].x, q[k].y); close() }
            drawPath(path, color)
        }
        // thân khối
        quad(p(0f, 3f, 0f), p(3f, 3f, 0f), p(3f, 3f, 3f), p(0f, 3f, 3f), BODY, -0.02f)
        quad(p(0f, 3f, 3f), p(3f, 3f, 3f), p(3f, 0f, 3f), p(0f, 0f, 3f), BODY, -0.02f)
        quad(p(3f, 3f, 3f), p(3f, 3f, 0f), p(3f, 0f, 0f), p(3f, 0f, 3f), BODY, -0.02f)
        for (i in 0 until 54) {
            val f = G.faceOf(i)
            if (f != Geometry.U && f != Geometry.F && f != Geometry.R) continue
            val isCenter = G.rowOf(i) == 1 && G.colOf(i) == 1
            val base = if (shown == null || isCenter || i in shown) stickerColor(s[i]) else grey
            val x = G.px[i].toFloat(); val y = G.py[i].toFloat(); val z = G.pz[i].toFloat()
            when (f) {
                Geometry.U -> quad(p(x, 3f, z), p(x + 1, 3f, z), p(x + 1, 3f, z + 1), p(x, 3f, z + 1), base, 0.14f)
                Geometry.F -> quad(p(x, y + 1, 3f), p(x + 1, y + 1, 3f), p(x + 1, y, 3f), p(x, y, 3f), shade(base, 0.9f), 0.14f)
                else -> quad(p(3f, y + 1, z + 1), p(3f, y + 1, z), p(3f, y, z), p(3f, y, z + 1), shade(base, 0.78f), 0.14f)
            }
        }
    }
}

private fun shade(c: Color, k: Float) = Color(c.red * k, c.green * k, c.blue * k, c.alpha)
