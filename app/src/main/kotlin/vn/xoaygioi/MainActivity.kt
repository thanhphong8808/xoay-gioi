package vn.xoaygioi

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.QuickSolver
import vn.xoaygioi.ui.AppColors
import vn.xoaygioi.ui.XoayGioiApp
import kotlin.concurrent.thread
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Tạo bảng tra solver sớm ở luồng nền (~200 ms)
        thread(name = "min2phase-init", isDaemon = true) { QuickSolver.init() }
        val screen = intent?.getStringExtra("screen")
        setContent {
            if (screen == "selftest") SelfTest() else XoayGioiApp(screen)
        }
    }
}

/** Tự kiểm tra solver ngay trên máy (chạy khi mở app với extra screen=selftest, dùng trong CI). */
@androidx.compose.runtime.Composable
private fun SelfTest() {
    var text by remember { mutableStateOf("Đang tự kiểm tra solver…") }
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.Default) {
            val rnd = Random(2026)
            var pass = 0; var fail = 0
            val t0 = System.currentTimeMillis()
            repeat(300) {
                val s = QuickSolver.randomState(rnd)
                val quick = QuickSolver.solve(s)
                val lbl = LblSolver.result(s, LblSolver.solve(s))
                if (quick != null && s.apply(quick).isSolved() && lbl.isSolved()) pass++ else fail++
            }
            "pass=$pass fail=$fail ms=${System.currentTimeMillis() - t0}"
        }
        Log.i("XG_SELFTEST", result)
        text = "Tự kiểm tra solver: $result"
    }
    MaterialTheme(colorScheme = AppColors) {
        Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(24.dp)) { Text(text) } }
    }
}
