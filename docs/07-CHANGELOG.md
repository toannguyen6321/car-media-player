# Changelog
## 2026-12-05 — Phase 03 Player & screens UI (0.3.0-phase03, chưa nghiệm thu trên xe)
- P03-07: `VideoSurfaceHost` — một `TextureView` duy nhất gắn vào MediaController một lần; các `VideoSlot` (Mini < Split < Fullscreen) đăng ký và view được chuyển sang slot ưu tiên cao nhất, player không bị tạo lại, không reset vị trí (T10). Khung tính từ `videoSize` × pixel aspect ratio (`videoFrameSize`, có unit test): Fit = letterbox/pillarbox nền đen, Zoom = phủ kín và cắt viền, không bao giờ kéo giãn (PB-20, T27).
- P03-01: Trang chủ theo `Dashboard.png`: hero + nút "Tiếp tục: <bài>" khi đang pause, 5 card lối tắt (mở Thư viện đúng tab / Yêu thích / Playlist), "Phát gần đây" từ `play_history` (mỗi media lấy lần phát mới nhất, chỉ media còn nguồn; chọn = snapshot danh sách gần đây). `play_history` ghi một dòng khi bài bắt đầu phát, `listened_ms` cập nhật ở mỗi checkpoint.
- P03-02: menu ⋮ của từng mục Thư viện: Phát / Phát tiếp theo / Thêm vào hàng đợi / Thông tin (PQ-04/05: chỉ chèn vào queue, không thay queue). Custom command mới `PLAY_NEXT`, `ADD_TO_QUEUE`, `REMOVE_ENTRY`, `CLEAR_QUEUE`.
- P03-03: màn Audio (Split, theo `audio.png`): ảnh bìa, tiêu đề/nghệ sĩ, album/thể loại/định dạng • bitrate, spectrum trang trí (A2, không dùng RECORD_AUDIO), seek, controls, yêu thích, thông tin, tốc độ phát. Panel phải: Hàng đợi (tự cuộn tới bài đang phát, xóa từng mục, xóa cả hàng đợi có xác nhận) / Thông tin.
- P03-04: màn Video (Split): video live Fit trong khung 16:9, controls + toàn màn hình + Fit/Zoom; panel phải Hàng đợi / Thông tin. Nếu đang phát loại media khác thì màn hiện trạng thái kèm nút mở đúng trình phát.
- P03-05: toàn màn hình là lớp phủ trên scaffold (không phải route): immersive, controls tự ẩn sau 5s khi đang phát, chạm để hiện/ẩn, double-tap trái/phải ±10s, kéo dọc nửa trái = độ sáng **chỉ cửa sổ app** (A4), nửa phải = âm lượng media của thiết bị (D1); Fit/Zoom, tốc độ 0.5–2x; Back thoát; tự thoát khi bài hiện tại không còn là video. Màn hình luôn sáng khi đang phát video.
- P03-06: MiniPlayerBar toàn cục: video live (slot ưu tiên thấp nhất) hoặc ảnh bìa, chạm vùng tiêu đề để mở trình phát, nút queue, nút toàn màn hình (video) / mở rộng (audio).
- P03-08: `StateView` chung (icon/loading, mô tả, nút hành động), co icon và cuộn thay vì bóp nút khi vùng thấp.
- P03-09: 1024×600: rail chỉ icon, panel phải thành tab Trình phát / Hàng đợi / Thông tin; màn Audio thấp bỏ spectrum, gộp nghệ sĩ • định dạng một dòng; card lối tắt hẹp bỏ mũi tên; hero Trang chủ tự ẩn khi không đủ chỗ.
- Bỏ màn Video tạm (`VideoTestScreen`) và `MiniPlayerViewModel`; `NowPlayingViewModel` (theo activity) dùng chung cho mini bar, màn Audio/Video, toàn màn hình.
- Test: 61 unit test (thêm `VideoFrameSizeTest` 10 ca: 16:9, 4:3, dọc, siêu rộng, anamorphic, Zoom, khung mini), 9 instrumentation test (thêm ghi lịch sử phát/`listened_ms`). Emulator API 28 (1920×1080): Trang chủ hiện "Phát gần đây" sau khi phát, mục mới lên đầu; video 4:3 → pillarbox; video dọc xoay 90° → full chiều cao, trống 2 bên ở Split và toàn màn hình, Zoom phủ kín; anamorphic 720×576 PAR 64:45 → hiển thị 16:9; chuyển Split → Trang chủ (mini) → toàn màn hình → Back: video chạy tiếp, không reset vị trí (T10); Phát tiếp theo chèn đúng sau bài hiện tại (queue 9 → 10, có entry trùng); xóa mục khỏi queue không ảnh hưởng bài đang phát; yêu thích ghi DB; tốc độ 1.5x qua MediaSession; toàn màn hình tự ẩn controls, double-tap +10s. 1024×600 (wm size): Trang chủ, Audio, Video ở dạng tab. Lint 0 lỗi.
- **Chưa làm/chưa đo:** panel phải của màn Video là hàng đợi chung (chưa có danh sách "video cùng thư mục"); tắt gesture khi Driving Mode chờ Phase 05; audio-only, phụ đề/track (P1) chưa làm; năm phát hành/codec chi tiết chưa hiển thị; màn Lịch sử đầy đủ ("Xem tất cả") và Yêu thích/Playlist/Thư mục/Quản lý tệp vẫn là placeholder (Phase 04); chưa đo hiệu năng chuyển surface trên head unit thật.
## 2026-12-05 — Phase 02 Storage & Library (0.2.0-phase02, chưa nghiệm thu trên xe)
- DB v2 (migration 1→2, có test): `media_items.folder_path` + `metadata_state`, `storage_devices.last_scan_at`, index (storage_id, folder_path). Bản import tạm của Phase 01 (`mediastore:external`) bị tắt, không xóa dòng (favorite/queue giữ nguyên).
- P02-01: `StorageAdapter` + capabilities; FileApi (API 28–29, bỏ thư mục ẩn/`Android`/`.nomedia`, chống vòng symlink), MediaStore (API 30+), SAF tree (thư mục chọn tay). `StorageKeys`: một volume = một khóa ổn định (`primary`, `uuid:XXXX-XXXX`, `saf:…`) dù đọc bằng adapter nào (ST-12).
- P02-02: `StorageRegistry` đồng bộ `storage_devices` với volume đang mount (broadcast + kiểm lại khi app lên foreground); rút USB chỉ đặt `available=0`, giữ nguyên media/favorite/playlist (ST-04, T14).
- P02-03: `MediaScanner` quét nền theo lô 200, upsert theo (storage, đường dẫn) nên ID media không đổi giữa các lần quét; chỉ đánh dấu thiếu sau khi liệt kê **trọn vẹn** một root (quét lỗi/hủy thì không đánh dấu gì); tự quét khi mở app, khi cắm nguồn, khi cấp quyền; nút Quét lại / Dừng quét (ST-05..09, T03).
- P02-04: `MetadataExtractor` đọc tag sau khi quét, 2 luồng song song; kích thước video đã tính rotation (PB-20); `search_text` không dấu gồm tên, tên file, nghệ sĩ, album, tên thư mục.
- P02-05: thumbnail video (frame ở giây thứ 3) và ảnh bìa nhúng của audio qua Coil, thu nhỏ ≤480px, cache đĩa LRU 256MB, tối đa 2 lần giải mã cùng lúc.
- P02-06: màn Thư viện theo `Thu_Vien.png`: tab Tất cả/Video/Âm thanh/Album/Nghệ sĩ có số đếm, tìm kiếm (từng từ, không dấu, escape LIKE), lọc định dạng/nguồn/thời gian, sắp xếp (bấm lại để đảo chiều, luôn tie-break theo ID), lưới/danh sách; bộ lọc được nhớ (DataStore), ô tìm kiếm thì không. Chọn một mục = snapshot toàn bộ danh sách đang hiển thị (T07). Đổi bộ lọc/sắp xếp thì danh sách về đầu.
- P02-07: Cài đặt › Lưu trữ: các nguồn (đã kết nối/đã ngắt, số mục, lần quét cuối), Quét lại kèm tiến độ, thêm thư mục bằng SAF khi USB không hiện thành nguồn (ST-08), thư mục loại trừ — ẩn ngay, bỏ loại trừ thì quét lại để hiện lại (ST-10).
- P02-08: chip nguồn trên TopBar lấy trạng thái thật; chạm để lọc Thư viện theo nguồn (chạm lại để bỏ lọc); vòng xoay khi đang quét.
- P01-08 (bổ sung): rút USB khi đang phát → chuyển sang bài kế tiếp còn nguồn theo thứ tự phát, không còn bài nào thì dừng + "chờ nguồn"; cắm lại không tự phát.
- Bàn phím ảo phủ lên giao diện (`adjustPan`) thay vì bóp nhỏ toàn màn hình.
- Bỏ màn thử tạm Thư viện + `MediaStoreQuickImport` của Phase 01 (màn Video tạm vẫn giữ tới Phase 03).
- Test: 51 unit test (thêm StorageKeys/định dạng/quy tắc thư mục 6, LibraryQueries 6, metadata 2, queue 1), 8 instrumentation test (thêm migration 1→2). Emulator API 28: cấp quyền từ màn Thư viện → quét 13 file trong ~0.1s, đọc tag, thumbnail video; tìm "tone", tab Album → nhóm "Không rõ", phát bài thứ 2 → queue đúng 5 mục theo thứ tự hiển thị; xóa 1 file + thêm 1 file → quét lại: file mất giữ ID và ẩn, file mới có ID mới; trả file lại → cùng ID hiện lại; thẻ ảo (virtual disk) mount/unmount → chip USB 1 xuất hiện/biến mất, media USB ẩn/hiện với cùng ID; rút "USB" khi đang phát bài trên USB → tự chuyển sang bài trong máy; loại trừ thư mục qua SAF picker → ẩn ngay, bỏ loại trừ → hiện lại. Lint 0 lỗi.
- **Chưa làm/chưa đo:** chưa thử 10k file (T03 hiệu năng) và chưa có paging (danh sách nạp cả vào bộ nhớ); nhóm theo thư mục để cho màn Thư mục (Phase 04); ảnh bìa cho thẻ Album/Nghệ sĩ còn là icon; chưa thử MediaStore adapter (API 30+) và USB thật trên head unit.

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
