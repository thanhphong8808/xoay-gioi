package vn.xoaygioi.solver.cases

import vn.xoaygioi.cube.Alg
import vn.xoaygioi.cube.AlgTools
import vn.xoaygioi.cube.CubeState
import vn.xoaygioi.cube.Notation
import vn.xoaygioi.cube.inverse

/** Cách vẽ hình minh hoạ của tình huống. */
enum class Diagram {
    /** Nhìn từ trên, chỉ phân biệt ô vàng / không vàng (OLL). */
    TOP_ORIENT,
    /** Như trên nhưng chỉ xét 4 cạnh (bước thập tự vàng). */
    TOP_EDGES,
    /** Nhìn từ trên, đủ màu, có mũi tên chỉ mảnh đi đâu (PLL). */
    TOP_PERM,
    /** Nhìn từ trên, chỉ tô màu và mũi tên cho 4 góc (bước đổi góc). */
    TOP_CORNERS,
    /** Nhìn từ trên, chỉ tô màu và mũi tên cho 4 cạnh. */
    TOP_EDGE_PERM,
    /** Hình khối 3 mặt, chỉ tô cặp góc–cạnh của khe trước-phải (F2L). */
    ISO_PAIR,
    /** Hình khối 3 mặt đủ màu. */
    ISO_FULL,
    /** Hình khối 3 mặt, chỉ tô các mảnh có màu trắng (tầng 1). */
    ISO_WHITE,
    /** Hình khối 3 mặt, chỉ tô các mảnh không có màu vàng (2 tầng dưới). */
    ISO_F2L,
}

/**
 * Một tình huống và công thức giải. [alg] là cách viết hiển thị (giữ ngoặc nhóm động tác).
 * Tình huống được dựng bằng cách làm ngược công thức trên khối đã giải, nên hình và công thức luôn khớp nhau.
 */
class AlgCase(
    val id: String,
    val name: String,
    alg: String,
    val goal: Goal,
    val diagram: Diagram,
    val nick: String? = null,
    val note: String? = null,
) {
    /** Công thức gốc (có thể chứa xoay cả khối x/y/z). */
    val original: String = alg
    /** Các nước để làm trên khối ảo (đã bỏ xoay cả khối). */
    val moves: Alg = Notation.parse(alg, 3).let { if (AlgTools.hasRotation(it, 3)) AlgTools.stripRotations(it, 3) else it }
    /** Cách viết hiển thị khớp 1–1 với [moves]. */
    val display: String = if (AlgTools.hasRotation(Notation.parse(alg, 3), 3)) AlgTools.prettyText(moves, 3) else alg
    val rotated: Boolean get() = display != original
    /** Trạng thái tình huống (khối cầm chuẩn). */
    val setup: CubeState by lazy { CubeState.solved(3).apply(moves.inverse()) }
    val title: String get() = if (nick != null) "$name · $nick" else name
}

class CaseGroup(val title: String, val hint: String, val cases: List<AlgCase>)

class CaseSet(
    val id: String,
    val title: String,
    val short: String,
    val level: String,
    val intro: String,
    val groups: List<CaseGroup>,
) {
    val cases: List<AlgCase> get() = groups.flatMap { it.cases }
}

/**
 * Thư viện tình huống 3x3: các bước giải theo tầng, 4-Look Last Layer, F2L (41), OLL (57), PLL (21).
 * Công thức là bộ chuẩn phổ biến trong cộng đồng (CubeSkills, J Perm, SpeedSolving wiki); mọi công thức
 * được kiểm chứng tự động bằng mô hình khối của app (xem CaseLibraryTest).
 */
object CaseLibrary {

    // ------------------------------------------------------------------ Người mới (theo bài học)

    private val beginner = CaseSet(
        "beginner", "Người mới · 7 bước", "Người mới", "Cơ bản",
        "Các tình huống hay gặp khi giải theo tầng, đúng như trong bài học. Mỗi tình huống có hình minh hoạ và công thức; " +
            "bấm vào để luyện trên khối ảo cho tới khi làm không cần nhìn.",
        listOf(
            CaseGroup("Góc trắng (bài 1.2)", "Đặt góc ngay trên ô đích (trước-phải), lặp R U R' U' 1, 3 hoặc 5 lần tuỳ ô trắng hướng về đâu.", listOf(
                AlgCase("b-c1", "Trắng nhìn sang phải", "(R U R' U')", Goal.FIRST_LAYER, Diagram.ISO_WHITE),
                AlgCase("b-c3", "Trắng hướng lên trên", "(R U R' U') (R U R' U') (R U R' U')", Goal.FIRST_LAYER, Diagram.ISO_WHITE,
                    note = "Cách ngắn hơn khi đã quen: R U2 R' U' R U R'"),
                AlgCase("b-c5", "Trắng nhìn ra trước", "(R U R' U') (R U R' U') (R U R' U') (R U R' U') (R U R' U')", Goal.FIRST_LAYER, Diagram.ISO_WHITE,
                    note = "Làm 5 lần R U R' U' cũng chính là U R U' R' (chỉ 4 nước)."),
            )),
            CaseGroup("Cạnh tầng 2 (bài 1.3)", "Xoay mặt trên để cạnh tạo chữ T với tâm bên dưới, nhìn ô trên của cạnh trùng tâm bên nào thì đưa sang bên đó.", listOf(
                AlgCase("b-e-r", "Cạnh đi sang phải", "U R U' R' U' F' U F", Goal.F2L, Diagram.ISO_F2L),
                AlgCase("b-e-l", "Cạnh đi sang trái", "U' L' U L U F U' F'", Goal.F2L, Diagram.ISO_F2L),
            )),
            CaseGroup("Thập tự vàng (bài 1.4)", "Đường thẳng để nằm ngang; chữ L để ở góc trái-sau.", listOf(
                AlgCase("b-x-line", "Đường thẳng", "F (R U R' U') F'", Goal.TOP_CROSS, Diagram.TOP_EDGES),
                AlgCase("b-x-l", "Chữ L", "F (R U R' U') F' F (R U R' U') F'", Goal.TOP_CROSS, Diagram.TOP_EDGES,
                    note = "Làm công thức lần đầu ra đường thẳng nằm ngang, làm lần nữa ra thập tự. Cách nhanh hơn (học ở 4LLL): f R U R' U' f'"),
            )),
            CaseGroup("Khớp cạnh vàng (bài 1.5)", "Hai cạnh đã khớp để ở phía sau và bên phải.", listOf(
                AlgCase("b-ye", "Đổi hai cạnh trước–trái", "(R U R' U R U2 R') U", Goal.YELLOW_EDGES, Diagram.TOP_EDGE_PERM),
            )),
            CaseGroup("Đặt góc vàng đúng chỗ (bài 1.6)", "Góc đã đúng chỗ để ở trước-phải-trên, 3 góc còn lại xoay vòng.", listOf(
                AlgCase("b-cp", "Xoay vòng 3 góc", "U R U' L' U R' U' L", Goal.CORNERS_POSITIONED, Diagram.TOP_CORNERS),
            )),
            CaseGroup("Xoay góc vàng (bài 1.7)", "Góc cần xoay để ở trước-phải-trên. Chỉ xoay mặt trên (U) để đổi góc, không xoay cả khối.", listOf(
                AlgCase("b-co", "Hai góc xoay ngược chiều nhau",
                    "(R' D' R D) (R' D' R D) U (R' D' R D) (R' D' R D) (R' D' R D) (R' D' R D) U'", Goal.SOLVED, Diagram.TOP_ORIENT),
            )),
        ),
    )

    // ------------------------------------------------------------------ 4-Look Last Layer

    private val fourLook = CaseSet(
        "4lll", "4-Look tầng cuối", "4LLL", "Trung bình",
        "Giải tầng cuối trong 4 lần nhìn với 16 công thức: 3 làm thập tự vàng, 7 làm vàng cả mặt, 2 đổi góc, 4 đổi cạnh. " +
            "Nhanh hơn cách 7 bước nhiều và là bước đệm trước khi học OLL/PLL đầy đủ.",
        listOf(
            CaseGroup("1. Thập tự vàng (định hướng cạnh)", "Không quan tâm góc. Chữ L để ở góc trái-sau, đường thẳng nằm ngang.", listOf(
                AlgCase("4-eo-dot", "Chấm", "F (R U R' U') F' f (R U R' U') f'", Goal.TOP_CROSS, Diagram.TOP_EDGES),
                AlgCase("4-eo-l", "Chữ L", "f (R U R' U') f'", Goal.TOP_CROSS, Diagram.TOP_EDGES),
                AlgCase("4-eo-line", "Đường thẳng", "F (R U R' U') F'", Goal.TOP_CROSS, Diagram.TOP_EDGES),
            )),
            CaseGroup("2. Vàng cả mặt (định hướng góc)", "Đã có thập tự vàng. Đếm số góc vàng trên mặt và nhìn ô vàng ở mặt bên.", listOf(
                AlgCase("4-co-sune", "Sune", "(R U R' U) (R U2 R')", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-anti", "Antisune", "R U2 (R' U' R U') R'", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-h", "H", "(R U R' U) (R U' R' U) (R U2 R')", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-pi", "Pi", "R U2 (R2' U') (R2 U') (R2' U') U' R", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-u", "Đèn pha (U)", "R2 D (R' U2 R) D' (R' U2 R')", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-t", "Chữ T", "(r U R' U') (r' F R F')", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
                AlgCase("4-co-l", "Nơ (L)", "(F' r U R') (U' r' F R)", Goal.TOP_ORIENTED, Diagram.TOP_ORIENT),
            )),
            CaseGroup("3. Đổi chỗ góc", "Mặt trên đã vàng. Tìm bên có 2 góc cùng màu (\"đèn pha\").", listOf(
                AlgCase("4-cp-adj", "Có đèn pha (đổi 2 góc kề)", "(R U R' U') (R' F R2) (U' R' U') (R U R' F')", Goal.CORNERS_PERMUTED, Diagram.TOP_CORNERS,
                    note = "Đây là T-perm. Để đèn pha ở bên trái."),
                AlgCase("4-cp-diag", "Không có đèn pha (đổi 2 góc chéo)", "F R (U' R' U') (R U R' F') (R U R' U') (R' F R F')", Goal.CORNERS_PERMUTED, Diagram.TOP_CORNERS,
                    note = "Đây là Y-perm."),
            )),
            CaseGroup("4. Đổi chỗ cạnh", "Góc đã đúng hết. Nếu có một bên đã xong, để bên đó ở phía sau.", listOf(
                AlgCase("4-ep-ua", "Ua", "(M2 U M) U2 (M' U M2)", Goal.SOLVED, Diagram.TOP_PERM),
                AlgCase("4-ep-ub", "Ub", "(M2 U' M) U2 (M' U' M2)", Goal.SOLVED, Diagram.TOP_PERM),
                AlgCase("4-ep-h", "H", "(M2 U' M2) U2 (M2 U' M2)", Goal.SOLVED, Diagram.TOP_PERM),
                AlgCase("4-ep-z", "Z", "(M2 U) (M2 U) (M' U2) M2 (U2 M')", Goal.SOLVED, Diagram.TOP_PERM),
            )),
        ),
    )

    // ------------------------------------------------------------------ F2L 41

    private val f2lAlgs = listOf(
        "U R U' R'", "F R' F' R", "F' U' F", "R U R'", "U' R U R' U2 R U' R'", "U' r U' R' U R U r'", "U' R U2 R' U' R U2 R'",
        "r' U2 R2 U R2 U r", "U' R U' R' U F' U' F", "U' R U R' U R U R'", "U' R U2 R' U F' U' F", "R U' R' U R U' R' U2 R U' R'",
        "U F' U F U' F' U' F", "U' R U' R' U R U R'", "M U r U' r' U' M'", "R U' R' U2 F' U' F", "R U2 R' U' R U R'",
        "F' U2 F U F' U' F", "U R U2 R' U R U' R'", "U' F' U2 F U' F' U F", "U2 R U R' U R U' R'", "r U' r' U2 r U r'",
        "U R U' R' U' R U' R' U R U' R'", "F U R U' R' F' R U' R'", "U' R' F R F' R U R'", "U R U' R' F R' F' R",
        "R U' R' U R U' R'", "R U R' U' F R' F' R", "R' F R F' U R U' R'", "R U R' U' R U R'", "U' R' F R F' R U' R'",
        "U R U' R' U R U' R' U R U' R'", "U' R U' R' U2 R U' R'", "U R U R' U2 R U R'", "U' R U R' U F' U' F",
        "U F' U' F U' R U R'", "R2 U2 F R2 F' U2 R' U R'", "R U' R' U R U2 R' U R U' R'", "R U' R' U' R U R' U2 R U' R'",
        "r U' r' U2 r U r' R U R'", "R U' R' r U' r' U2 r U r'",
    )

    private val f2l: CaseSet = run {
        val all = f2lAlgs.mapIndexed { i, a -> AlgCase("f2l-${i + 1}", "F2L ${i + 1}", a, Goal.F2L, Diagram.ISO_PAIR) }
        val byGroup = all.groupBy { CaseCheck.f2lGroup(it.setup, it.moves.size) }
        CaseSet(
            "f2l", "F2L · 2 tầng đầu", "F2L", "Nâng cao",
            "Ghép góc trắng với cạnh cùng màu thành một cặp rồi đưa vào khe trước-phải, làm 4 lần là xong 2 tầng. " +
                "Có 41 tình huống, chia theo vị trí góc và cạnh. Nên hiểu cách ghép thay vì học thuộc lòng.",
            CaseCheck.F2lGroup.entries.mapNotNull { g ->
                byGroup[g]?.let { list -> CaseGroup(g.title, g.hint, list.sortedBy { it.moves.size }) }
            },
        )
    }

    // ------------------------------------------------------------------ OLL 57

    private val ollAlgs = mapOf(
        1 to "(R U2 R') (R' F R F') U2 (R' F R F')", 2 to "F (R U R' U') F' f (R U R' U') f'",
        3 to "f (R U R' U') f' U' F (R U R' U') F'", 4 to "f (R U R' U') f' U F (R U R' U') F'",
        5 to "r' U2 (R U R' U) r", 6 to "r U2 (R' U' R U') r'", 7 to "r (U R' U R) U2 r'", 8 to "r' (U' R U' R') U2 r",
        9 to "(R U R' U') (R' F R) (R U R' U') F'", 10 to "(R U R' U) (R' F R F') (R U2 R')",
        11 to "M (R U R' U R U2 R') U M'", 12 to "M' (R' U' R U' R' U2 R) U' M",
        13 to "(r U' r') U' (r U r') (F' U F)", 14 to "R' F (R U R') F' R (F U' F')",
        15 to "(r' U' r) (R' U' R U) (r' U r)", 16 to "(r U r') (R U R' U') (r U' r')",
        17 to "(R U R' U) (R' F R F') U2 (R' F R F')", 18 to "(R U2 R') (R' F R F') U2 M' (U R U' r')",
        19 to "M U (R U R' U') M' (R' F R F')", 20 to "(r U R' U') M2 (U R U' R') U' M'",
        21 to "(R U R' U) (R U' R' U) (R U2 R')", 22 to "R U2 (R2' U') (R2 U') (R2' U') U' R",
        23 to "R2 D (R' U2 R) D' (R' U2 R')", 24 to "(r U R' U') (r' F R F')", 25 to "(F' r U R') (U' r' F R)",
        26 to "R U2 (R' U' R U') R'", 27 to "(R U R' U) (R U2 R')", 28 to "(r U R' U') M (U R U' R')",
        29 to "(R U R') U' (R U' R') (F' U' F) (R U R')", 30 to "F U (R U2 R') U' (R U2 R') U' F'",
        31 to "(R' U' F) (U R U' R') F' R", 32 to "S (R U R' U') (R' F R f')", 33 to "(R U R' U') (R' F R F')",
        34 to "R U R2 U' R' F (R U R U') F'", 35 to "(R U2 R') (R' F R F') (R U2 R')",
        36 to "(L' U' L U') (L' U L U) (L F' L' F)", 37 to "F R (U' R' U') (R U R') F'",
        38 to "(R U R' U) (R U' R' U') (R' F R F')", 39 to "L F' (L' U' L U) F U' L'", 40 to "R' F (R U R' U') F' U R",
        41 to "(R U R' U) (R U2 R') F (R U R' U') F'", 42 to "(R' U' R U') (R' U2 R) F (R U R' U') F'",
        43 to "R' U' (F' U F) R", 44 to "f (R U R' U') f'", 45 to "F (R U R' U') F'", 46 to "R' U' (R' F R F') U R",
        47 to "F' (L' U' L U) (L' U' L U) F", 48 to "F (R U R' U') (R U R' U') F'",
        49 to "r U' (r2 U) (r2 U) (r2) U' r", 50 to "r' U (r2 U') (r2 U') (r2) U r'",
        51 to "f (R U R' U') (R U R' U') f'", 52 to "R' (F' U' F U') (R U R' U) R",
        53 to "(r' U' R U') (R' U R U') (R' U2 r)", 54 to "(r U R' U) (R U' R' U) (R U2 r')",
        55 to "R U2 R2 (U' R U' R') U2 (F R F')", 56 to "(r U r') (U R U' R') (U R U' R') (r U' r')",
        57 to "(R U R' U') M' (U R U' r')",
    )

    private val ollNick = mapOf(21 to "H", 22 to "Pi", 23 to "Đèn pha", 24 to "Tắc kè", 25 to "Nơ", 26 to "Antisune", 27 to "Sune",
        45 to "T", 33 to "Dây giày", 44 to "P", 43 to "P ngược", 57 to "H giữa", 28 to "Mũi tên")

    /** Nhóm OLL theo hình dạng (chuẩn của cộng đồng). */
    private val ollGroups = listOf(
        Triple("Thập tự vàng sẵn (cạnh đã vàng)", "4 cạnh đã vàng, chỉ còn xoay góc. Chính là 7 công thức của 4LLL.", listOf(27, 26, 21, 22, 23, 24, 25)),
        Triple("Chấm (không cạnh nào vàng)", "Chỉ tâm vàng; khó nhất, thường để học sau cùng.", listOf(1, 2, 3, 4, 17, 18, 19, 20)),
        Triple("Góc đã vàng hết", "4 góc vàng, chỉ 2 cạnh chưa.", listOf(28, 57)),
        Triple("Chữ T", "Đường thẳng vàng cùng 2 góc một bên.", listOf(33, 45)),
        Triple("Chữ P", "Hình vuông 2x2 vàng thêm một cạnh.", listOf(31, 32, 43, 44)),
        Triple("Chữ C", "Hình chữ C (hoặc U) vàng.", listOf(34, 46)),
        Triple("Hình vuông", "Một khối 2x2 vàng ở góc.", listOf(5, 6)),
        Triple("Tia chớp nhỏ", "Hình tia chớp dài 3 ô.", listOf(7, 8, 11, 12)),
        Triple("Tia chớp lớn", "Đường thẳng vàng kèm 2 góc chéo nhau.", listOf(39, 40)),
        Triple("Con cá", "Hình con cá: một góc vàng nằm chéo với chữ L.", listOf(9, 10, 35, 37)),
        Triple("Nước mã", "Đường thẳng cạnh vàng kèm một góc vàng.", listOf(13, 14, 15, 16)),
        Triple("Chữ W", "Hình bậc thang chữ W.", listOf(36, 38)),
        Triple("Chữ L nhỏ", "Chữ L cạnh vàng, không góc nào vàng.", listOf(47, 48, 49, 50, 53, 54)),
        Triple("Đường thẳng (I)", "Đường thẳng cạnh vàng, không góc nào vàng.", listOf(51, 52, 55, 56)),
        Triple("Khó nhớ (Awkward)", "Chữ L cạnh vàng kèm 2 góc vàng nằm lệch.", listOf(29, 30, 41, 42)),
    )

    private val oll = CaseSet(
        "oll", "OLL · vàng cả mặt", "OLL", "Nâng cao",
        "Làm vàng cả mặt trên chỉ trong một lần. Có 57 tình huống, chia theo hình dạng các ô vàng. " +
            "Hình vẽ nhìn từ trên xuống: ô vàng là ô cần thấy, vạch vàng ở mép là ô vàng nằm ở mặt bên.",
        ollGroups.map { (title, hint, nums) ->
            CaseGroup(title, hint, nums.map { AlgCase("oll-$it", "OLL $it", ollAlgs.getValue(it), Goal.TOP_ORIENTED, Diagram.TOP_ORIENT, ollNick[it]) })
        },
    )

    // ------------------------------------------------------------------ PLL 21

    private val pllAlgs = linkedMapOf(
        "Ua" to "(M2 U M) U2 (M' U M2)", "Ub" to "(M2 U' M) U2 (M' U' M2)", "H" to "(M2 U' M2) U2 (M2 U' M2)",
        "Z" to "(M2 U) (M2 U) (M' U2) M2 (U2 M')",
        "Aa" to "x (R' U R') D2 (R U' R') D2 R2 x'", "Ab" to "x R2 D2 (R U R') D2 (R U' R) x'",
        "E" to "x' (R U' R' D) (R U R' D') (R U R' D) (R U' R' D') x",
        "T" to "(R U R' U') (R' F R2) (U' R' U') (R U R' F')", "F" to "(R' U' F') (R U R' U') R' F R2 (U' R' U') (R U R' U) R",
        "Ja" to "(R' U L') U2 (R U' R') U2 R L", "Jb" to "(R U R' F') (R U R' U') R' F R2 U' R'",
        "Ra" to "(R U' R' U') (R U R D) (R' U' R D') (R' U2 R')", "Rb" to "R2 F R (U R U' R') F' R U2 (R' U2 R)",
        "Ga" to "R2 (U R' U R' U' R U') R2 D (U' R' U R) D'", "Gb" to "(R' U' R U) D' R2 (U R' U R U' R U') R2 D",
        "Gc" to "R2 (U' R U' R U R' U) R2 D' (U R U' R') D", "Gd" to "(R U R' U') D R2 (U' R U' R' U R' U) R2 D'",
        "V" to "(R' U R' U') (R D' R' D) (R' U D') (R2 U' R2) D R2", "Y" to "F R (U' R' U') (R U R' F') (R U R' U') (R' F R F')",
        "Na" to "(R U R' U) (R U R' F') (R U R' U') R' F R2 U' R' U2 (R U' R')", "Nb" to "(R' U R U' R') (F' U' F) (R U R') (F R' F' R) U' R",
    )

    private val pllGroups = listOf(
        Triple("Chỉ đổi chỗ cạnh", "4 góc đã đúng (mỗi bên đều có \"đèn pha\"), chỉ các cạnh sai.", listOf("Ua", "Ub", "H", "Z")),
        Triple("Chỉ đổi chỗ góc", "Các cạnh đã đúng, 3 hoặc 4 góc sai chỗ.", listOf("Aa", "Ab", "E")),
        Triple("Đổi 2 góc kề nhau", "Có đúng một bên có đèn pha (2 góc cùng màu).", listOf("T", "F", "Ja", "Jb", "Ra", "Rb", "Ga", "Gb", "Gc", "Gd")),
        Triple("Đổi 2 góc chéo nhau", "Không bên nào có đèn pha.", listOf("V", "Y", "Na", "Nb")),
    )

    private val pll = CaseSet(
        "pll", "PLL · hoàn tất khối", "PLL", "Nâng cao",
        "Bước cuối: đổi chỗ các mảnh tầng trên khi mặt trên đã vàng. 21 tình huống, gọi theo chữ cái. " +
            "Mũi tên chỉ mảnh sẽ đi tới đâu; nhận dạng bằng cách tìm \"đèn pha\" (2 góc cùng màu ở một bên).",
        pllGroups.map { (title, hint, names) ->
            CaseGroup(title, hint, names.map {
                val a = pllAlgs.getValue(it)
                AlgCase("pll-$it", "$it-perm", a, Goal.SOLVED, Diagram.TOP_PERM,
                    note = if (a.contains('x')) "Cách viết phổ biến (có xoay cả khối): $a" else null)
            })
        },
    )

    val sets: List<CaseSet> = listOf(beginner, fourLook, f2l, oll, pll)

    private val index: Map<String, AlgCase> by lazy { sets.flatMap { it.cases }.associateBy { it.id } }

    fun case(id: String): AlgCase? = index[id]
    fun set(id: String): CaseSet? = sets.firstOrNull { it.id == id }
    fun setOf(caseId: String): CaseSet? = sets.firstOrNull { s -> s.cases.any { it.id == caseId } }

    // Dùng cho kiểm thử
    internal val ollAlgsForTest get() = ollAlgs
    internal val pllAlgsForTest get() = pllAlgs
}
