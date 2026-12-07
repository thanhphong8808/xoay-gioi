package vn.xoaygioi.data

import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.solver.LblSolver
import vn.xoaygioi.solver.Stage

/** Loại làm nổi bật cho thẻ khái niệm. */
enum class Highlight { NONE, CENTERS, EDGES, CORNERS }

data class Card(val text: String, val highlight: Highlight = Highlight.NONE)

/** Kiểu thực hành của bài. */
enum class PracticeKind { NONE, NOTATION_GAME, STAGE }

data class Lesson(
    val id: String,
    val level: Int,
    val number: Int,
    val title: String,
    val goal: String,
    val cards: List<Card>,
    val algorithm: String? = null,
    val mistakes: List<String> = emptyList(),
    val practice: PracticeKind = PracticeKind.NONE,
    /** Với bài theo bước: bước bắt đầu thực hành (đã làm xong các bước trước) và điều kiện hoàn thành. */
    val startAfter: Stage? = null,
    val done: ((CubeState) -> Boolean)? = null,
    /** Thuật toán minh hoạ khi bấm "Xem mẫu" (từ khối đã giải). */
    val demo: String? = null,
)

data class Level(val number: Int, val title: String, val subtitle: String, val lessons: List<Lesson>)

/** Nội dung lộ trình 3x3 (Cấp 0 và Cấp 1). Các cấp sau được thêm ở giai đoạn tiếp theo. */
object Lessons {

    val level0 = Level(0, "Cấp 0 · Làm quen", "Cấu tạo khối, ký hiệu, động tác mồi", listOf(
        Lesson("l0-1", 0, 1, "Cấu tạo khối Rubik", "Biết tâm, cạnh, góc và các cặp màu đối diện.", listOf(
            Card("Khối 3x3 có 6 mặt, mỗi mặt 9 ô màu. Bấm các mũi tên dưới khối để xoay xem đủ 4 mặt bên, mặt trên và mặt dưới."),
            Card("Ô ở giữa mỗi mặt là TÂM. Tâm không bao giờ đổi chỗ, nên tâm cho biết mặt đó sẽ có màu gì.", Highlight.CENTERS),
            Card("Mảnh CẠNH có 2 màu. Khối có 12 cạnh.", Highlight.EDGES),
            Card("Mảnh GÓC có 3 màu. Khối có 8 góc.", Highlight.CORNERS),
            Card("Màu đối diện nhau: trắng đối vàng, xanh lá đối xanh dương, đỏ đối cam. Trong app, ta luôn cầm tâm trắng ở dưới, tâm xanh lá hướng về mình."),
        )),
        Lesson("l0-2", 0, 2, "Ký hiệu nước đi", "Đọc được R, L, U, D, F, B và dấu ', 2.", listOf(
            Card("Mỗi chữ là một mặt: R = phải, L = trái, U = trên, D = dưới, F = trước, B = sau."),
            Card("Chữ đứng một mình: xoay mặt đó một phần tư vòng theo chiều kim đồng hồ khi nhìn thẳng vào mặt đó."),
            Card("Có dấu phẩy (R'): xoay ngược chiều kim đồng hồ. Có số 2 (R2): xoay nửa vòng."),
            Card("Mẹo nhớ: R đẩy mặt phải lên trên, U gạt mặt trên sang trái, F xoay mặt trước như kim đồng hồ."),
        ), practice = PracticeKind.NOTATION_GAME, demo = "R R' U U' F F' L L' D D' B B'"),
        Lesson("l0-3", 0, 3, "Động tác mồi R U R' U'", "Làm trơn tru chuỗi 4 nước dùng nhiều nhất.", listOf(
            Card("R U R' U' là chuỗi 4 nước. Bạn sẽ dùng nó ở bước góc trắng và nhiều bước khác."),
            Card("Thử làm R U R' U' sáu lần liền: khối sẽ tự trở về như cũ. Bấm Xem mẫu để thấy."),
            Card("Cầm khối bằng hai tay, ngón cái ở mặt trước. Tay phải lo R và R', ngón trỏ phải gạt U, ngón trỏ trái gạt U'."),
        ), algorithm = "R U R' U'", demo = "(R U R' U')6"),
    ))

    val level1 = Level(1, "Cấp 1 · Giải theo tầng", "7 bước giải trọn khối 3x3", listOf(
        Lesson("l1-1", 1, 1, "Bông hoa và thập tự trắng", "Làm dấu cộng trắng ở mặt dưới, mỗi cạnh khớp màu tâm bên cạnh.", listOf(
            Card("Bước A – bông hoa: đưa 4 cạnh có màu trắng lên quanh tâm vàng, ô trắng hướng lên. Không cần thuật toán, chỉ cần xoay thử."),
            Card("Bước B – hạ cánh: xoay mặt trên cho đến khi màu bên của một cánh trùng với tâm bên dưới nó, rồi xoay mặt đó 2 lần (ví dụ F2). Cạnh sẽ xuống đáy đúng chỗ.", Highlight.EDGES),
            Card("Làm cho cả 4 cánh. Lật khối lên xem: mặt dưới có dấu cộng trắng, mỗi cạnh khớp màu tâm hai bên."),
        ), mistakes = listOf(
            "Dấu cộng trắng có nhưng màu bên không khớp tâm: phải khớp cả màu bên, không chỉ màu trắng.",
            "Cánh hoa bị ô trắng quay ra ngoài: đưa nó xuống rồi lên lại theo hướng khác.",
        ), practice = PracticeKind.STAGE, startAfter = Stage.HOLD, done = { LblSolver.crossDone(it) }),
        Lesson("l1-2", 1, 2, "Góc trắng", "Hoàn thành tầng 1: mặt trắng và một hàng quanh nó.", listOf(
            Card("Tìm một góc có màu trắng ở tầng trên. Xoay mặt trên để góc nằm ngay trên ô đích của nó (giữa hai tâm cùng màu với góc).", Highlight.CORNERS),
            Card("Cầm khối sao cho ô đích nằm ở góc trước-phải-dưới. Lặp R U R' U' cho đến khi góc vào đúng chỗ, ô trắng nằm dưới (1, 3 hoặc 5 lần)."),
            Card("Góc trắng nằm sai ở tầng dưới? Đưa nó về trước-phải, làm R U R' U' một lần để kéo lên, rồi làm lại như trên."),
        ), algorithm = "R U R' U'", mistakes = listOf(
            "Xoay cả khối giữa chừng khi đang lặp R U R' U': phải giữ nguyên cách cầm đến khi góc vào chỗ.",
            "Góc vào đúng chỗ nhưng bị xoay: cứ lặp tiếp R U R' U', góc sẽ tự đúng.",
        ), practice = PracticeKind.STAGE, startAfter = Stage.CROSS, done = { LblSolver.firstLayerDone(it) }),
        Lesson("l1-3", 1, 3, "Cạnh tầng 2", "Hoàn thành 2 tầng dưới.", listOf(
            Card("Lật khối lên: tầng trắng vẫn ở dưới. Tìm một cạnh ở tầng trên KHÔNG có màu vàng.", Highlight.EDGES),
            Card("Xoay mặt trên để ô bên của cạnh trùng màu tâm phía dưới, tạo thành chữ T. Nhìn màu ô trên cùng của cạnh."),
            Card("Ô trên trùng tâm bên phải: U R U' R' U' F' U F. Trùng tâm bên trái: U' L' U L U F U' F'."),
            Card("Không còn cạnh nào ở trên mà tầng 2 vẫn sai? Làm thuật toán sang phải một lần để đẩy cạnh sai lên."),
        ), algorithm = "U R U' R' U' F' U F", mistakes = listOf(
            "Chọn nhầm cạnh có màu vàng: cạnh đó thuộc tầng trên, để sau.",
            "Cạnh vào đúng chỗ nhưng bị ngược màu: đẩy nó lên rồi đưa vào lại.",
        ), practice = PracticeKind.STAGE, startAfter = Stage.WHITE_CORNERS, done = { LblSolver.twoLayersDone(it) }),
        Lesson("l1-4", 1, 4, "Thập tự vàng", "Mặt trên có dấu cộng vàng.", listOf(
            Card("Nhìn mặt trên: chỉ có chấm vàng ở giữa, hình chữ L, đường thẳng, hoặc đã là dấu cộng."),
            Card("Chữ L: xoay mặt trên để chữ L nằm ở góc trái-sau. Đường thẳng: để nằm ngang. Rồi làm F R U R' U' F'."),
            Card("Chấm vàng: làm F R U R' U' F' một lần sẽ ra chữ L, rồi làm tiếp như trên."),
        ), algorithm = "F R U R' U' F'", practice = PracticeKind.STAGE, startAfter = Stage.MIDDLE_EDGES, done = { LblSolver.yellowCrossDone(it) }),
        Lesson("l1-5", 1, 5, "Khớp cạnh vàng", "4 cạnh vàng khớp màu với tâm bên cạnh.", listOf(
            Card("Xoay mặt trên đến khi có nhiều cạnh khớp màu tâm bên nhất (thường là 2)."),
            Card("Hai cạnh khớp nằm cạnh nhau: cầm để chúng ở phía sau và bên phải, làm R U R' U R U2 R', rồi xoay mặt trên để căn."),
            Card("Hai cạnh khớp nằm đối diện: làm thuật toán một lần từ hướng bất kỳ, rồi làm lại như trên."),
        ), algorithm = "R U R' U R U2 R'", practice = PracticeKind.STAGE, startAfter = Stage.YELLOW_CROSS, done = { LblSolver.yellowEdgesDone(it) }),
        Lesson("l1-6", 1, 6, "Đặt góc vàng đúng chỗ", "Mỗi góc vàng nằm đúng vị trí (chưa cần xoay đúng).", listOf(
            Card("Một góc đúng chỗ khi 3 màu của nó trùng 3 tâm xung quanh, dù đang bị xoay lệch.", Highlight.CORNERS),
            Card("Tìm một góc đã đúng chỗ, cầm để nó ở trước-phải-trên, làm U R U' L' U R' U' L. Làm lại nếu cần."),
            Card("Chưa có góc nào đúng chỗ: làm thuật toán một lần từ hướng bất kỳ, sẽ có một góc đúng."),
        ), algorithm = "U R U' L' U R' U' L", practice = PracticeKind.STAGE, startAfter = Stage.YELLOW_EDGES, done = { LblSolver.cornersPositioned(it) }),
        Lesson("l1-7", 1, 7, "Xoay góc vàng", "Giải xong khối!", listOf(
            Card("Cầm một góc chưa đúng ở trước-phải-trên. Lặp R' D' R D cho đến khi ô vàng của góc hướng lên (2 hoặc 4 lần)."),
            Card("Chỉ xoay mặt trên (U) để đưa góc tiếp theo vào vị trí trước-phải-trên, rồi lặp lại. Tuyệt đối không xoay cả khối."),
            Card("Tầng dưới sẽ tạm rối, đừng lo: làm hết các góc thì tầng dưới tự về như cũ. Cuối cùng xoay mặt trên để căn."),
        ), algorithm = "R' D' R D", mistakes = listOf(
            "Xoay cả khối giữa chừng: tầng dưới sẽ không tự về được. Hãy luôn giữ nguyên cách cầm.",
            "Bỏ dở khi tầng dưới rối: cứ làm tiếp cho đủ các góc.",
        ), practice = PracticeKind.STAGE, startAfter = Stage.YELLOW_CORNERS_POSITION, done = { it.isSolved() }),
    ))

    val levels = listOf(level0, level1)
    val all = levels.flatMap { it.lessons }
    fun byId(id: String) = all.firstOrNull { it.id == id }
}
