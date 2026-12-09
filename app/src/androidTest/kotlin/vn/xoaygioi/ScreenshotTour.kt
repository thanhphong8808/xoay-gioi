package vn.xoaygioi

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import vn.xoaygioi.cube.Penalty
import vn.xoaygioi.cube.Solve
import vn.xoaygioi.data.Prefs
import java.io.File
import java.io.FileOutputStream

/**
 * Chụp ảnh màn hình cho cẩm nang hướng dẫn (chạy riêng, không nằm trong bộ test thường).
 * Đi lần lượt các màn như một người mới dùng app, lưu PNG vào thư mục files/guide của app.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTour {

    @get:Rule val rule = createEmptyComposeRule()
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val dir = File(ctx.getExternalFilesDir(null), "guide").apply { mkdirs() }

    private fun exists(t: String) = rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(t: String) { rule.onNodeWithText(t, substring = true).performScrollTo().performClick(); rule.waitForIdle() }
    private fun clickExact(t: String) { rule.onNodeWithText(t).performScrollTo().performClick(); rule.waitForIdle() }
    private fun scrollTo(t: String) { rule.onNodeWithText(t, substring = true).performScrollTo(); rule.waitForIdle() }

    private fun snap(name: String, settle: Long = 1200) {
        rule.waitForIdle(); Thread.sleep(settle)
        val bmp = ins.uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shell(cmd: String) {
        ins.uiAutomation.executeShellCommand(cmd).use { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
        }
    }

    private fun open(screen: String, body: () -> Unit) {
        val intent = Intent(ctx, MainActivity::class.java).putExtra("screen", screen)
        ActivityScenario.launch<MainActivity>(intent).use { rule.waitForIdle(); Thread.sleep(600); body() }
    }

    /** Dữ liệu minh hoạ: đã học xong Cấp 0, vài lượt bấm giờ của người mới. */
    private fun seed() {
        val p = Prefs(ctx)
        listOf("l0-1", "l0-2", "l0-3").forEach { p.setLessonDone(it) }
        val times = listOf(214520L to Penalty.OK, 198300L to Penalty.OK, 205710L to Penalty.OK, 187090L to Penalty.PLUS2,
            192660L to Penalty.OK, 179840L to Penalty.OK, 221030L to Penalty.DNF, 171250L to Penalty.OK)
        p.saveSolves(3, times.mapIndexed { i, (t, pen) -> Solve(t, pen, "R U2 F' L D2", 1_765_000_000_000L + i * 600_000L) })
        p.setCaseLearned("pll-T", true)
        p.setCaseLearned("4-co-sune", true)
    }

    @Test fun tour() {
        seed()

        // Học
        open("learn") {
            snap("01_hoc")
            scrollTo("Cạnh tầng 2")
            snap("02_lo_trinh")
            click("Góc trắng")
            snap("03_bai_ly_thuyet")
            click("Thực hành")
            rule.waitUntil(30_000) { exists("Mục tiêu:") }
            click("Gợi ý"); click("Gợi ý")
            rule.waitUntil(10_000) { exists("Làm giúp bước này") }
            scrollTo("Tình huống khác")
            snap("04_bai_thuc_hanh")
        }
        open("learn") {
            click("Ký hiệu nước đi")
            click("Thực hành")
            rule.waitUntil(10_000) { exists("Hãy làm nước:") }
            scrollTo("Hãy làm nước:")
            snap("05_ky_hieu")
        }

        // Trợ lý
        open("assistant") {
            snap("06_tro_ly")
            click("Tô màu theo khối thật")
            snap("07_to_mau")
        }
        open("scan_demo") {
            Thread.sleep(2500)
            snap("08_quet_camera", 200)
            rule.waitUntil(90_000) { exists("Đúng rồi, tiếp tục") }
            snap("09_xac_nhan")
            click("Đúng rồi, tiếp tục")
            snap("10_chon_cach")
            click("Hướng dẫn 7 bước")
            rule.waitUntil(30_000) { exists("Tôi đã làm xong bước này") }
            snap("11_goi_y_muc_1")
            click("Gợi ý thêm"); click("Cho xem các nước"); click("Chỉ từng nước")
            scrollTo("Đã xoay xong")
            snap("12_chi_tung_nuoc")
        }

        // Khối ảo
        open("playground") {
            clickExact("Xáo trộn")
            snap("13_khoi_ao")
            clickExact("Nhờ giải")
            rule.waitUntil(30_000) { exists("Làm 1 nước") }
            click("Làm 1 nước")
            scrollTo("Giải hết cho tôi xem")
            snap("14_nho_giai", 1800)
        }
        open("fullscreen") { snap("15_toan_man_hinh", 2000) }

        // Thư viện tình huống
        open("library") {
            snap("16_thu_vien")
            scrollTo("Trắng nhìn ra trước")
            snap("17_thu_vien_nguoi_moi")
        }
        open("library_oll") { scrollTo("OLL 21"); snap("18_thu_vien_oll") }
        open("library_pll") { scrollTo("Z-perm"); snap("19_thu_vien_pll") }
        open("case") {
            rule.waitUntil(10_000) { exists("Làm 1 nước") }
            repeat(3) { clickExact("Làm 1 nước"); Thread.sleep(700) }
            rule.onNodeWithContentDescription("Hình tình huống", substring = true).performScrollTo()
            snap("20_luyen_tinh_huong")
        }
        open("case_f2l") { snap("21_luyen_f2l") }

        // Timer
        open("timer") {
            snap("22_timer")
            rule.onAllNodesWithText("DNF").onLast().performScrollTo()
            snap("23_timer_luot")
        }

        // Giao diện tối
        shell("cmd uimode night yes")
        Thread.sleep(1500)
        open("learn") { snap("24_toi_hoc") }
        open("case") { snap("25_toi_luyen") }
        shell("cmd uimode night no")
    }
}
