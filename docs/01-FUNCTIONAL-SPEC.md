# Functional Specification — Baseline V1.0
Ngày: 2026-12-04. Trạng thái: yêu cầu người dùng đã xác nhận; chi tiết triển khai là đề xuất.

## Phạm vi
Android head unit độc lập, Android 9/API 28 trở lên, landscape 1920×1080, RAM tham chiếu 4GB. Offline, APK cá nhân, không backend, đăng nhập, quảng cáo hoặc Equalizer. Tiếng Việt/English. Dark mặc định, Light/Auto tùy chọn.
P0: lõi bắt buộc; P1: hoàn thiện trước release 1.0; P2: ngoài phạm vi 1.0.

## Storage
- ST-01–09 (P0): bộ nhớ trong, USB/SD, nhiều volume, nhận mount/unmount, quét đệ quy nền, incremental, rescan, chọn thư mục. Tự quét mọi thư mục được cấp quyền; yêu cầu quyền khi thiếu.
- ST-10–14: loại trừ thư mục, dung lượng, nhận diện lại volume (P0), thống kê, hủy quét (còn lại P1).
- Quét theo lô; chỉ đánh dấu file mất sau lần quét hoàn chỉnh thành công. Rút USB không xóa metadata/favorites/playlist. Nếu bài hiện tại mất nguồn, chuyển bài khả dụng tiếp theo hoặc pause nếu hết; không tự phát lại khi cắm lại trừ resume đang chờ.

## Library
- ML-01–10 (P0): All/Audio/Video, nguồn, list/grid thumbnail, album/artist/folder, tìm không dấu, sắp xếp. ML-13 phát toàn bộ kết quả lọc (P0).
- ML-11/12/14/15/17 (P1): genre, chi tiết metadata, chọn nhiều, mới thêm, cuộn A–Z. ML-16 phát hiện trùng (P2).
- Tên hiển thị fallback filename; cho phép chế độ tên file. Nhóm thiếu metadata là Unknown. Tìm theo title, filename, artist, album, folder; chuẩn hóa dấu và đ. Sort tên, ngày thêm, duration, artist, size, play count; ASC/DESC, tie-break ID. Bộ lọc độc lập, lưu trạng thái.

## Playback và Queue
- PB-01–13 (P0): play/pause/stop, next/previous, seek, sequential, repeat one/all, shuffle độc lập repeat, mixed audio/video, background audio, bỏ qua lỗi, resume file/vị trí.
- PB-14/15/19 (P1): audio-only video, speed 0.5–2x, bookmark video. PB-16–18 (P2): gapless, crossfade, sleep timer.
- PB-20 (P0, xác nhận 2026-12-05): video luôn giữ đúng tỷ lệ gốc, không bao giờ kéo giãn/méo. Mặc định Fit: scale lớn nhất vừa khung, phần thừa là viền đen (video dọc trên màn ngang: full chiều cao, trống 2 bên; video 4:3/21:9: viền trái-phải hoặc trên-dưới). Áp dụng mọi vị trí hiển thị: Split, Mini, fullscreen. Tính theo kích thước hiển thị thực = width/height sau rotation metadata và pixel aspect ratio (video quay dọc trên điện thoại thường lưu ngang + rotation 90/270). Tùy chọn duy nhất ngoài Fit là Zoom (phóng đầy khung, cắt viền, vẫn không méo); không có chế độ Stretch/Fill méo hình. Đổi video giữa chừng tự tính lại tỷ lệ.
- PQ-01–03/09 (P0): tạo, xem, chọn bài trong queue, khôi phục queue. PQ-04–08 (P1): add, play next, remove, reorder, save playlist.
- Chọn bài từ Library/Favorites/Playlist tạo snapshot toàn bộ kết quả khả dụng theo filter/search/sort, bắt đầu tại bài chọn. Chọn trong Queue không tạo lại queue. Duyệt, lọc, scan, favorite không đổi queue. Play Next chèn sau entry hiện tại, Add to Queue thêm cuối; cho phép entry trùng media ID. Shuffle lưu permutation và cursor; repeat all dùng lại permutation (đề xuất đơn giản, có thể đổi ở phiên bản sau); repeat one chỉ áp dụng khi tự kết thúc, Next thủ công vẫn chuyển. Previous theo thứ tự phát. Không lặp vô hạn nếu tất cả file lỗi; dừng sau một lượt thử hữu hạn. Stop lưu trạng thái không tự phát.
- MP3, MP4 H.264/AAC, M4A/AAC, FLAC, WAV, OGG/Vorbis là bộ test bắt buộc. MKV/WebM/MOV/HEVC/Opus/TS tùy codec. AVI/WMA/WMV/RMVB/AC3/DTS không cam kết. Phụ đề SRT/VTT và track selection P1; ASS tùy engine.

## Favorites, playlists, history
- FV-01–06 (P0): toggle ở player/list, xem/lọc/tìm/phát favorites, giữ offline. PL-01–05 (P1): CRUD playlist, thêm/xóa nhiều, reorder. PL-06/07 (P2): M3U, smart playlist.
- History P1: gần đây, số lần phát, xóa lịch sử riêng; đề xuất ghi nhận một lượt khi nghe >=30s hoặc hết bài ngắn. Không sửa media gốc khi quản lý danh sách.

## File management (đã chọn manage)
- FM-01 chi tiết file P0. FM-02–11 P1: rename, delete, multi-select, bulk delete, copy, move, mkdir, progress, conflict, cancel.
- Chỉ thao tác khi có quyền ghi; yêu cầu xác nhận xóa vật lý, nêu rõ số file và nguồn. Không ghi đè mặc định; skip/rename là lựa chọn. Không sửa/xóa/move file đang phát; khóa thao tác và kiểm tra lại trước khi thực hiện. Copy dùng file tạm nếu provider hỗ trợ, xác minh size/hash khi khả thi; move cross-volume chỉ xóa nguồn sau xác minh đích. Cancel không xóa nguồn; báo file tạm nếu không dọn được. Rename/move trong app giữ ID và cập nhật URI/path, liên kết; copy tạo ID mới. Delete thành công đánh dấu missing, giữ liên kết lịch sử và cho phép dọn riêng. Thao tác lỗi không cập nhật DB như đã thành công. Reconcile sau crash. Không tự xóa file gốc khi xóa playlist.

## Car integration / resume
- AR-01–06/08/09 P0: lưu file, position, queue, shuffle/repeat, UI; restore khi mở/sleep wake; chờ mount tối đa 30s rồi báo chờ nguồn, retry khi xuất hiện. AR-07 auto boot P1 opt-in, mặc định off. Lưu mỗi 5s và khi thay đổi quan trọng, transaction nhất quán; resume exact theo khả năng seek, không tự play nếu user đã pause.
- CAR-01–08 P0: MediaSession, foreground playback, notification, phím media chuẩn, audio focus, duck chỉ đường, pause khi mất focus, resume nếu phù hợp. CAR-09/10 P1: Driving Mode, Day/Night. CAR-11/12 P2: widget, MCU riêng. CAR-13 P1 (2026-12-28, quyết định người dùng): 8 theme có sẵn (Tối, Sáng cố định; Bình minh, Hoàng hôn, Xuân, Hạ, Thu, Đông có bản Tối + Sáng theo chế độ Tối/Sáng/Tự động) và nhập theme từ file `.zip` (màu + ảnh Home/ảnh nền, biến thể Tối/Sáng), chọn trong Cài đặt mà không cài lại app; file trùng `id` theme có sẵn ghi đè theme đó, có Khôi phục gốc; định dạng ở docs/10-THEME-FORMAT.md; theme kém tương phản chỉ cảnh báo, vẫn cho dùng; sao lưu chỉ lưu theme đang chọn; không có công cụ tạo theme trong app. Không tự resume sau user pause hoặc mất focus vĩnh viễn. Video ưu tiên chỉ hiển thị khi xe dừng/hành khách; driving mode audio-only, không giả định có tín hiệu tốc độ.
- Screen saver/black screen P1, mặc định off. Backup/restore P1: dữ liệu ứng dụng, không media/cache; quyền SAF phải cấp lại nếu cần. Diagnostics P0: export log, codec, ABI, storage, lỗi; không mạng.
