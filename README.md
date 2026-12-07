# Xoay Giỏi

App Android offline dạy giải khối Rubik 3x3 (4x4, 5x5 đang làm), có trợ lý chỉ từng nước khi bí.

**Tải APK:** mục [Releases](../../releases) (bản mới nhất chỉ được phát hành khi đã qua toàn bộ test và chạy thử trên máy ảo Android 8 và 14).
Các bản được ký cùng một khoá nên cài đè lên nhau được, không mất tiến độ học.

## Có gì trong bản hiện tại
- **Giao diện**: phông Be Vietnam Pro (thiết kế riêng cho tiếng Việt), màu chàm chủ đạo khớp với icon, cam/xanh lá lấy từ màu sticker; giao diện sáng và tối tự theo hệ thống; icon thích ứng (có lớp đơn sắc cho icon theo chủ đề Android 13+) và màn khởi động Android 12+.
- **Học**: Cấp 0 (cấu tạo khối, ký hiệu, động tác mồi) và Cấp 1 (7 bước giải theo tầng), mỗi bài có thẻ lý thuyết, xem mẫu 3D, thực hành trên khối ảo có gợi ý.
- **Trợ lý**: quét bằng camera (đưa lần lượt 6 mặt vào khung, app nhận màu trực tiếp và tự chụp khi ổn định, ghép 54 ô bằng thuật toán gán cân bằng nên chịu được ánh sáng lệch giữa các mặt, ô chưa chắc được viền đỏ) / tô màu theo khối thật / lấy từ Khối ảo / xáo ngẫu nhiên → kiểm tra hợp lệ (báo góc vặn, cạnh lật, hai mảnh đổi chỗ, sai số màu) → hướng dẫn 7 bước với thang gợi ý 4 mức, hoặc giải nhanh ~20 nước.
- **Khối ảo**: 3x3, 4x4, 5x5 vuốt xoay từng lớp, xáo trộn, hoàn tác, hình khai triển 2D, nút xoay góc nhìn.
- **Khối ảo toàn màn hình** (nút "Chơi toàn màn hình"): ẩn thanh hệ thống, nền tối, xoay lớp nhanh như khối thật, tiếng lách cách + rung nhẹ mỗi nước (tắt được), 2 ngón để xoay góc nhìn và phóng to, chạm đúp về góc chuẩn, tự bấm giờ từ nước đầu tiên sau khi xáo đến lúc giải xong, đếm nước, nước/giây, kỷ lục riêng cho từng loại khối, xoay ngang được.
- **Timer**: giữ–thả kiểu speedcubing, quan sát 15 giây luật WCA (+2/DNF), ao5/ao12, xáo trộn random-state cho 3x3.

## Cấu trúc
- `core/cube` – Kotlin thuần: mô hình khối NxN, ký hiệu WCA/SiGN, kiểm tra hợp lệ, xáo trộn, thống kê timer.
- `core/solver` – min2phase (Chen Shuang, MIT) + bộ giải theo 7 bước, bộ tìm IDA* theo sticker.
- `app` – Compose + OpenGL ES 2.0.
- `ci/emulator_test.sh` – kịch bản chạy thử trên máy ảo (chụp màn hình, tự kiểm tra solver trên máy, test giao diện, kiểm logcat).

## Giấy phép bên thứ ba
- min2phase © Chen Shuang, dùng theo giấy phép MIT (`third_party/min2phase-LICENSE-MIT.txt`).
- Be Vietnam Pro © The Be Vietnam Pro Project Authors, dùng theo SIL Open Font License 1.1 (`third_party/BeVietnamPro-OFL.txt`).
- Icon app sinh bằng `tools/make_icon.py` (chạy `python3 tools/make_icon.py .` ở thư mục gốc).
