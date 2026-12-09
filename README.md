# RubiGo

App Android offline dạy giải khối Rubik 3x3 (4x4, 5x5 đang làm), có trợ lý chỉ từng nước khi bí.
Tên gói (applicationId): `com.VexoLabs.RubiGo` · nhắm Android 16 (API 36) theo yêu cầu Google Play.

**Tải APK:** mục [Releases](../../releases) (bản mới nhất chỉ được phát hành khi đã qua toàn bộ test và chạy thử trên máy ảo Android 8 và 14).
Các bản được ký cùng một khoá nên cài đè lên nhau được, không mất tiến độ học.

## Có gì trong bản hiện tại
- **Giao diện**: phông Be Vietnam Pro (thiết kế riêng cho tiếng Việt), màu chàm chủ đạo khớp với icon, cam/xanh lá lấy từ màu sticker; giao diện sáng và tối tự theo hệ thống; icon thích ứng (có lớp đơn sắc cho icon theo chủ đề Android 13+) và màn khởi động Android 12+.
- **Học**: Cấp 0 (cấu tạo khối, ký hiệu, động tác mồi) và Cấp 1 (7 bước giải theo tầng), mỗi bài có thẻ lý thuyết, xem mẫu 3D, thực hành trên khối ảo có gợi ý.
- **Trợ lý**: quét bằng camera (đưa lần lượt 6 mặt vào khung, app nhận màu trực tiếp và tự chụp khi ổn định, ghép 54 ô bằng thuật toán gán cân bằng nên chịu được ánh sáng lệch giữa các mặt, ô chưa chắc được viền đỏ) / tô màu theo khối thật / lấy từ Khối ảo / xáo ngẫu nhiên → kiểm tra hợp lệ (báo góc vặn, cạnh lật, hai mảnh đổi chỗ, sai số màu) → hướng dẫn 7 bước với thang gợi ý 4 mức, hoặc giải nhanh ~20 nước.
- **Khối ảo**: 3x3, 4x4, 5x5 vuốt xoay từng lớp, xáo trộn, hoàn tác, hình khai triển 2D, nút xoay góc nhìn.
- **Nhờ giải (trong Khối ảo)**: 3x3 chỉ từng bước theo cách 7 bước đã học (làm nổi bật mảnh cần chú ý, lớp sắp xoay nhấp nháy) hoặc lời giải ít nước nhất; 4x4/5x5 đưa khối về bằng cách đi ngược các nước đã xoay. Người chơi tự xoay theo phím sáng, app tự nhận ra và chỉ tiếp; xoay khác đi thì app tính lại. Có "Làm 1 nước", "Làm hết bước này", "Giải hết cho tôi xem".
- **Thư viện tình huống** (Khối ảo → Luyện theo tình huống, hoặc từ tab Học): 145 tình huống có hình minh hoạ và công thức — Người mới 7 bước (10), 4-Look tầng cuối (16), F2L (41), OLL (57), PLL (21) — chia nhóm theo cách nhận dạng. Bấm vào để luyện trên khối ảo: app dựng đúng tình huống, theo dõi bạn đang ở nước thứ mấy, báo khi đi lệch, làm mẫu, làm giúp từng nước, tuỳ chọn xoay ngẫu nhiên mặt trên để luyện nhận dạng, đánh dấu đã thuộc và đếm số lần tự giải đúng. Công thức theo bộ chuẩn của cộng đồng; mọi tình huống được kiểm chứng tự động (giải đúng, đủ 41/57/21 tình huống không trùng, số OLL khớp bộ hình mẫu độc lập, tên PLL khớp thuật toán thứ hai từ nguồn khác).
- **Khối ảo toàn màn hình** (nút "Chơi toàn màn hình"): ẩn thanh hệ thống, nền tối, xoay lớp nhanh như khối thật, tiếng lách cách + rung nhẹ mỗi nước (tắt được), 2 ngón để xoay góc nhìn và phóng to, chạm đúp về góc chuẩn, tự bấm giờ từ nước đầu tiên sau khi xáo đến lúc giải xong, đếm nước, nước/giây, kỷ lục riêng cho từng loại khối, xoay ngang được.
- **Timer**: giữ–thả kiểu speedcubing, quan sát 15 giây luật WCA (+2/DNF), ao5/ao12, xáo trộn random-state cho 3x3.

## Phát hành lên Google Play
- CI dựng file `.aab` bản phát hành (chưa ký), kiểm tra tên gói, targetSdk 36, thư viện native căn 16 KB, rồi dựng APK từ chính file `.aab` đó bằng bundletool và chạy thử trên máy ảo Android 14.
- File `.aab` được ký bằng **khoá tải lên riêng** (upload key). Khoá này không nằm trong repo công khai; chủ app giữ bản sao. Google Play App Signing giữ khoá ký app thật.
- Khoá `app/keystore/xoaygioi.jks` trong repo chỉ dùng cho APK thử nghiệm (cài ngoài Play).

## Cấu trúc
- `core/cube` – Kotlin thuần: mô hình khối NxN, ký hiệu WCA/SiGN, kiểm tra hợp lệ, xáo trộn, thống kê timer.
- `core/solver` – min2phase (Chen Shuang, MIT) + bộ giải theo 7 bước, bộ tìm IDA* theo sticker.
- `app` – Compose + OpenGL ES 2.0.
- `ci/emulator_test.sh` – kịch bản chạy thử trên máy ảo (chụp màn hình, tự kiểm tra solver trên máy, test giao diện, kiểm logcat).

## Giấy phép bên thứ ba
- min2phase © Chen Shuang, dùng theo giấy phép MIT (`third_party/min2phase-LICENSE-MIT.txt`).
- Be Vietnam Pro © The Be Vietnam Pro Project Authors, dùng theo SIL Open Font License 1.1 (`third_party/BeVietnamPro-OFL.txt`).
- Icon app sinh bằng `tools/make_icon.py` (chạy `python3 tools/make_icon.py .` ở thư mục gốc).
