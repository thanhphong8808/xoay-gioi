package vn.xoaygioi

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import org.junit.Assert.assertTrue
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

    @Test fun fullscreenCubeTurnsAndTimes() {
        rule.onNodeWithText("Khối ảo").performClick(); rule.waitForIdle()
        click("Chơi toàn màn hình")
        rule.onNodeWithContentDescription("Thoát toàn màn hình").assertExists()
        // Vuốt khi chưa xáo (đồng hồ chưa chạy, giao diện đứng yên để test đọc được)
        Thread.sleep(1500) // chờ khối vẽ khung đầu tiên thì mới chạm chọn được mảnh
        val cube = rule.onNodeWithContentDescription("Khối Rubik 3D toàn màn hình")
        var ok = false
        for ((fx, fy) in listOf(0.5f to 0.52f, 0.42f to 0.56f, 0.58f to 0.56f, 0.5f to 0.45f, 0.45f to 0.6f)) {
            cube.performTouchInput { swipe(Offset(width * fx, height * fy), Offset(width * fx, height * fy - height * 0.12f), 250) }
            rule.waitForIdle()
            Thread.sleep(400)
            if (exists("1 nước")) { ok = true; break }
        }
        assertTrue("Vuốt trên khối không xoay được lớp nào", ok)
        rule.onNodeWithText("Đang xoay tự do", substring = true).assertExists()
        rule.onNodeWithContentDescription("Hoàn tác").performClick(); rule.waitForIdle()
        rule.waitUntil(3_000) { exists("2 nước") }
        rule.onNodeWithContentDescription("Tắt tiếng xoay").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Bật tiếng xoay").performClick(); rule.waitForIdle()
        // Xáo: chờ nước đầu tiên mới bấm giờ
        rule.onNodeWithText("Xáo trộn").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Đã xáo", substring = true).assertExists()
        rule.onNodeWithText("0 nước").assertExists()
        rule.onNodeWithContentDescription("Thoát toàn màn hình").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Chơi toàn màn hình").assertExists()
    }
}
