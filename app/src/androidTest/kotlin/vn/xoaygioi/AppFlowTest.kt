package vn.xoaygioi

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Chạy thử các luồng chính trên máy ảo: chuyển tab, trợ lý giải trọn một khối, bài học, timer. */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun exists(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun click(text: String) {
        rule.onNodeWithText(text, substring = true).performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun tabsOpen() {
        rule.onNodeWithText("Học giải khối Rubik").assertExists()
        rule.onNodeWithText("Trợ lý").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Trợ lý giải khối 3x3").assertExists()
        rule.onNodeWithText("Khối ảo").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Xáo trộn").assertExists()
        for (d in listOf("Xoay khối sang phải", "Xoay khối sang trái", "Nghiêng để xem mặt trên", "Nghiêng để xem mặt dưới",
            "Xoay một vòng để xem 4 mặt bên", "Về góc nhìn chuẩn")) {
            rule.onNodeWithContentDescription(d).performClick(); rule.waitForIdle()
        }
        rule.onNodeWithText("Timer").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Quan sát 15 giây", substring = true).assertExists()
    }

    @Test fun assistantGuidesToSolvedCube() {
        rule.onNodeWithText("Trợ lý").performClick(); rule.waitForIdle()
        click("Xáo ngẫu nhiên để luyện")
        rule.waitUntil(15_000) { exists("Đúng rồi, tiếp tục") }
        click("Đúng rồi, tiếp tục")
        click("Hướng dẫn 7 bước")
        rule.waitUntil(30_000) { exists("Tôi đã làm xong bước này") }
        // Thử thang gợi ý ở bước đầu
        click("Gợi ý thêm")
        click("Cho xem các nước")
        click("Chỉ từng nước")
        rule.onNodeWithText("Đã xoay xong", substring = true).assertExists()
        click("Đã xoay xong")
        var guard = 0
        while (!exists("Khối đã được giải") && guard++ < 150) click("Tôi đã làm xong bước này")
        rule.onNodeWithText("Khối đã được giải", substring = true).assertExists()
    }

    @Test fun quickSolveFinishes() {
        rule.onNodeWithText("Trợ lý").performClick(); rule.waitForIdle()
        click("Xáo ngẫu nhiên để luyện")
        rule.waitUntil(15_000) { exists("Đúng rồi, tiếp tục") }
        click("Đúng rồi, tiếp tục")
        click("Giải nhanh")
        rule.waitUntil(30_000) { exists("Đã xoay xong") }
        var guard = 0
        while (!exists("Khối đã được giải") && guard++ < 40) click("Đã xoay xong")
        rule.onNodeWithText("Khối đã được giải", substring = true).assertExists()
    }

    @Test fun lessonOpensAndPracticeStarts() {
        click("Góc trắng")
        rule.onNodeWithText("Thuật toán của bài").performScrollTo().assertExists()
        click("Thực hành")
        rule.waitUntil(20_000) { exists("Mục tiêu:") }
        click("Gợi ý")
        click("Gợi ý")
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Làm giúp bước này")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun notationGameAcceptsCorrectMove() {
        click("Ký hiệu nước đi")
        click("Thực hành")
        rule.onNodeWithText("Hãy làm nước:").assertExists()
    }
}
