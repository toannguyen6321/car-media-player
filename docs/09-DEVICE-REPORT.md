# Device report — Phase 00 spike
Mục đích: ghi lại kết quả kiểm chứng trên head unit thật trước khi đầu tư UI (roadmap Phase 00 gate). Trạng thái: **chưa chạy trên xe**.

## Cách lấy dữ liệu
0. Tạo bộ file test: `powershell -ExecutionPolicy Bypass -File tools\make-test-media.ps1 -Out <USB>:\cmp-test` (cần ffmpeg). Gồm 6 file bắt buộc + video 4:3, 21:9, video dọc có rotation, video anamorphic.
1. Cài APK debug (`app\build\outputs\apk\debug\app-debug.apk`) qua ADB hoặc copy qua USB rồi cài thủ công.
2. Mở app → Cài đặt › Thông tin › Chẩn đoán.
3. Tab **Bộ nhớ**: cấp quyền → "Thử đọc / ghi" → "Chọn thư mục (SAF) và thử" và chọn thư mục gốc của USB.
4. Cắm/rút USB vài lần (xem "Sự kiện cắm/rút").
5. Tab **Phát thử**: "Chọn file media" (hoặc "Tự tìm file mẫu trên USB" nếu không có trình chọn file) với bộ MP3, MP4 H.264/AAC, M4A, FLAC, WAV, OGG, thêm video quay dọc bằng điện thoại để kiểm tra PB-20 → "Thử tất cả".
6. Tab **Phím & nguồn**: bấm từng phím vô lăng (khi đang phát thử). Tắt ACC 10 giây, 5 phút, qua đêm rồi bật lại và mở app, ghi lại "Process start: …" và "Heartbeat gap …".
6b. (Phase 05, T12/T23/T25) Cùng tab **Phím & nguồn**, khi đang phát một bài: "Giả lập chỉ đường (5s)" → nhạc phải nhỏ lại rồi trở lại; "Giả lập cuộc gọi (10s)" → dừng rồi phát tiếp; tạm dừng tay rồi giả lập cuộc gọi → vẫn dừng; "Ứng dụng media khác" → dừng hẳn. Thử thêm với app bản đồ và cuộc gọi Bluetooth thật. Bật Cài đặt › Chung "Tự mở ứng dụng khi thiết bị khởi động" + "Tự động phát", tắt/bật ACC (cả khi đang phát và khi đã tạm dừng) và ghi lại app có tự mở / phát tiếp đúng không. Bật chế độ Lái xe, thử bấm các nút lớn khi xe đỗ.
7. "Xuất báo cáo" (lưu vào `Android/data/com.carmedia.player/files/diagnostics/`) và/hoặc "Lưu bản sao vào…" ra USB. Dán nội dung báo cáo vào mục bên dưới.

## Kết luận cần điền
| Hạng mục | Kết quả | Ảnh hưởng tới thiết kế |
|---|---|---|
| Model / firmware / Android / ABI | | |
| USB hiện thành StorageVolume? Có path? | | P02-01 chọn adapter |
| Đọc USB qua File API | | |
| Ghi USB qua File API (root / app dir) | | FM-02..11 |
| Có DocumentsUI? SAF đọc/ghi USB? | | ST-08, FM |
| Mount/unmount broadcast | | P02-02 |
| Codec bắt buộc (T05) | | LibVLC cần hay không |
| HEVC / 1080p HW decode | | |
| Video dọc hiển thị đúng (PB-20) | | |
| Phím vô lăng → KeyEvent / MediaSession | | CAR-04 |
| ACC off: kill process / sleep / reboot | | AR-06, P05-03 |
| Tự mở app sau boot (BOOT_COMPLETED / QUICKBOOT) | | P05-03, T25 (Android 10+ chặn mở activity từ nền) |
| Duck khi bản đồ đọc / dừng khi gọi BT (T12) | | P05-01 |
| Đêm: hệ thống có báo night mode theo đèn xe không | | P05-04 Auto theme |

## Báo cáo thô
_Dán nội dung `device-report-*.md` tại đây._

## Emulator (tham khảo, không thay thế xe)
2026-12-05, AVD `cmp_api28`: Android 9 API 28, x86, 1920×1080 @240dpi (1280×720 dp), RAM 2GB, build 0.0.1-phase00.

| Hạng mục | Kết quả emulator |
|---|---|
| Khởi động app | Không crash; cold start ~3.5–5s (GPU phần mềm, không đại diện cho xe) |
| Quyền API 28 | READ/WRITE_EXTERNAL_STORAGE; sau khi cấp: list + ghi root `/storage/emulated/0` OK, app dir OK |
| USB / SAF / mount events | Không kiểm tra được (emulator không có USB) |
| Decoder | MP3, AAC, FLAC, Vorbis, Opus, PCM, H.264, HEVC, VP8, VP9 có (SW); **không có** AC3, E-AC3, DTS, AV1, MPEG-2 |
| Phát thử T05 | tone.mp3, landscape_16x9.mp4 (H.264/AAC), tone.m4a, tone.flac, tone.wav, tone.ogg: **6/6 PASS** |
| PB-20 video dọc | portrait_rot90.mp4: decoder báo rot 270, hiển thị 720×1280, khung Fit full chiều cao, viền đen 2 bên, không méo (đã chụp màn hình). Video dọc thật 1080×1920 H.264 (sample_data, không rotation): PASS, hiển thị Fit đúng |
| File thật | MP3 stereo 44.1kHz (sample_data): PASS |
| Phím media | adb `KEYCODE_MEDIA_NEXT / PLAY_PAUSE / PREVIOUS` → Activity nhận → MediaSession → next / pause / previous |
| Boot tracker | FIRST_RUN rồi PROCESS_RESTART đúng khi cài lại / force-stop |
| Ngôn ngữ | VI/EN đổi ngay, giữ sau force-stop và cài lại APK |
| Room | 4/4 instrumentation test (FK RESTRICT, unique path, unique queue position, queue cho phép trùng media) |
