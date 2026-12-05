# Changelog
## 2026-12-05 — Video aspect ratio (documentation only)
- Thêm PB-20 (P0): video luôn giữ tỷ lệ gốc, Fit mặc định (video dọc full height, trống 2 bên), chỉ thêm Zoom không méo; áp dụng Split/Mini/fullscreen; xét rotation + pixel aspect ratio.
- Cập nhật 02, 03, 04 (cột rotation_degrees), 06 (T27), 08 (D5; bỏ ô tỷ lệ 16:10/4:3 của Settings › Hiển thị).

## 2026-12-05 — Implementation plan (documentation only)
- Thêm 08-IMPLEMENTATION-PLAN và CLAUDE.md.
- Chốt đối chiếu design_UI: bỏ màn Settings › Âm thanh ở V1.0 (dùng cài đặt thiết bị); Driving Mode thủ công, không dùng tốc độ; chỉ VI/EN; rail theo thiết kế (9 mục, Lịch sử mở từ Trang chủ).

## 2026-12-04 — Baseline V1.0 (documentation only)
- Xác nhận Android 9+, Full HD landscape, 4GB, VI/EN, APK cá nhân.
- Startup last, queue filtered, Split default + Mini live, exact resume, auto USB scan.
- Bổ sung quản lý file trực tiếp; loại Equalizer.
- Thêm quy tắc an toàn file, schema logic, roadmap và test plan.
- Chưa tạo source Android, chưa build APK, chưa test thiết bị.
