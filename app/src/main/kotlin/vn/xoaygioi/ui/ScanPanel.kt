package vn.xoaygioi.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import vn.xoaygioi.cube.CubeColors
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.scan.FaceSampler
import vn.xoaygioi.cube.scan.LiveClassifier
import vn.xoaygioi.cube.scan.PixelSource
import vn.xoaygioi.cube.scan.ScanPlan
import vn.xoaygioi.cube.scan.ScanSolver
import vn.xoaygioi.cube.scan.SyntheticFrame
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.QuickSolver
import java.util.concurrent.Executors
import kotlin.random.Random

/** Một khung hình đã lấy mẫu: 9 màu + kích thước ảnh đứng (để vẽ khung lưới đúng chỗ). */
private class Sampled(val rgb: IntArray, val uprightW: Int, val uprightH: Int)

/** Đọc điểm ảnh từ khung hình RGBA_8888 của CameraX. */
private class ImageProxySource(img: ImageProxy) : PixelSource {
    private val plane = img.planes[0]
    private val buf = plane.buffer
    private val row = plane.rowStride
    private val px = plane.pixelStride
    override val width = img.width
    override val height = img.height
    override fun rgb(x: Int, y: Int): Int {
        val o = y * row + x * px
        return ((buf.get(o).toInt() and 0xFF) shl 16) or ((buf.get(o + 1).toInt() and 0xFF) shl 8) or (buf.get(o + 2).toInt() and 0xFF)
    }
}

/**
 * Quét 6 mặt bằng camera. Mỗi mặt: đưa vào khung, app nhận màu từng ô và tự chụp khi hình ổn định và đúng tâm cần quét.
 * [demo] = dùng ảnh giả lập thay cho camera (chạy thử trên máy ảo).
 */
@Composable
fun ScanPanel(
    app: AppState,
    demo: Boolean,
    onDone: (ScanSolver.Result) -> Unit,
    onCancel: () -> Unit,
    onManual: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var step by remember { mutableIntStateOf(0) }
    val captured = remember { mutableStateListOf<IntArray?>(null, null, null, null, null, null) }
    var live by remember { mutableStateOf<Sampled?>(null) }
    var liveCls by remember { mutableStateOf<List<Int?>>(List(9) { null }) }
    var stable by remember { mutableIntStateOf(0) }
    val recent = remember { ArrayDeque<IntArray>() }
    var torch by remember { mutableStateOf(false) }
    var hasTorch by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var hasPerm by remember {
        mutableStateOf(demo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by remember { mutableStateOf(false) }
    var demoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val demoTarget = remember { if (demo) QuickSolver.randomState(Random(System.nanoTime())) else null }
    var finishing by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> hasPerm = ok; denied = !ok }
    LaunchedEffect(Unit) { if (!hasPerm) launcher.launch(Manifest.permission.CAMERA) }

    val face = ScanPlan.ORDER[step]
    val guide = app.scanGuide

    // Hình 3D chỉ mặt cần quét
    LaunchedEffect(step) {
        guide.reset(CubeState.solved(3))
        guide.interactive = false
        val g = Geometry.of(3)
        guide.focus = (0 until 9).map { g.index(face, it / 3, it % 3) }.toSet()
        val (yaw, pitch) = when (face) {
            Geometry.F -> -22f to 14f
            Geometry.R -> -68f to 14f
            Geometry.B -> -158f to 14f
            Geometry.L -> 112f to 14f
            Geometry.U -> -22f to 72f
            else -> -22f to -72f
        }
        val cur = guide.yaw
        val k = Math.round((cur - yaw) / 360f)
        guide.viewAnim = CubeModel.ViewAnim(cur, yaw + 360f * k, guide.pitch, pitch, System.nanoTime(), 500_000_000L)
        guide.requestRender()
    }

    suspend fun finish() {
        if (captured.any { it == null } || finishing) return
        finishing = true
        val faces = Array(6) { captured[it]!! }
        val r = withContext(Dispatchers.Default) { ScanSolver.assemble(faces) }
        if (demoTarget != null) Log.i("XG_SCAN", "demo match=${r.state == demoTarget} uncertain=${r.uncertain.size}")
        onDone(r)
    }

    fun capture() {
        if (recent.isEmpty()) return
        val avg = IntArray(9) { i ->
            var r = 0; var g = 0; var b = 0
            for (f in recent) { r += (f[i] shr 16) and 0xFF; g += (f[i] shr 8) and 0xFF; b += f[i] and 0xFF }
            val n = recent.size
            ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
        }
        captured[face] = avg
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        recent.clear(); stable = 0
        val next = (1..6).map { (step + it) % 6 }.firstOrNull { captured[ScanPlan.ORDER[it]] == null }
        if (next != null) step = next
    }

    val onFrame by rememberUpdatedState<(Sampled) -> Unit>({ s ->
        if (!finishing) {
            live = s
            val cls = s.rgb.map { LiveClassifier.classify(it) }
            stable = if (cls == liveCls && cls.all { it != null } && cls[4] == face) stable + 1 else 0
            liveCls = cls
            recent.addLast(s.rgb); while (recent.size > 6) recent.removeFirst()
            if (stable >= 6) capture()
        }
    })

    LaunchedEffect(captured.count { it != null }) { if (captured.all { it != null }) finish() }

    // Nguồn ảnh giả lập cho chế độ demo
    if (demo && demoTarget != null) LaunchedEffect(step) {
        val rnd = Random(step * 31 + 7)
        while (isActive && !finishing) {
            val f = ScanPlan.ORDER[step]
            val (frame, bmp) = withContext(Dispatchers.Default) {
                val fr = SyntheticFrame(demoTarget, f, rnd, 240, 320)
                val pixels = IntArray(fr.upright.size) { fr.upright[it] or (0xFF shl 24) }
                fr to Bitmap.createBitmap(pixels, fr.uprightW, fr.uprightH, Bitmap.Config.ARGB_8888)
            }
            demoBitmap = bmp
            onFrame(Sampled(FaceSampler.sample(frame, SyntheticFrame.ROTATION), frame.uprightW, frame.uprightH))
            delay(110)
        }
    }

    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            StageBox(Modifier.size(84.dp)) {
                CubeSurface(guide, Modifier.fillMaxSize(), description = "Hình mặt cần quét", controls = false)
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("MẶT ${step + 1}/6", cs.primary, cs.onPrimary)
                    Box(Modifier.padding(start = 8.dp).size(14.dp).clip(CircleShape).background(stickerColor(face)).border(1.dp, Color(0x33000000), CircleShape))
                    Text("Tâm ${CubeColors.NAMES_VI[face]}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 6.dp))
                }
                Text(ScanPlan.instruction(step), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
        }

        when {
            !hasPerm -> XCard(color = cs.errorContainer, border = false) {
                Text(if (denied) "App cần quyền dùng camera để quét khối." else "Đang xin quyền dùng camera…", color = cs.onErrorContainer,
                    style = MaterialTheme.typography.titleSmall)
                if (denied) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, contentPadding = TightPadding) { Text("Cho phép") }
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    }, contentPadding = TightPadding) { Text("Mở cài đặt") }
                    TextButton(onClick = onManual) { Text("Tô màu tay") }
                }
            }
            else -> {
                val status = when {
                    live == null -> "Đang mở camera…"
                    liveCls[4] != null && liveCls[4] != face -> "Tâm đang là màu ${CubeColors.NAMES_VI[liveCls[4]!!]}, cần mặt có tâm ${CubeColors.NAMES_VI[face]}."
                    liveCls.any { it == null } -> "Đưa mặt khối vào vừa khung, giữ yên. Nếu tối quá hãy bật đèn."
                    else -> "Giữ yên… app sẽ tự chụp."
                }
                val ready = liveCls.all { it != null } && liveCls[4] == face
                Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(28.dp)).background(Color.Black)) {
                    if (demo) demoBitmap?.let {
                        Image(it.asImageBitmap(), contentDescription = "Ảnh giả lập", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else CameraFeed(
                        torch = torch,
                        onFrame = { onFrame(it) },
                        onTorchAvailable = { hasTorch = it },
                        onError = { cameraError = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    GridOverlay(live, liveCls, face, stable, Modifier.fillMaxSize().semantics { contentDescription = "Khung quét mặt khối" })
                    if (hasTorch) IconButton(onClick = { torch = !torch },
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(44.dp).background(Color(0x66000000), CircleShape)) {
                        Icon(if (torch) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, contentDescription = if (torch) "Tắt đèn" else "Bật đèn", tint = Color.White)
                    }
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(14.dp).clip(CircleShape)
                            .background(if (ready) Color(0xE60E9461) else Color(0xB3000000)).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (ready) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                        Text(status, color = Color.White, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
                cameraError?.let { InfoBanner(it, Tone.ERROR) }
            }
        }

        // 6 mặt đã chụp (chạm để quét lại)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            for ((i, f) in ScanPlan.ORDER.withIndex()) {
                val data = captured[f]
                val cur = i == step
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (cur) cs.primaryContainer else cs.surfaceContainerLow)
                        .border(if (cur) 2.dp else 1.dp, if (cur) cs.primary else Xg.extra.cardBorder, RoundedCornerShape(14.dp))
                        .clickable { captured[f] = null; step = i; stable = 0; recent.clear() }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        MiniFace(data)
                        if (data != null) Icon(Icons.Rounded.CheckCircle, contentDescription = "Đã chụp", tint = Xg.extra.success,
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).size(15.dp).background(cs.surface, CircleShape))
                    }
                    Text(CubeColors.NAMES_VI[f], style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 3.dp),
                        color = if (cur) cs.onPrimaryContainer else cs.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("Chụp mặt này", { capture() }, Modifier.weight(1.3f), icon = Icons.Rounded.PhotoCamera, enabled = live != null && hasPerm)
            BigButton("Huỷ quét", onCancel, Modifier.weight(1f), kind = BtnKind.OUTLINE)
        }
        InfoBanner("Mẹo: đủ ánh sáng, không loá, mặt khối chiếm gần hết khung. Chạm một ô nhỏ bên trên để quét lại mặt đó.", Tone.TIP,
            Modifier.padding(top = 6.dp, bottom = 20.dp))
    }
}

/** Ô vuông nhỏ hiện 9 màu của một mặt đã chụp. */
@Composable
private fun MiniFace(rgb: IntArray?) {
    val empty = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(30.dp)) {
        val c = size.width / 3
        val r = CornerRadius(c * 0.22f)
        for (i in 0 until 9) {
            val col = rgb?.let { LiveClassifier.classify(it[i]) }
            val color = when {
                rgb == null -> empty
                col != null -> stickerColor(col)
                else -> Color(0xFF000000 or rgb[i].toLong())
            }
            drawRoundRect(color, Offset((i % 3) * c + 1, (i / 3) * c + 1), GSize(c - 2, c - 2), r)
        }
    }
}

/** Khung ngắm kiểu máy ảnh: tối vùng ngoài, 4 góc bo, lưới 3x3 mảnh, chấm màu app đang nhận ở mỗi ô. */
@Composable
private fun GridOverlay(live: Sampled?, cls: List<Int?>, face: Int, stable: Int, modifier: Modifier) {
    Canvas(modifier) {
        // Vùng ảnh hiển thị (ảnh đứng được co vừa khung, giữ tỉ lệ)
        val uw = live?.uprightW?.toFloat() ?: 3f
        val uh = live?.uprightH?.toFloat() ?: 4f
        val scale = minOf(size.width / uw, size.height / uh)
        val fw = uw * scale; val fh = uh * scale
        val fx = (size.width - fw) / 2; val fy = (size.height - fh) / 2
        val side = fw * FaceSampler.GRID
        val left = fx + (fw - side) / 2; val top = fy + (fh - side) / 2
        val ready = cls.all { it != null } && cls[4] == face
        val frameColor = when { ready -> Color(0xFF39D98A); cls[4] != null && cls[4] != face -> Color(0xFFFF6B6B); else -> Color.White }
        val dim = Color(0x80000000)
        drawRect(dim, Offset(fx, fy), GSize(fw, top - fy))
        drawRect(dim, Offset(fx, top + side), GSize(fw, fy + fh - top - side))
        drawRect(dim, Offset(fx, top), GSize(left - fx, side))
        drawRect(dim, Offset(left + side, top), GSize(fx + fw - left - side, side))
        val cell = side / 3
        val thin = 1.dp.toPx()
        for (k in 1..2) {
            drawLine(Color.White.copy(alpha = 0.45f), Offset(left + k * cell, top), Offset(left + k * cell, top + side), thin)
            drawLine(Color.White.copy(alpha = 0.45f), Offset(left, top + k * cell), Offset(left + side, top + k * cell), thin)
        }
        for (r in 0 until 3) for (c in 0 until 3) {
            val k = cls.getOrNull(r * 3 + c)
            val center = Offset(left + (c + 0.5f) * cell, top + (r + 0.5f) * cell)
            drawCircle(Color.White, radius = cell * 0.15f, center = center)
            drawCircle(if (k == null) Color(0x55000000) else stickerColor(k), radius = cell * 0.115f, center = center)
        }
        // 4 góc khung ngắm
        val len = side * 0.16f
        val w = 5.dp.toPx()
        val o = w / 2
        val corners = listOf(
            Triple(Offset(left - o, top - o), 1f, 1f), Triple(Offset(left + side + o, top - o), -1f, 1f),
            Triple(Offset(left - o, top + side + o), 1f, -1f), Triple(Offset(left + side + o, top + side + o), -1f, -1f),
        )
        for ((p, dx, dy) in corners) {
            drawLine(frameColor, p, Offset(p.x + dx * len, p.y), w, cap = StrokeCap.Round)
            drawLine(frameColor, p, Offset(p.x, p.y + dy * len), w, cap = StrokeCap.Round)
        }
        if (ready && stable > 0) {
            val p = (stable / 6f).coerceIn(0f, 1f)
            val y = top + side + 16.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.3f), Offset(left, y), Offset(left + side, y), 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color(0xFF39D98A), Offset(left, y), Offset(left + side * p, y), 6.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** Xem trước camera sau (CameraX) + phân tích từng khung để lấy màu 9 ô. */
@Composable
private fun CameraFeed(torch: Boolean, onFrame: (Sampled) -> Unit, onTorchAvailable: (Boolean) -> Unit, onError: (String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val frameCb by rememberUpdatedState(onFrame)
    var camera by remember { mutableStateOf<Camera?>(null) }
    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val selector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build()
                val preview = Preview.Builder().setResolutionSelector(selector).build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(selector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                analysis.setAnalyzer(executor) { img ->
                    try {
                        val rot = img.imageInfo.rotationDegrees
                        val src = ImageProxySource(img)
                        val (uw, uh) = FaceSampler.uprightSize(src, rot)
                        val s = Sampled(FaceSampler.sample(src, rot), uw, uh)
                        main.post { frameCb(s) }
                    } catch (e: Exception) {
                        Log.w("XG_SCAN", "phân tích khung lỗi", e)
                    } finally { img.close() }
                }
                p.unbindAll()
                val cam = try {
                    p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (e: Exception) {
                    p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                }
                camera = cam
                onTorchAvailable(cam.cameraInfo.hasFlashUnit())
            } catch (e: Exception) {
                Log.e("XG_SCAN", "không mở được camera", e)
                onError("Không mở được camera: ${e.message ?: e.javaClass.simpleName}. Bạn có thể tô màu tay thay thế.")
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            try { provider?.unbindAll() } catch (_: Exception) {}
            executor.shutdown()
        }
    }
    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }
    AndroidView(factory = { previewView }, modifier = modifier)
}
