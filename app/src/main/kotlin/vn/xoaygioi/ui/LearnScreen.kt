package vn.xoaygioi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Geometry
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.Pieces
import vn.xoaygioi.data.Highlight
import vn.xoaygioi.data.Lesson
import vn.xoaygioi.data.Lessons
import vn.xoaygioi.data.PracticeKind
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.QuickSolver
import kotlin.random.Random

@Composable
fun LearnScreen(app: AppState, start: String?) {
    var openId by remember { mutableStateOf(if (start == "lesson") "l1-2" else null) }
    var refresh by remember { mutableIntStateOf(0) }
    val lesson = openId?.let { Lessons.byId(it) }
    if (lesson != null) {
        BackHandler { openId = null; refresh++ }
        LessonScreen(app, lesson, autoPractice = start == "lesson", onClose = { openId = null; refresh++ })
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Text("Học giải khối Rubik", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Đi lần lượt từng bài. Mỗi bài có phần xem mẫu và thực hành trên khối ảo.", style = MaterialTheme.typography.bodyMedium)
        val doneMap = remember(refresh) { Lessons.all.associate { it.id to app.prefs.lessonDone(it.id) } }
        for (level in Lessons.levels) {
            SectionTitle(level.title)
            Text(level.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (l in level.lessons) {
                val done = doneMap[l.id] == true
                ElevatedCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { openId = l.id }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.PlayCircle, contentDescription = if (done) "Đã xong" else "Chưa học",
                            tint = if (done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Bài ${l.number}. ${l.title}", fontWeight = FontWeight.Bold)
                            Text(l.goal, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        SectionTitle("Sắp có")
        Text("Cấp 2 (CFOP 4-look), Cấp 3 (CFOP đầy đủ), lộ trình 4x4 và 5x5.", style = MaterialTheme.typography.bodySmall)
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("◀ Bài học") }
        }
        Text("Bài ${lesson.number}. ${lesson.title}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(lesson.goal, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CubeSurface(model, Modifier.fillMaxWidth().aspectRatioSquare().padding(vertical = 6.dp))

        if (!practicing) {
            val c = lesson.cards[card]
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${card + 1}/${lesson.cards.size}", style = MaterialTheme.typography.labelMedium)
                    Text(c.text, fontSize = 17.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                OutlinedButton(onClick = { card-- }, enabled = card > 0, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("◀ Trước") }
                OutlinedButton(onClick = { card++ }, enabled = card < lesson.cards.size - 1, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Tiếp ▶") }
            }
            lesson.algorithm?.let {
                Text("Thuật toán của bài", style = MaterialTheme.typography.labelLarge)
                Text(it, fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.secondary)
            }
            if (lesson.mistakes.isNotEmpty()) {
                SectionTitle("Lỗi hay gặp")
                for (m in lesson.mistakes) Text("• $m", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                FilledTonalButton(onClick = {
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
                }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Xem mẫu") }
                if (lesson.practice != PracticeKind.NONE) Button(onClick = { startPractice() }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Thực hành") }
                else Button(onClick = { app.prefs.setLessonDone(lesson.id); onClose() }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Đã hiểu") }
            }
        } else {
            message?.let {
                Card(colors = CardDefaults.cardColors(containerColor = if (success) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text(it, Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold) }
            }
            when (lesson.practice) {
                PracticeKind.NOTATION_GAME -> if (!success) {
                    Text("Hãy làm nước:", style = MaterialTheme.typography.labelLarge)
                    Text(target, fontSize = 44.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.secondary)
                    Text(MoveText.describe(target))
                    Text("Vuốt trên khối hoặc bấm nút bên dưới.", style = MaterialTheme.typography.bodySmall)
                }
                PracticeKind.STAGE -> if (!success) {
                    Text("Mục tiêu: ${lesson.goal}", fontWeight = FontWeight.SemiBold)
                    if (hintLevel > 0) {
                        val step = remember(cube) { LblSolver.nextStep(cube) }
                        if (step != null) Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(step.title, fontWeight = FontWeight.Bold)
                                Text(step.detail)
                                if (hintLevel >= 2) Text("Các nước: ${step.moves.joinToString(" ") { it.label }}", fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        LaunchedEffect(step) { model.focus = step?.focus?.toSet() ?: emptySet() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            usedHint = true
                            if (hintLevel < 2) hintLevel++ else LblSolver.nextStep(cube)?.let { model.enqueue(it.moves) }
                        }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text(if (hintLevel < 2) "Gợi ý" else "Làm giúp bước này") }
                        OutlinedButton(onClick = { startPractice() }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Tình huống khác") }
                    }
                }
                PracticeKind.NONE -> {}
            }
            if (!success) MovePad(3) { t -> model.enqueue(Notation.move(t, 3), byUser = true) }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { startPractice() }, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Luyện thêm") }
                OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f), contentPadding = TightPadding) { Text("Về danh sách bài") }
            }
            TextButton(onClick = { practicing = false; model.reset(CubeState.solved(3)); cube = model.state }) { Text("Xem lại lý thuyết") }
        }
    }
}
