package vn.xoaygioi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext

enum class Tab(val label: String, val icon: ImageVector) {
    LEARN("Học", Icons.Filled.School),
    ASSISTANT("Trợ lý", Icons.Filled.Lightbulb),
    PLAYGROUND("Khối ảo", Icons.Filled.ViewInAr),
    TIMER("Timer", Icons.Filled.Timer),
}

/** Màn gốc. [start] cho phép mở thẳng một màn (dùng khi chạy thử tự động trên máy ảo). */
@Composable
fun XoayGioiApp(start: String? = null) {
    val context = LocalContext.current
    val app = remember { AppState(context.applicationContext) }
    var tab by rememberSaveable {
        mutableStateOf(when (start) {
            "assistant", "guide", "scan", "scan_demo" -> Tab.ASSISTANT
            "playground", "fullscreen" -> Tab.PLAYGROUND
            "timer" -> Tab.TIMER
            else -> Tab.LEARN
        })
    }
    val autostart = remember { mutableStateOf(start) }
    var fullscreen by rememberSaveable { mutableStateOf(start == "fullscreen") }
    if (fullscreen) {
        FullscreenCube(app, autoScramble = autostart.value == "fullscreen", onExit = { fullscreen = false; autostart.value = null })
        return
    }
    MaterialTheme(colorScheme = AppColors) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    for (t in Tab.entries) NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t; autostart.value = null },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tab) {
                    Tab.LEARN -> LearnScreen(app, autostart.value)
                    Tab.ASSISTANT -> AssistantScreen(app, autostart.value)
                    Tab.PLAYGROUND -> PlaygroundScreen(app, onFullscreen = { fullscreen = true })
                    Tab.TIMER -> TimerScreen(app)
                }
            }
        }
    }
}
