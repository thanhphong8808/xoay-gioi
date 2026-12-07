# Báo cáo vòng 1 (GĐ 0, 1, 2-phần 3x3, một phần GĐ 4, 5, 7) – build-3

APK: https://github.com/thanhphong8808/xoay-gioi/releases/download/build-3/XoayGioi-build-3.apk

## Đã làm
- **GĐ0 – core/cube**: CubeState NxN (2–7), Move, ký hiệu WCA + SiGN (Rw, 3Rw, 2R, r, M/E/S, x/y/z, ngoặc lặp), đặt tên nước khi vuốt, Validator (đếm màu, tâm, góc/cạnh không tồn tại, trùng, vặn góc, lật cạnh, chẵn lẻ, wing sai hướng, tâm theo quỹ đạo), xáo nước ngẫu nhiên, thống kê timer (ao5/ao12/ao50/ao100, +2, DNF, luật quan sát 15/17 giây).
- **GĐ1 – render**: OpenGL ES 2.0 trên TextureView (EGL14 riêng), khối bo góc, ánh sáng, animation xoay lớp, vuốt xoay lớp / xoay góc nhìn, làm nổi bật mảnh, nhấp nháy lớp sắp xoay, hình khai triển 2D.
- **GĐ2 (3x3)**: min2phase (MIT) + bộ giải 7 bước theo tầng (bông hoa → thập tự → góc trắng → tầng 2 → thập tự vàng → khớp cạnh vàng → đặt góc → xoay góc), bước trực giác dùng IDA* theo sticker, bước tầng cuối dùng Dijkstra trên thuật toán của bài; nhận biết đang ở giữa bước 7.
- **GĐ4 (một phần)**: Cấp 0 (3 bài) + Cấp 1 (7 bài): thẻ lý thuyết có làm nổi bật mảnh, xem mẫu 3D, thực hành trên khối ảo (tình huống sinh đúng bước), gợi ý 2 mức + làm giúp, trò chơi ký hiệu, lưu bài đã xong.
- **GĐ5 (một phần)**: Trợ lý 3x3: tô màu theo khối thật / lấy từ Khối ảo / xáo ngẫu nhiên → kiểm tra hợp lệ có tô viền ô lỗi → hướng dẫn 7 bước với thang gợi ý 4 mức (mục tiêu → giải thích → các nước → từng nước có mô tả tiếng Việt), hoặc giải nhanh.
- **GĐ7 (một phần)**: Timer giữ–thả, quan sát WCA, ao5/ao12, xáo random-state 3x3, 40/60 nước cho 4x4/5x5, sửa +2/DNF/xoá từng lượt.

## Kết quả test (build-3)
| Kiểm tra | Kết quả |
| --- | --- |
| Test lõi core/cube | 11/11 qua |
| Test solver (10.000 trạng thái ngẫu nhiên mỗi bài) | 7/7 qua; min2phase trung bình 20,6 nước; LBL trung bình 169 nước, bước dài nhất 20 nước |
| Mô hình nước đi so với min2phase | khớp 500/500 chuỗi xáo |
| Tự kiểm tra solver trên máy ảo (300 trạng thái, cả 2 bộ giải) | Android 8: 300/300 · Android 14: 300/300 |
| Test giao diện Compose (5 luồng: chuyển tab, trợ lý 7 bước đến khi giải xong, giải nhanh, bài học + thực hành + gợi ý, trò chơi ký hiệu) | Android 8: OK 5/5 · Android 14: OK 5/5 |
| Crash / ANR trong logcat | Không có |

## Lỗi đã sửa trong vòng này
- Android 8: màn có khối 3D bị đen nền (SurfaceView) → chuyển sang TextureView.
- Timer hiện "DNF" ở ô Tốt nhất khi chưa có lượt nào.
- Chữ trên nút bị xuống dòng ở màn hình hẹp.

## Khác SPEC (có chủ đích, sẽ làm ở vòng sau)
- Chưa tách module feature/*, chưa dùng Hilt/Room (dùng SharedPreferences); OpenGL ES 2.0 thay vì 3.0 để máy ảo và máy cũ chạy chắc.
- Chưa có: quét camera (GĐ6), solver và bài học 4x4/5x5 (GĐ3, GĐ8), CFOP 4-look/đầy đủ, luyện thuật toán + SM-2, chế độ Bé, huy hiệu, tiếng Anh.
- docs/SPEC.md dẫn link tới bản SPEC gốc trên Claude.

## Ảnh chụp
`docs/screenshots/build-3/` (Android 8 = api26, Android 14 = api34).
