# Changelog
## 2026-12-05 — Phase 01 Playback core (0.1.0-phase01, chưa nghiệm thu trên xe)
- P01-01: `PlaybackService` (MediaSessionService) sở hữu ExoPlayer duy nhất; foreground notification; audio focus chỉ do ExoPlayer xử lý (`handleAudioFocus=true`), pause khi rút tai nghe/BT (becoming noisy).
- P01-02: `PlaybackStateHolder` kết nối MediaController async, expose StateFlow; MiniPlayerBar chạy thật (play/pause, prev/next, shuffle, repeat OFF→ALL→ONE, seek kéo thả, trạng thái khôi phục / chờ nguồn / lỗi).
- P01-03/04: `PlaybackQueue` thuần Kotlin — snapshot bắt đầu tại bài chọn, chọn trong queue không dựng lại, entry trùng media, shuffle = hoán vị entry ID + bài hiện tại đứng đầu, repeat-all dùng lại hoán vị, repeat-one chỉ khi tự hết bài, Previous theo thứ tự phát (>3s thì về đầu bài); play next / add / remove / move.
- P01-05: bỏ qua file lỗi, dừng sau một vòng thử (`ErrorSkipPolicy`), báo lỗi trên mini player (PB-12, T09).
- P01-06/07: queue + state lưu cùng transaction khi queue đổi; checkpoint state mỗi 5s và khi pause/đổi bài; khôi phục khi mở app, chờ nguồn tối đa 30s rồi báo "chưa thấy nguồn" và tiếp tục chờ; không tự phát (A7, AR).
- P01-08: phím media/vô lăng đi qua MediaSession vào cùng logic queue; file mất nguồn → lỗi → bỏ qua.
- P01-09: màn tạm Thư viện (media từ MediaStore + hàng đợi) và Video (PlayerView Fit, PB-20).
- Test: 36 unit test (thêm queue 20, error policy 3, normalize 3), 7 instrumentation test (thêm 3 test lưu/khôi phục queue). Emulator API 28: MP3/MP4 phát; tự chuyển bài; Previous; video dọc Fit full chiều cao; chuyển màn không reset vị trí; Home + phím media (adb) + notification foreground; kill process → khôi phục đúng bài/vị trí/repeat, không tự phát (T13); file mất → bỏ qua; nguồn vắng lúc mở app → "Đang chờ nguồn" rồi tự nạp khi nguồn xuất hiện. Lint 0 lỗi.

## 2026-12-05 — Typography (Phase 00 UI)
- Nhúng Roboto Regular/Medium/Bold (`res/font`, từ font nền tảng Android SDK, Apache 2.0) để không phụ thuộc font OEM của head unit; hiển thị tiếng Việt đủ dấu.
- Chữ mặc định Regular; Medium chỉ cho tiêu đề màn hình/mục, tên bài đang phát, đồng hồ; Bold chỉ cho hero. Nav rail, danh sách, chip, nút về Regular.
- Giảm cỡ chữ ~15–20% (title 16–19sp, body 13–16sp, label 12–15sp; tham chiếu 1280×720dp); cập nhật docs/02. Kiểm tra trên emulator cmp_api28 (EN + VI).

## 2026-12-05 — Phase 00 Foundation (source, chưa nghiệm thu trên xe)
- Gradle wrapper 8.11.1, version catalog khóa bộ AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.12.01 / Media3 1.5.1 / Room 2.6.1 / Hilt 2.53.1; minSdk 28, target/compile 35; không INTERNET permission.
- P00-02/03: theme Dark theo docs/02, component cơ bản, AppScaffold (TopBar nguồn + đồng hồ, NavRail 9 mục co giãn theo chiều cao, MiniPlayerBar tĩnh), Back ở gốc đưa app xuống nền.
- P00-04: Room đủ 12 bảng docs/04 (có rotation_degrees), schema v1 export; DataStore settings với default docs/02 (videoScale FIT).
- P00-05: VI/EN, đổi ngôn ngữ trong app (AppCompat per-app locale), Settings 2 cột (Ngôn ngữ, Thông tin; các mục khác chờ Phase 06).
- P00-06..09: màn Chẩn đoán (thiết bị, quyền + đọc/ghi volume, SAF, mount events, decoder, phát thử ExoPlayer + MediaSession, log phím, boot/ACC tracker), xuất báo cáo Markdown; `tools/make-test-media.ps1`.
- Test: 10 unit test, 4 instrumentation test (emulator API 28) đạt; emulator: 6/6 định dạng bắt buộc PASS, PB-20 video dọc hiển thị đúng. Chưa chạy trên head unit thật → Phase 00 gate chưa đạt.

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
