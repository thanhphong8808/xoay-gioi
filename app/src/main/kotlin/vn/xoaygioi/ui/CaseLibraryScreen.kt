package vn.xoaygioi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.AlgTools
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.inverse
import vn.xoaygioi.render.CubeModel
import vn.xoaygioi.solver.cases.AlgCase
import vn.xoaygioi.solver.cases.CaseCheck
import vn.xoaygioi.solver.cases.CaseLibrary
import vn.xoaygioi.solver.cases.CaseSet
import vn.xoaygioi.solver.cases.Diagram
import kotlin.random.Random

/** Thư viện tình huống: chọn bộ (Người mới, 4LLL, F2L, OLL, PLL), xem hình + công thức, bấm để luyện. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaseLibraryScreen(app: AppState, startCase: String? = null, startSet: String? = null, onClose: () -> Unit) {
    var setId by rememberSaveable { mutableStateOf(startCase?.let { CaseLibrary.setOf(it)?.id } ?: startSet ?: "beginner") }
    var openCase by rememberSaveable { mutableStateOf(startCase) }
    var refresh by remember { mutableIntStateOf(0) }
    val open = openCase?.let { CaseLibrary.case(it) }
    if (open != null) {
        BackHandler { openCase = null; refresh++ }
        CasePracticeScreen(app, open, onClose = { openCase = null; refresh++ }, onOpen = { openCase = it })
        return
    }
    BackHandler(onBack = onClose)
    val set = CaseLibrary.set(setId) ?: CaseLibrary.sets.first()
    val cs = MaterialTheme.colorScheme
    val learned = remember(setId, refresh) { set.cases.count { app.prefs.caseLearned(it.id) } }
    Column(Modifier.fillMaxSize()) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = ScreenPadding - 12.dp, top = 6.dp)) {
        IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại khối ảo") }
        Text("Khối ảo", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        Text("Thư viện tình huống", style = MaterialTheme.typography.headlineMedium)
        Text("${CaseLibrary.sets.sumOf { it.cases.size }} tình huống có hình và công thức, luyện ngay trên khối ảo.",
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
        // chọn bộ
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in CaseLibrary.sets) {
                val sel = s.id == setId
                Surface(
                    onClick = { setId = s.id }, shape = CircleShape,
                    color = if (sel) cs.primary else cs.surfaceContainerLow,
                    border = if (sel) null else androidx.compose.foundation.BorderStroke(1.dp, Xg.extra.cardBorder),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.short, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = if (sel) cs.onPrimary else cs.onSurface)
                        Text(" ${s.cases.size}", style = MaterialTheme.typography.labelMedium, color = if (sel) cs.onPrimary.copy(alpha = 0.75f) else cs.onSurfaceVariant)
                    }
                }
            }
        }
        XCard(Modifier.padding(top = 12.dp), color = cs.primaryContainer.copy(alpha = if (Xg.extra.dark) 0.35f else 0.55f), border = false) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(set.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Pill(set.level.uppercase(), cs.primary, cs.onPrimary)
            }
            Text(set.intro, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                ProgressLine(learned.toFloat() / set.cases.size, Modifier.weight(1f), color = Xg.extra.success)
                Text("  Đã thuộc $learned/${set.cases.size}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
        for (g in set.groups) {
            Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp))
            Text(g.hint, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            for (row in g.cases.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    for (c in row) CaseCard(c, learnedNow = remember(c.id, refresh) { app.prefs.caseLearned(c.id) },
                        solved = remember(c.id, refresh) { app.prefs.caseSolved(c.id) }, modifier = Modifier.weight(1f)) { openCase = c.id }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        InfoBanner("Công thức theo bộ chuẩn phổ biến của cộng đồng giải Rubik (CubeSkills, J Perm, SpeedSolving wiki); " +
            "mọi công thức đã được app kiểm tra tự động trên khối ảo.", Tone.INFO, Modifier.padding(top = 8.dp, bottom = 24.dp))
    }
    }
}

@Composable
private fun CaseCard(c: AlgCase, learnedNow: Boolean, solved: Int, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    XCard(modifier, onClick = onClick, padding = PaddingValues(10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            CaseDiagram(c, 104.dp, Modifier.align(Alignment.Center))
            if (learnedNow) Icon(Icons.Rounded.Star, contentDescription = "Đã thuộc", tint = Palette.Yellow,
                modifier = Modifier.align(Alignment.TopEnd).size(20.dp))
        }
        Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
        Text(c.display, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium)
        if (solved > 0) Text("Tự giải đúng $solved lần", style = MaterialTheme.typography.labelSmall, color = Xg.extra.success, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Các phím cần cho một công thức: 6 mặt + các nước rộng / lớp giữa có trong công thức. */
private fun keysFor(moves: Alg): List<List<String>> {
    val extra = LinkedHashSet<String>()
    for (m in moves) {
        val base = AlgTools.pretty(m.label, 3).trimEnd('\'', '2')
        if (base !in setOf("R", "L", "U", "D", "F", "B")) extra.add(base)
    }
    val rows = mutableListOf(
        listOf("R", "R'", "L", "L'", "U", "U'"),
        listOf("D", "D'", "F", "F'", "B", "B'"),
    )
    extra.toList().sortedBy { "rlufdbMES".indexOf(it.first()).let { i -> if (i < 0) 99 else i } }
        .flatMap { listOf(it, "$it'") }.chunked(6).forEach { rows.add(it) }
    return rows
}

/** Màn luyện một tình huống trên khối ảo, app tự theo dõi bạn đang ở nước thứ mấy của công thức. */
@Composable
fun CasePracticeScreen(app: AppState, case: AlgCase, onClose: () -> Unit, onOpen: (String) -> Unit) {
    val model = app.trainer
    val cs = MaterialTheme.colorScheme
    val set: CaseSet = remember(case.id) { CaseLibrary.setOf(case.id)!! }
    var randomAuf by remember { mutableStateOf(app.prefs.caseRandomAuf) }
    var attempt by remember { mutableIntStateOf(0) }
    var learned by remember(case.id) { mutableStateOf(app.prefs.caseLearned(case.id)) }
    var solvedCount by remember(case.id) { mutableIntStateOf(app.prefs.caseSolved(case.id)) }
    // Các tình huống tầng trên và F2L có thể xoay mặt trên ngẫu nhiên; tình huống người mới thì giữ đúng như hình
    val allowAuf = case.diagram !in setOf(Diagram.ISO_WHITE, Diagram.ISO_F2L, Diagram.ISO_FULL)
    // Xoay mặt trên ngẫu nhiên trước công thức (để luyện nhận dạng ở mọi góc)
    val pre: Alg = remember(case.id, attempt, randomAuf) {
        if (!randomAuf || !allowAuf) emptyList() else listOf(emptyList(), Notation.parse("U", 3), Notation.parse("U2", 3), Notation.parse("U'", 3))[Random.nextInt(4)]
    }
    val start: CubeState = remember(case.id, pre) { case.setup.apply(pre) }
    val plan: Alg = remember(case.id, pre) { pre.inverse() + case.moves }
    val expected: List<CubeState> = remember(case.id, pre) { plan.runningFold(start) { s, m -> s.apply(m) } }
    var cube by remember(case.id) { mutableStateOf(start) }
    var progress by remember(case.id) { mutableIntStateOf(0) }
    var offTrack by remember(case.id) { mutableStateOf(false) }
    var userMoves by remember(case.id) { mutableIntStateOf(0) }
    var assisted by remember(case.id) { mutableStateOf(false) }
    var demo by remember(case.id) { mutableStateOf(false) }
    var success by remember(case.id) { mutableStateOf<Boolean?>(null) }   // true = tự giải, false = có trợ giúp

    fun restart() {
        model.speed = 1f
        model.reset(start); cube = start; progress = 0; offTrack = false; userMoves = 0; assisted = false; demo = false; success = null
        model.hint = plan.getOrNull(0)
    }
    LaunchedEffect(case.id, pre) { restart() }

    DisposableEffect(model, case.id, pre) {
        val l = CubeModel.Listener { _, s, byUser ->
            cube = s
            if (byUser) userMoves++
            val idx = expected.indexOfLast { it == s }
            if (idx >= 0) { progress = idx; offTrack = false } else offTrack = true
            model.hint = if (!offTrack && success == null) plan.getOrNull(progress) else null
            if (success == null && !demo && (userMoves > 0 || assisted) && CaseCheck.reached(case.goal, s)) {
                val own = !assisted
                success = own
                model.hint = null
                if (own) { app.prefs.addCaseSolved(case.id); solvedCount = app.prefs.caseSolved(case.id) }
            }
        }
        model.listener = l
        onDispose { if (model.listener === l) model.listener = null; model.hint = null }
    }
    LaunchedEffect(demo, cube) {
        if (demo && cube.isSolved()) { delay(900); restart() }
    }

    fun assist(all: Boolean) {
        if (offTrack || success != null) return
        val next = progress + model.pending
        if (next >= plan.size) return
        assisted = true
        if (all) model.enqueue(plan.subList(next, plan.size)) else model.enqueue(plan[next])
    }

    fun go(delta: Int) {
        val list = set.cases
        val i = list.indexOfFirst { it.id == case.id }
        onOpen(list[(i + delta + list.size) % list.size].id)
    }

    val groupTitle = set.groups.firstOrNull { g -> g.cases.any { it.id == case.id } }?.title ?: ""
    Column(Modifier.fillMaxSize()) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = ScreenPadding - 12.dp, end = 6.dp, top = 6.dp)) {
        IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại thư viện") }
        Text("Thư viện · ${set.short}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = { learned = !learned; app.prefs.setCaseLearned(case.id, learned) }) {
            Icon(if (learned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (learned) "Bỏ đánh dấu đã thuộc" else "Đánh dấu đã thuộc", tint = if (learned) Palette.Yellow else cs.onSurfaceVariant)
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerLow).border(1.dp, Xg.extra.cardBorder, RoundedCornerShape(20.dp)).padding(6.dp)) {
                CaseDiagram(case, 92.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(groupTitle, style = MaterialTheme.typography.labelMedium, color = cs.primary, maxLines = 2)
                Text(case.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 2.dp))
                Text("${case.moves.size} nước" + if (solvedCount > 0) " · tự giải đúng $solvedCount lần" else "",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        val algIdx = progress - pre.size
        AlgKeys(case.display, Modifier.padding(top = 12.dp), small = true,
            highlightIndex = if (!offTrack && success == null && algIdx >= 0) algIdx else -1, done = algIdx.coerceAtLeast(0))
        case.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)) }
        if (case.rotated) Text("Cách viết phổ biến: ${case.original}. App đã đổi sang cách không cần xoay cả khối để bạn làm trên khối ảo.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))

        StageBox(Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatioSquare()) { CubeSurface(model, Modifier.fillMaxSize(), description = "Khối luyện tình huống") }

        // trạng thái
        when {
            success == true -> InfoBanner("Đúng rồi! Bạn đã tự giải tình huống này $solvedCount lần.", Tone.SUCCESS, Modifier.padding(top = 10.dp))
            success == false -> InfoBanner("Xong! Giờ hãy thử tự làm lại, không dùng trợ giúp.", Tone.SUCCESS, Modifier.padding(top = 10.dp))
            demo -> InfoBanner("Đang làm mẫu…", Tone.INFO, Modifier.padding(top = 10.dp))
            offTrack -> InfoBanner("Nước vừa rồi không theo công thức. Bấm Làm lại để thử từ đầu (hoặc tự xoay về).", Tone.WARN, Modifier.padding(top = 10.dp))
            else -> {
                val next = plan.getOrNull(progress)
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerLow)
                    .border(1.dp, Xg.extra.cardBorder, RoundedCornerShape(18.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (next != null) Box(Modifier.clearAndSetSemantics { contentDescription = "Nước tiếp theo: ${next.label}" }) {
                        KeyCap(AlgTools.pretty(next.label, 3), fontSize = 24.sp, highlighted = true, minWidth = 60.dp, height = 56.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (progress < pre.size) "Xoay mặt trên cho khớp hình" else "Nước ${progress - pre.size + 1}/${case.moves.size}",
                            style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        Text(next?.let { MoveText.describe(it.label) } ?: "", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
            BigButton("Làm 1 nước", { assist(false) }, Modifier.weight(1f), icon = Icons.Rounded.SkipNext, enabled = success == null && !offTrack && !demo, kind = BtnKind.TONAL)
            BigButton("Làm hết công thức", { assist(true) }, Modifier.weight(1f), icon = Icons.Rounded.Bolt, enabled = success == null && !offTrack && !demo, kind = BtnKind.TONAL)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            BigButton("Xem mẫu", { restart(); demo = true; model.speed = 0.8f; model.enqueue(plan) }, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, kind = BtnKind.OUTLINE)
            BigButton("Làm lại", { attempt++; restart() }, Modifier.weight(1f), icon = Icons.Rounded.Refresh, kind = BtnKind.OUTLINE)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            BigButton("Tình huống tiếp theo", { go(1) }, Modifier.weight(1.4f), icon = Icons.AutoMirrored.Rounded.ArrowForward)
            BigButton("Ngẫu nhiên", { onOpen(set.cases.filter { it.id != case.id }.random().id) }, Modifier.weight(1f), icon = Icons.Rounded.Shuffle, kind = BtnKind.OUTLINE)
        }
        if (allowAuf) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Xoay ngẫu nhiên mặt trên", style = MaterialTheme.typography.titleSmall)
                Text("Luyện nhận ra tình huống ở mọi góc: tự xoay U cho khớp hình rồi mới làm.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Switch(checked = randomAuf, onCheckedChange = { randomAuf = it; app.prefs.caseRandomAuf = it })
        }
        SectionLabel("Bàn phím")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            for (row in remember(case.id) { keysFor(case.moves) }) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                for (t in row) KeyCap(t, Modifier.weight(1f), fontSize = 16.sp, enabled = !demo, minWidth = 0.dp, height = 46.dp) {
                    model.enqueue(Notation.move(t, 3), byUser = true)
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Vuốt trên khối cũng được. Lớp giữa (M, E, S) vuốt ở hàng giữa; nước rộng như r = R cùng lớp giữa.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Start, modifier = Modifier.padding(bottom = 24.dp))
    }
    }
}
