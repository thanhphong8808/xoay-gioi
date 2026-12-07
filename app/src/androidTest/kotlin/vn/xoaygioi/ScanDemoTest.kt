package vn.xoaygioi

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Quét 6 mặt bằng ảnh giả lập (ánh sáng lệch, ám màu, nhiễu) qua đúng đường xử lý của camera thật:
 * lấy mẫu → nhận màu → tự chụp → ghép 54 ô → kiểm tra hợp lệ → trợ lý hướng dẫn đến khi giải xong.
 */
@RunWith(AndroidJUnit4::class)
class ScanDemoTest {

    @get:Rule val rule = createEmptyComposeRule()

    private fun exists(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(text: String) { rule.onNodeWithText(text, substring = true).performScrollTo().performClick(); rule.waitForIdle() }

    @Test fun scanDemoRecognizesAndSolves() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(ctx, MainActivity::class.java).putExtra("screen", "scan_demo")
        ActivityScenario.launch<MainActivity>(intent).use {
            rule.waitUntil(90_000) { exists("Đúng rồi, tiếp tục") }
            click("Đúng rồi, tiếp tục")
            click("Hướng dẫn 7 bước")
            rule.waitUntil(30_000) { exists("Tôi đã làm xong bước này") }
            var guard = 0
            while (!exists("Khối đã được giải") && guard++ < 150) click("Tôi đã làm xong bước này")
            rule.onNodeWithText("Khối đã được giải", substring = true).assertExists()
        }
    }
}
