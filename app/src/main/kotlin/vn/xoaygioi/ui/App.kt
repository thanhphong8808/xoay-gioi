package vn.xoaygioi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class Tab(val label: String, val icon: ImageVector, val iconOff: ImageVector) {
    LEARN("Học", Icons.Filled.School, Icons.Outlined.School),
    ASSISTANT("Trợ lý", Icons.Filled.Lightbulb, Icons.Outlined.Lightbulb),
    PLAYGROUND("Khối ảo", Icons.Filled.ViewInAr, Icons.Outlined.ViewInAr),
    TIMER("Timer", Icons.Filled.Timer, Icons.Outlined.Timer),
}

/** Màn gốc. [start] cho phép mở thẳng một màn (dùng khi chạy thử tự động trên máy ảo). */
@Composable
fun XoayGioiApp(start: String? = null) {
    val context = LocalContext.current
    val app = remember { AppState(context.applicationContext) }
    var tab by rememberSaveable {
        mutableStateOf(when {
            start == null -> Tab.LEARN
            start.startsWith("library") || start.startsWith("case") -> Tab.PLAYGROUND
            else -> when (start) {
            "assistant", "guide", "scan", "scan_demo" -> Tab.ASSISTANT
            "playground", "fullscreen", "solvehelp" -> Tab.PLAYGROUND
            "timer" -> Tab.TIMER
            else -> Tab.LEARN
        } })
    }
    val autostart = remember { mutableStateOf(start) }
    var fullscreen by rememberSaveable { mutableStateOf(start == "fullscreen") }
    XoayTheme {
        if (fullscreen) {
            FullscreenCube(app, autoScramble = autostart.value == "fullscreen", onExit = { fullscreen = false; autostart.value = null })
            return@XoayTheme
        }
        val cs = MaterialTheme.colorScheme
        val line = Xg.extra.cardBorder
        Scaffold(
            containerColor = cs.background,
            bottomBar = {
                NavigationBar(
                    containerColor = cs.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    modifier = Modifier.drawBehind { drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) },
                ) {
                    for (t in Tab.entries) {
                        val sel = tab == t
                        NavigationBarItem(
                            selected = sel,
                            onClick = { tab = t; autostart.value = null },
                            icon = { Icon(if (sel) t.icon else t.iconOff, contentDescription = null) },
                            label = { Text(t.label, fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = cs.onPrimaryContainer, selectedTextColor = cs.primary,
                                indicatorColor = cs.primaryContainer,
                                unselectedIconColor = cs.onSurfaceVariant, unselectedTextColor = cs.onSurfaceVariant,
                            ),
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tab) {
                    Tab.LEARN -> LearnScreen(app, autostart.value, onOpenLibrary = { app.openLibrary = true; tab = Tab.PLAYGROUND })
                    Tab.ASSISTANT -> AssistantScreen(app, autostart.value)
                    Tab.PLAYGROUND -> PlaygroundScreen(app, onFullscreen = { fullscreen = true }, start = autostart.value)
                    Tab.TIMER -> TimerScreen(app)
                }
            }
        }
    }
}

