package vn.xoaygioi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.xoaygioi.R

/** Khoảng lề ngang chuẩn của mọi màn. */
val ScreenPadding = 18.dp

/** Logo + tên app. */
@Composable
fun BrandBar(modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Xg.extra.hero),
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.width(10.dp))
        Text("Xoay Giỏi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Tiêu đề màn: chữ lớn đậm + dòng mô tả. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            trailing()
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp))
    }
}

/** Thẻ nền trắng, viền mảnh, bo 24dp. */
@Composable
fun XCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: Boolean = true,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val stroke = if (border) BorderStroke(1.dp, Xg.extra.cardBorder) else null
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = stroke) {
        Column(Modifier.padding(padding), content = content)
    } else Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = stroke) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Nền "sân khấu" bo tròn phía sau khối 3D (khối vẽ trong suốt nằm trên nền này). */
@Composable
fun StageBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glow = if (Xg.extra.dark) Color(0xFF5266FF).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.7f)
    Box(modifier.clip(RoundedCornerShape(28.dp)).background(Xg.extra.stage)) {
        // vầng sáng mềm phía sau khối
        Box(Modifier.matchParentSize().drawBehind {
            val c = Offset(size.width / 2, size.height * 0.46f)
            val r = size.minDimension * 0.5f
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = c, radius = r), radius = r, center = c)
        })
        content()
    }
}

/** Ô vuông bo góc chứa icon, màu nhấn nhạt. */
@Composable
fun IconTile(icon: ImageVector, accent: Color, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.52f)) }
}

/** Nhãn nhỏ dạng viên thuốc. */
@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text, modifier.clip(CircleShape).background(container).padding(horizontal = 9.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1,
    )
}

/** Thẻ lựa chọn: icon + tiêu đề + mô tả + mũi tên, có thể kèm nhãn "Khuyên dùng". */
@Composable
fun MethodCard(icon: ImageVector, title: String, subtitle: String, accent: Color, badge: String? = null, onClick: () -> Unit) {
    XCard(Modifier.padding(vertical = 5.dp), onClick = onClick, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, accent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (badge != null) Pill(badge, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer,
                    Modifier.padding(top = 3.dp, bottom = 2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

enum class Tone { INFO, TIP, SUCCESS, WARN, ERROR }

/** Băng thông báo có icon, màu theo ý nghĩa. */
@Composable
fun InfoBanner(text: String, tone: Tone = Tone.INFO, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (tone) {
        Tone.INFO -> Triple(cs.primaryContainer, cs.onPrimaryContainer, Icons.Outlined.Info)
        Tone.TIP -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.Lightbulb)
        Tone.SUCCESS -> Triple(cs.tertiaryContainer, cs.onTertiaryContainer, Icons.Outlined.CheckCircle)
        Tone.WARN -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, Icons.Outlined.ErrorOutline)
        Tone.ERROR -> Triple(cs.errorContainer, cs.onErrorContainer, Icons.Outlined.ErrorOutline)
    }
    Row(
        modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp).padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg, fontWeight = FontWeight.Medium)
    }
}

/** Phím nước đi kiểu phím bàn phím: mặt phím + gờ dưới tạo khối. */
@Composable
fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 17.sp,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    minWidth: Dp = 44.dp,
    height: Dp = 44.dp,
    dim: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val face = when { highlighted -> cs.primary; Xg.extra.dark -> cs.surfaceContainerHighest; else -> Color.White }
    val lip = when { highlighted -> Palette.IndigoDeep; Xg.extra.dark -> Color(0xFF12151F); else -> Color(0xFFD5D9E8) }
    val text = when { !enabled -> cs.outline; highlighted -> Color.White; else -> cs.onSurface }
    val shape = RoundedCornerShape(12.dp)
    val body = modifier.widthIn(min = minWidth).height(height).alpha(if (dim) 0.38f else 1f)
        .drawBehind {
            drawRoundRect(lip, topLeft = Offset(0f, 3.dp.toPx()), size = Size(size.width, size.height - 3.dp.toPx()), cornerRadius = CornerRadius(12.dp.toPx()))
        }
        .padding(bottom = 3.dp)
        .clip(shape)
        .background(face)
        .border(1.dp, if (highlighted) Color.Transparent else Xg.extra.cardBorder, shape)
    val content: @Composable () -> Unit = {
        Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = fontSize, fontWeight = FontWeight.ExtraBold, color = text, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
    if (onClick != null) Surface(onClick = onClick, enabled = enabled, modifier = body, color = Color.Transparent, shape = shape) {
        Box(contentAlignment = Alignment.Center) { content() }
    } else Box(body, contentAlignment = Alignment.Center) { content() }
}

/**
 * Một chuỗi nước đi hiển thị thành hàng phím. Ngoặc trong chuỗi (nhóm động tác) được giữ lại dạng mờ.
 * [highlightIndex]: nước đang cần làm (đếm theo nước, không tính ngoặc); [done]: số nước đầu đã làm (hiện mờ).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlgKeys(alg: String, modifier: Modifier = Modifier, small: Boolean = false, highlightIndex: Int = -1, done: Int = 0) {
    // Tách thành dấu ngoặc và nước đi
    val items = remember(alg) {
        val out = ArrayList<String>()
        val buf = StringBuilder()
        fun flush() { if (buf.isNotEmpty()) { out.add(buf.toString()); buf.clear() } }
        for (ch in alg) when {
            ch == '(' || ch == ')' -> { flush(); out.add(ch.toString()) }
            ch.isWhitespace() -> flush()
            else -> buf.append(ch)
        }
        flush()
        out
    }
    val muted = MaterialTheme.colorScheme.outline
    FlowRow(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = alg.replace("(", "").replace(")", "") },
        horizontalArrangement = Arrangement.spacedBy(if (small) 5.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        var idx = 0
        for (p in items) {
            if (p == "(" || p == ")") {
                Text(p, fontSize = if (small) 22.sp else 26.sp, fontWeight = FontWeight.Light, color = muted,
                    modifier = Modifier.height(if (small) 36.dp else 42.dp).padding(horizontal = 0.dp))
            } else {
                val i = idx++
                KeyCap(p, fontSize = if (small) 14.sp else 16.sp, highlighted = i == highlightIndex, dim = i < done && i != highlightIndex,
                    minWidth = if (small) 36.dp else 42.dp, height = if (small) 36.dp else 42.dp)
            }
        }
    }
}

/** Ô thống kê: số lớn + nhãn nhỏ. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, Xg.extra.cardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Bộ chọn dạng viên thuốc nhiều phần (3x3 / 4x4 / 5x5). */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, enabled: Boolean = true, modifier: Modifier = Modifier, compact: Boolean = false, onSelect: (T) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.clip(CircleShape).background(cs.surfaceContainerHigh).padding(3.dp)) {
        for (o in options) {
            val sel = o == selected
            Surface(
                onClick = { onSelect(o) }, enabled = enabled, shape = CircleShape,
                color = if (sel) cs.surfaceContainerLowest else Color.Transparent,
                shadowElevation = if (sel) 1.dp else 0.dp,
            ) {
                Text(label(o), Modifier.padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = when { !enabled -> cs.outline; sel -> cs.primary; else -> cs.onSurfaceVariant })
            }
        }
    }
}

/** Nút chính cao 52dp, có icon tuỳ chọn. */
@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, kind: BtnKind = BtnKind.PRIMARY) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis)
    }
    val m = modifier.heightIn(min = 50.dp)
    val pad = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    when (kind) {
        BtnKind.PRIMARY -> Button(onClick, m, enabled, shape = CircleShape, contentPadding = pad, content = content)
        BtnKind.ACCENT -> Button(onClick, m, enabled, shape = CircleShape, contentPadding = pad,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.OrangeDeep, contentColor = Color.White), content = content)
        BtnKind.TONAL -> FilledTonalButton(onClick, m, enabled, shape = CircleShape, contentPadding = pad,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
            content = content)
        BtnKind.OUTLINE -> OutlinedButton(onClick, m, enabled, shape = CircleShape, contentPadding = pad,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), content = content)
    }
}

enum class BtnKind { PRIMARY, ACCENT, TONAL, OUTLINE }

/**
 * Chữ số đồng hồ có độ rộng cố định từng chữ số (phông Be Vietnam Pro không có số đều nhau),
 * để đồng hồ không "nhảy" khi chạy.
 */
@Composable
fun TimerDigits(text: String, fontSize: TextUnit, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.ExtraBold) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = fontSize, fontWeight = weight, color = color, letterSpacing = 0.sp,
        lineHeight = fontSize * 1.15f)
    val digitW = remember(fontSize, weight, density) {
        with(density) { "0123456789".maxOf { measurer.measure(it.toString(), style).size.width }.toDp() }
    }
    Row(modifier.clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
        for (ch in text) {
            if (ch.isDigit()) Box(Modifier.width(digitW), contentAlignment = Alignment.Center) { Text(ch.toString(), style = style, maxLines = 1, softWrap = false) }
            else Text(ch.toString(), style = style, maxLines = 1, softWrap = false)
        }
    }
}

/** Tiêu đề mục nhỏ. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.sp, modifier = modifier.padding(top = 18.dp, bottom = 8.dp))
}

/** Thanh tiến độ bo tròn. */
@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(height).clip(CircleShape).background(color))
    }
}

