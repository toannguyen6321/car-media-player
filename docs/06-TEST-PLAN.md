# Test plan — V1.0
Trạng thái: chưa chạy. Test unit queue/search/identity, instrumentation Room/migrations/UI, emulator API 28 và API mới, head unit thật 1920×1080/4GB. Dùng USB test riêng có backup; không thử delete trên dữ liệu duy nhất.

| ID | Test | Expected |
|---|---|---|
| T01 | Fresh install Android 9, deny/grant permission | Không crash, hướng dẫn cấp quyền |
| T02 | USB/SD/multiple volumes, mount/unmount | Nhận nguồn khả dụng, scan nền |
| T03 | Scan cancel/error, incremental | Không đánh dấu missing sai, không duplicate |
| T04 | 10k media, search không dấu, group/sort | Kết quả đúng, UI responsive |
| T05 | MP3/MP4 H264 AAC, FLAC/WAV/M4A/OGG | Phát đúng; ghi codec/device |
| T06 | Mixed queue, filter/search khi đang phát | Queue giữ nguyên đến khi chọn bài |
| T07 | Chọn bài từ filtered list | Snapshot đúng thứ tự và phạm vi |
| T08 | Shuffle/repeat combinations, previous/next | Không lặp sớm, repeat one không chặn Next |
| T09 | Tất cả file lỗi | Dừng hữu hạn, báo lỗi |
| T10 | Audio/video đổi Split/Mini/fullscreen | Position không reset, video live, một engine |
| T11 | Home Android, notification/media key | Audio tiếp tục, điều khiển đúng |
| T12 | Maps duck, call/focus loss, user pause | Resume đúng điều kiện, không tự phát sai |
| T13 | Kill process/power loss/sleep, USB mount trễ | Restore queue/position/UI, không tự play nếu pause |
| T14 | Rút USB đang phát/không phát | Skip hoặc pause đúng, favorite giữ nguyên |
| T15 | Favorites/playlist CRUD, reconnect USB | Liên kết bền vững |
| T16 | Rename/move file favorite | Giữ media ID và references |
| T17 | Delete physical vs remove playlist | Xác nhận, không xóa nhầm, block current file |
| T18 | Copy/move cross-volume, conflict, disk full, cancel | Không mất nguồn, không overwrite mặc định |
| T19 | Crash giữa file operation | Reconcile journal, báo trạng thái thực |
| T20 | Read-only USB/SAF revoked | Disable write hoặc báo cấp quyền |
| T21 | Backup/restore, corrupt backup, upgrade APK | Validate, giữ dữ liệu, migration an toàn |
| T22 | VI/EN, dark/light, density, 1024×600 và 1920×1080 | Không clip, nút dễ chạm |
| T23 | Driving mode / screen saver | Audio-only driving, controls dễ dùng |
| T24 | 24h playback, 10k/50k scan, PSS, latency | Ghi số đo so với mục tiêu architecture |
| T25 | Boot opt-in, ACC/sleep, steering trên xe | Ghi rõ supported/unsupported theo firmware |
| T26 | Offline/airplane mode | Chức năng local hoạt động |
| T28 | Theme (CAR-13, docs/10): áp dụng 8 theme có sẵn ở Tối/Sáng/Tự động; nhập mẫu `docs/themes/theme-mau.zip`, file không phải `.zip`, zip có theme.json trong 1 thư mục, theme kém tương phản, mã màu sai, zip có `../`, file không phải zip, nhập lại cùng `id`; Áp dụng/Xóa; Tối/Sáng/Tự động với theme 1 và 2 biến thể; khởi động lại; sao lưu/khôi phục | Mẫu nhập được và áp dụng ngay; cảnh báo tương phản liệt kê cặp màu, "Vẫn nhập" vẫn cài; lỗi báo rõ và không để lại file tạm; trùng `id` hỏi Thay thế; xóa theme đang dùng → Mặc định; theme 1 biến thể dùng ở mọi chế độ; theme có sẵn đổi bản theo chế độ; nhập file `docs/themes/co-san/<id>` đã sửa → ghi đè, Khôi phục gốc; giữ theme sau khi mở lại; bản sao lưu chỉ có `themeId` |
| T27 | Tỷ lệ video (PB-20): video dọc 9:16 quay bằng điện thoại (rotation 90), 16:9, 4:3, 21:9, anamorphic (PAR≠1); ở Split, Mini, fullscreen; đổi bài dọc↔ngang; chuyển Fit/Zoom | Không méo ở mọi khung; dọc = full height, trống 2 bên; đúng hướng; Zoom chỉ cắt, không méo |

Release gate: toàn bộ P0/P1 trong phạm vi đạt hoặc có ngoại lệ được người dùng chấp thuận; không còn lỗi mất dữ liệu/crash nghiêm trọng. Ghi device, Android, ABI, build, test date, actual, pass/fail, log cho mỗi case. Không coi mục tiêu benchmark là kết quả.
