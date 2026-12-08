package vn.xoaygioi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xoaygioi.R
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Pieces
import vn.xoaygioi.data.Highlight
import vn.xoaygioi.data.Lesson
import vn.xoaygioi.data.Lessons
import vn.xoaygioi.data.Level
import vn.xoaygioi.data.PracticeKind
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.QuickSolver
import kotlin.random.Random

@Composable
fun LearnScreen(app: AppState, start: String?, onOpenLibrary: () -> Unit = {}) {
    var openId by remember { mutableStateOf(if (start == "lesson") "l1-2" else null) }
    var refresh by remember { mutableIntStateOf(0) }
    val lesson = openId?.let { Lessons.byId(it) }
    if (lesson != null) {
        BackHandler { openId = null; refresh++ }
        LessonScreen(app, lesson, autoPractice = start == "lesson", onClose = { openId = null; refresh++ })
        return
    }
    val doneMap = remember(refresh) { Lessons.all.associate { it.id to app.prefs.lessonDone(it.id) } }
    val doneCount = doneMap.values.count { it }
    val total = Lessons.all.size
    val next = Lessons.all.firstOrNull { doneMap[it.id] != true }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        BrandBar(Modifier.padding(top = 8.dp)) {
            Pill("$doneCount/$total bài", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        }
        ScreenHeader("Học giải khối Rubik", "Từ con số 0 đến tự giải được khối 3x3. Mỗi bài có xem mẫu và thực hành trên khối ảo.")
        HeroCard(doneCount, total, started = doneCount > 0, allDone = next == null) { openId = (next ?: Lessons.all.first()).id }
        for (level in Lessons.levels) {
            LevelHeader(level)
            for ((i, l) in level.lessons.withIndex()) {
                LessonRow(l, done = doneMap[l.id] == true, isNext = next?.id == l.id, first = i == 0, last = i == level.lessons.size - 1) { openId = l.id }
            }
        }
        LibraryTeaser(onOpenLibrary)
        ComingSoon()
        Spacer(Modifier.height(24.dp))
    }
}

/** Thẻ lộ trình nổi bật, màu chàm như icon app. */
@Composable
private fun HeroCard(done: Int, total: Int, started: Boolean, allDone: Boolean, onGo: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp).clip(RoundedCornerShape(28.dp)).background(Xg.extra.hero)) {
        // khối trang trí, tràn ra mép phải
        Image(painterResource(R.drawable.ic_logo), contentDescription = null,
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 34.dp, y = 10.dp).size(132.dp))
        Column(Modifier.padding(20.dp).fillMaxWidth(0.64f)) {
            Pill("LỘ TRÌNH 3x3", Color.White.copy(alpha = 0.18f), Color.White)
            Text("Giải trọn khối Rubik qua ${total} bài ngắn", style = MaterialTheme.typography.titleLarge, color = Color.White,
                modifier = Modifier.padding(top = 10.dp))
            ProgressLine(done.toFloat() / total, Modifier.padding(top = 14.dp), color = Palette.Yellow, track = Color.White.copy(alpha = 0.22f), height = 7.dp)
            Text("Đã xong $done/$total bài", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 6.dp))
            Button(
                onClick = onGo, shape = CircleShape, modifier = Modifier.padding(top = 14.dp).height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Palette.Indigo),
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(when { allDone -> "Ôn lại từ đầu"; started -> "Học tiếp"; else -> "Bắt đầu học" }, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun LevelHeader(level: Level) {
    val parts = level.title.split(" · ")
    Row(Modifier.padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Text("${level.number}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(parts.first().uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
            Text(parts.getOrElse(1) { level.title }, style = MaterialTheme.typography.titleLarge)
            Text(level.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Một bài trong lộ trình: nút tròn trên đường nối + thẻ bài. */
@Composable
private fun LessonRow(l: Lesson, done: Boolean, isNext: Boolean, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val lineColor = cs.outlineVariant
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier.width(44.dp).fillMaxHeight().drawBehind {
                val x = size.width / 2
                val w = 3.dp.toPx()
                if (!first) drawLine(lineColor, Offset(x, 0f), Offset(x, size.height / 2), w)
                if (!last) drawLine(lineColor, Offset(x, size.height / 2), Offset(x, size.height), w)
            },
            contentAlignment = Alignment.Center,
        ) {
            when {
                done -> Box(Modifier.size(34.dp).clip(CircleShape).background(Xg.extra.success), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = "Đã xong", tint = cs.surface, modifier = Modifier.size(20.dp))
                }
                isNext -> Box(Modifier.size(40.dp).clip(CircleShape).background(cs.primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                        Text("${l.number}", color = cs.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
                else -> Box(Modifier.size(32.dp).clip(CircleShape).background(cs.surfaceContainerLow).border(2.dp, cs.outline, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${l.number}", color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        XCard(Modifier.weight(1f).padding(vertical = 5.dp), onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            color = if (isNext) cs.primaryContainer.copy(alpha = if (Xg.extra.dark) 0.35f else 0.55f) else cs.surfaceContainerLow) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bài ${l.number}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                        if (isNext) Pill("TIẾP THEO", cs.primary, cs.onPrimary, Modifier.padding(start = 8.dp))
                        if (l.practice != PracticeKind.NONE) Icon(Icons.Rounded.SportsEsports, contentDescription = "Có thực hành",
                            tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                    }
                    Text(l.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 1.dp))
                    Text(l.goal, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = cs.outline)
            }
        }
    }
}

/** Lối vào thư viện tình huống (nằm ở tab Khối ảo). */
@Composable
private fun LibraryTeaser(onOpen: () -> Unit) {
    SectionLabel("Luyện thêm")
    MethodCard(Icons.Rounded.AutoStories, "Thư viện tình huống",
        "Mọi trường hợp hay gặp kèm hình và công thức: 7 bước, 4LLL, F2L, OLL, PLL. Luyện ngay trên khối ảo.",
        MaterialTheme.colorScheme.tertiary, badge = "MỚI", onClick = onOpen)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComingSoon() {
    SectionLabel("Sắp có")
    XCard(color = MaterialTheme.colorScheme.surfaceContainer, border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.secondary, 40.dp)
            Spacer(Modifier.width(12.dp))
            Text("Bài giảng các cấp nâng cao đang được soạn", style = MaterialTheme.typography.titleSmall)
        }
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (t in listOf("Cấp 2 · CFOP 4-look", "Cấp 3 · CFOP đầy đủ", "Lộ trình 4x4", "Lộ trình 5x5"))
                Pill(t, MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun highlightStickers(h: Highlight): Set<Int> {
    val p = Pieces.of(3); val g = Geometry.of(3)
    return when (h) {
        Highlight.NONE -> emptySet()
        Highlight.CENTERS -> (0 until 6).map { g.index(it, 1, 1) }.toSet()
        Highlight.EDGES -> p.edges.flatMap { it.toList() }.toSet()
        Highlight.CORNERS -> p.corners.flatMap { it.toList() }.toSet()
    }
}

@Composable
private fun LessonScreen(app: AppState, lesson: Lesson, autoPractice: Boolean, onClose: () -> Unit) {
    val model = app.lesson
    val scope = rememberCoroutineScope()
    var card by remember(lesson.id) { mutableIntStateOf(0) }
    var practicing by remember(lesson.id) { mutableStateOf(false) }
    var cube by remember { mutableStateOf(model.state) }
    var message by remember(lesson.id) { mutableStateOf<String?>(null) }
    var hintLevel by remember(lesson.id) { mutableIntStateOf(0) }
    var usedHint by remember(lesson.id) { mutableStateOf(false) }
    var success by remember(lesson.id) { mutableStateOf(false) }
    var target by remember(lesson.id) { mutableStateOf("R") }
    var score by remember(lesson.id) { mutableIntStateOf(0) }
    val rnd = remember { Random(System.nanoTime()) }

    fun newTarget() { target = listOf("R", "L", "U", "D", "F", "B").random(rnd) + listOf("", "'").random(rnd) }

    fun startPractice() {
        practicing = true; success = false; hintLevel = 0; usedHint = false; message = null
        model.focus = emptySet(); model.hint = null; model.interactive = true
        when (lesson.practice) {
            PracticeKind.NOTATION_GAME -> { model.reset(CubeState.solved(3)); cube = model.state; score = 0; newTarget() }
            PracticeKind.STAGE -> scope.launch {
                message = "Đang tạo tình huống…"
                val s = withContext(Dispatchers.Default) {
                    val r = QuickSolver.randomState(rnd)
                    LblSolver.result(r, LblSolver.solve(r, lesson.startAfter!!))
                }
                model.reset(s); cube = s; message = null
            }
            PracticeKind.NONE -> {}
        }
    }

    DisposableEffect(model, lesson.id) {
        model.listener = CubeModel.Listener { m, s, byUser ->
            cube = s
            if (!practicing || !byUser) return@Listener
            when (lesson.practice) {
                PracticeKind.NOTATION_GAME -> {
                    if (m.sameEffect(Notation.move(target, 3))) {
                        score++
                        if (score >= 8) { success = true; message = "Giỏi lắm! Bạn đã làm đúng 8 nước."; app.prefs.setLessonDone(lesson.id) }
                        else { message = "Đúng rồi! ($score/8)"; newTarget() }
                    } else {
                        message = "Chưa đúng: bạn vừa làm ${m.label}. Thử lại nhé."
                        model.enqueue(m.inverse())
                    }
                }
                PracticeKind.STAGE -> if (lesson.done!!(s) && !success) {
                    success = true
                    app.prefs.setLessonDone(lesson.id); app.prefs.addPractice(lesson.id, clean = !usedHint)
                    message = if (usedHint) "Hoàn thành! Lần sau thử không dùng gợi ý nhé." else "Hoàn thành mà không cần gợi ý. Xuất sắc!"
                }
                PracticeKind.NONE -> {}
            }
        }
        onDispose { model.listener = null; model.focus = emptySet(); model.hint = null }
    }

    LaunchedEffect(lesson.id) {
        model.reset(CubeState.solved(3)); cube = model.state; model.interactive = true
        if (autoPractice && lesson.practice != PracticeKind.NONE) startPractice()
    }
    LaunchedEffect(card, practicing) {
        if (!practicing) model.focus = highlightStickers(lesson.cards.getOrNull(card)?.highlight ?: Highlight.NONE)
    }

    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại danh sách bài học") }
            Text("Cấp ${lesson.level} · Bài ${lesson.number}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        }
        Text(lesson.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 2.dp))
        Text(lesson.goal, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
        StageBox(Modifier.fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize()) }

        if (!practicing) {
            val c = lesson.cards[card]
            XCard(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lý thuyết", style = MaterialTheme.typography.labelMedium, color = cs.primary, modifier = Modifier.weight(1f))
                    // chấm trang
                    for (i in lesson.cards.indices) Box(Modifier.padding(start = 4.dp).size(width = if (i == card) 16.dp else 6.dp, height = 6.dp)
                        .clip(CircleShape).background(if (i == card) cs.primary else cs.outlineVariant))
                    Text("${card + 1}/${lesson.cards.size}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                }
                Text(c.text, style = MaterialTheme.typography.bodyLarge, fontSize = 17.sp, lineHeight = 26.sp, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                    BigButton("Trước", { card-- }, Modifier.weight(1f), icon = Icons.Rounded.ChevronLeft, enabled = card > 0, kind = BtnKind.OUTLINE)
                    BigButton("Tiếp", { card++ }, Modifier.weight(1f), icon = Icons.Rounded.ChevronRight, enabled = card < lesson.cards.size - 1, kind = BtnKind.TONAL)
                }
            }
            lesson.algorithm?.let {
                XCard(Modifier.padding(top = 10.dp), color = cs.secondaryContainer.copy(alpha = if (Xg.extra.dark) 0.35f else 0.6f), border = false) {
                    Text("Thuật toán của bài", style = MaterialTheme.typography.labelMedium, color = cs.onSecondaryContainer)
                    AlgKeys(it, Modifier.padding(top = 10.dp))
                }
            }
            if (lesson.mistakes.isNotEmpty()) {
                SectionLabel("Lỗi hay gặp")
                for (m in lesson.mistakes) InfoBanner(m, Tone.WARN)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp, bottom = 20.dp)) {
                BigButton("Xem mẫu", {
                    model.focus = emptySet()
                    if (lesson.practice == PracticeKind.STAGE) scope.launch {
                        val (s, moves) = withContext(Dispatchers.Default) {
                            val r = QuickSolver.randomState(rnd)
                            val st = LblSolver.result(r, LblSolver.solve(r, lesson.startAfter!!))
                            var cur = st
                            val out = ArrayList<vn.xoaygioi.cube.Move>()
                            for (step in LblSolver.solve(st)) { if (lesson.done!!(cur)) break; out.addAll(step.moves); cur = cur.apply(step.moves) }
                            st to out
                        }
                        model.reset(s); model.enqueue(moves)
                    } else {
                        model.reset(CubeState.solved(3)); lesson.demo?.let { d -> parseOrNull(d, 3)?.let { model.enqueue(it) } }
                    }
                }, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, kind = BtnKind.TONAL)
                if (lesson.practice != PracticeKind.NONE) BigButton("Thực hành", { startPractice() }, Modifier.weight(1f), icon = Icons.Rounded.SportsEsports)
                else BigButton("Đã hiểu", { app.prefs.setLessonDone(lesson.id); onClose() }, Modifier.weight(1f), icon = Icons.Rounded.Check)
            }
        } else {
            message?.let {
                if (it.startsWith("Đang")) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text(it)
                } else InfoBanner(it, if (success) Tone.SUCCESS else Tone.TIP, Modifier.padding(top = 8.dp))
            }
            when (lesson.practice) {
                PracticeKind.NOTATION_GAME -> if (!success) XCard(Modifier.padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Hãy làm nước:", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            Text(MoveText.describe(target), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                        }
                        KeyCap(target, fontSize = 30.sp, highlighted = true, minWidth = 76.dp, height = 70.dp)
                    }
                    ProgressLine(score / 8f, Modifier.padding(top = 14.dp), color = Xg.extra.success)
                    Text("Vuốt trên khối hoặc bấm phím bên dưới · $score/8", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp))
                }
                PracticeKind.STAGE -> if (!success) {
                    Text("Mục tiêu: ${lesson.goal}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
                    if (hintLevel > 0) {
                        val step = remember(cube) { LblSolver.nextStep(cube) }
                        if (step != null) XCard(Modifier.padding(vertical = 6.dp), color = cs.primaryContainer.copy(alpha = if (Xg.extra.dark) 0.35f else 0.55f), border = false) {
                            Text(step.title, style = MaterialTheme.typography.titleMedium)
                            Text(step.detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                            if (hintLevel >= 2) AlgKeys(step.moves.joinToString(" ") { it.label }, Modifier.padding(top = 10.dp), small = true)
                        }
                        LaunchedEffect(step) { model.focus = step?.focus?.toSet() ?: emptySet() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        BigButton(if (hintLevel < 2) "Gợi ý" else "Làm giúp bước này", {
                            usedHint = true
                            if (hintLevel < 2) hintLevel++ else LblSolver.nextStep(cube)?.let { model.enqueue(it.moves) }
                        }, Modifier.weight(1f), kind = BtnKind.TONAL)
                        BigButton("Tình huống khác", { startPractice() }, Modifier.weight(1f), kind = BtnKind.OUTLINE)
                    }
                }
                PracticeKind.NONE -> {}
            }
            if (!success) MovePad(3) { t -> model.enqueue(Notation.move(t, 3), byUser = true) }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                BigButton("Luyện thêm", { startPractice() }, Modifier.weight(1f), icon = Icons.Rounded.Refresh)
                BigButton("Về danh sách bài", onClose, Modifier.weight(1f), kind = BtnKind.OUTLINE)
            }
            TextButton(onClick = { practicing = false; model.reset(CubeState.solved(3)); cube = model.state }, modifier = Modifier.padding(bottom = 16.dp)) {
                Text("Xem lại lý thuyết")
            }
        }
    }
}
