# Implementation plan — V1.0
Ngày: 2026-12-05. Chi tiết hóa [05-DEVELOPMENT-ROADMAP](05-DEVELOPMENT-ROADMAP.md) thành task. Mỗi task có ID `Pxx-yy`, tham chiếu requirement (spec 01) và test (06). Một phase chỉ done khi có source, APK test, changelog, kết quả test.

## 1. Quyết định đã chốt (2026-12-05) — đối chiếu design_UI vs docs
| # | Chủ đề | Quyết định |
|---|---|---|
| D1 | Settings › Âm thanh (EQ, Bass, Surround, Balance, volume riêng, audio output) | **Bỏ cả màn khỏi V1.0.** Âm lượng/hiệu ứng do cài đặt hệ thống của thiết bị. Mức duck khi chỉ đường chuyển sang Lái xe & An toàn (chỉ bật/tắt duck, không chọn %, vì duck do OS/Media3 xử lý). |
| D2 | Ngưỡng tốc độ / chỉ phát video khi xe dừng | **Không dùng tín hiệu tốc độ.** Driving Mode bật/tắt thủ công + tùy chọn tự bật khi mở app. Ẩn ô ngưỡng tốc độ. Không xin quyền Location. |
| D3 | Ngôn ngữ | **Chỉ Tiếng Việt + English.** Màn Ngôn ngữ còn 2 lựa chọn (+ "Theo hệ thống"). |
| D4 | Rail điều hướng | **Theo thiết kế:** Trang chủ, Thư viện, Video, Audio, Yêu thích, Playlist, Thư mục, Quản lý tệp, Cài đặt. Lịch sử mở từ Trang chủ › Phát gần đây › Xem tất cả. Thư mục = duyệt & phát; Quản lý tệp = rename/delete/copy/move/mkdir. |
| D5 | Tỷ lệ video (PB-20) | **Luôn giữ tỷ lệ gốc, không kéo méo.** Mặc định Fit (video dọc: full height, trống 2 bên). Chỉ có thêm Zoom (cắt, không méo). Áp dụng Split, Mini, fullscreen; tính theo rotation + pixel aspect ratio. |

## 2. Quyết định mặc định của architect (đổi được nếu bạn muốn)
| # | Chủ đề | Đề xuất |
|---|---|---|
| A1 | Layout player | Màn Audio/Video của thiết kế = **Split** (player trái ~65%, danh sách/Thông tin phải ~35%). Thanh dưới cùng xuất hiện ở mọi màn = **Mini player**; khi đang phát video, thumbnail của thanh này là video live 16:9 (một surface duy nhất, chuyển surface giữa các vị trí). Nút ⛶ mở fullscreen. Spec 40/60 được thay bằng tỉ lệ của mockup. |
| A2 | Spectrum visualizer ở màn Audio | Animation trang trí, **không** dùng `android.media.audiofx.Visualizer` (cần RECORD_AUDIO). Tắt khi Driving Mode/Low power. |
| A3 | "Kiểm tra cập nhật", Chính sách, Điều khoản | App offline: bỏ "Kiểm tra cập nhật"; Nhật ký phiên bản/Hướng dẫn/Giấy phép là trang tĩnh trong app. |
| A4 | Settings › Hiển thị | Độ sáng chỉ áp dụng trong app (window brightness), không đổi brightness hệ thống. "Thời gian tắt màn hình" → Screen saver của app (P1, mặc định off). Cỡ chữ Nhỏ/Vừa/Lớn = scale typography (P1). Hình nền tùy chỉnh → P2. Ô "Tỷ lệ hiển thị 16:10/4:3" **bỏ** vì ép tỷ lệ sẽ làm méo video (trái D5); thay bằng chế độ Fit/Zoom ở Settings › Phát media › Tỷ lệ khung hình. |
| A5 | Settings › Phát media | "Lời bài hát", "Chất lượng phát mặc định" → bỏ (file local không có nhiều chất lượng; lyrics P2). "Chế độ phát mặc định" map vào repeat/shuffle khởi tạo. "Tỷ lệ khung hình" = Fit (mặc định) / Zoom theo D5. |
| A6 | Lái xe & An toàn | Giữ: Driving Mode, giới hạn thao tác khi Driving Mode, duck chỉ đường, tạm dừng khi cuộc gọi (qua audio focus), nhắc nghỉ ngơi (timer theo thời gian app chạy, P1). |
| A7 | Startup screen | Spec "last" là mặc định; mockup hiển thị dropdown (Trang chủ / Màn hình cuối / Thư viện…). "Tự động phát khi khởi động" ~~mặc định off~~ → **mặc định ON từ 2026-12-11 (người dùng quyết định)**, chỉ play nếu trước đó đang play. Thêm lựa chọn khởi động "Trình phát" và chế độ Trình phát là màn mặc định (xem changelog 2026-12-11). |
| A8 | Yêu thích trong Playlist | Card "Yêu thích" ở màn Playlist là playlist ảo trỏ tới bảng favorites, không phải playlist thật. Icon favorite thống nhất là ♥ (File Manager mockup dùng ☆ → sửa thành ♥). |
| A9 | DI / versions | Hilt. Version Kotlin/AGP/Compose BOM/Media3/Room chốt 1 lần ở P00-01 trong `gradle/libs.versions.toml`. |

## 3. Kiến trúc UI tổng
```
MainActivity (single activity, landscape, Compose)
└─ AppScaffold
   ├─ TopBar: logo/version · SourceChips (USB1/USB2/Nội bộ, trạng thái mount) · Search · Settings · Clock
   ├─ NavRail (9 mục, D4)
   ├─ NavHost (content)
   └─ MiniPlayerBar (ẩn khi fullscreen video / Driving Mode dùng layout riêng)
PlayerSurfaceHost: một PlayerView/SurfaceView duy nhất, gắn vào Split / Mini / Fullscreen theo state
```
Mọi screen lấy playback state từ `PlaybackStateHolder` (Flow từ MediaController), không giữ player riêng.

## 4. Task theo phase

### Phase 00 — Foundation & device spike
Mục tiêu: chứng minh trên head unit thật trước khi đầu tư UI.
| ID | Task | Ref | Done khi |
|---|---|---|---|
| P00-01 | Tạo project Compose Kotlin, minSdk 28, package `com.carmedia.player`, Gradle wrapper, version catalog, Hilt, git init + `.gitignore` (loại keystore, local.properties) | — | `assembleDebug` pass |
| P00-02 | Theme: color tokens (Dark mặc định), typography Roboto, dimens (touch 56–72dp), component cơ bản (RailItem, Chip, PrimaryButton, ListRow, GridCard) | UI 02 | Preview 1920×1080 khớp mockup |
| P00-03 | AppScaffold: TopBar + NavRail 9 mục + NavHost với screen placeholder + MiniPlayerBar placeholder; Back rules | D4 | Điều hướng đủ 9 mục |
| P00-04 | Room skeleton toàn bộ bảng 04-DATABASE (entities, DAO rỗng, FK on, `exportSchema=true`), DataStore settings | DB 04 | Schema JSON được export |
| P00-05 | i18n: `values` (EN) + `values-vi`, in-app locale (AppCompat per-app locale) | D3 | Đổi ngôn ngữ không restart thủ công |
| P00-06 | **Diagnostics screen**: ABI, Android/firmware, RAM, danh sách StorageVolume + đường dẫn + read/write test, MediaCodecList (decoder audio/video), export log ra file | Diagnostics P0 | APK chạy trên xe, export được báo cáo |
| P00-07 | **Permission spike**: API 28 READ/WRITE_EXTERNAL, thử đọc/ghi USB qua File API và SAF tree URI; ghi lại USB có expose qua StorageManager không | ST, T01, T20 | Ghi kết quả vào `docs/09-DEVICE-REPORT.md` |
| P00-08 | **Codec spike**: phát 6 file bộ test bắt buộc (MP3, MP4 H264/AAC, M4A, FLAC, WAV, OGG) bằng ExoPlayer đơn giản | T05 | Bảng pass/fail theo thiết bị |
| P00-09 | Kiểm tra phím vô lăng (log KeyEvent/media button), hành vi ACC off/on (process bị kill hay sleep) | CAR, T25 | Ghi vào device report |

Trạng thái 2026-12-05: P00-01..09 đã có source; build, unit test, instrumentation test và emulator API 28 đạt (xem 07-CHANGELOG, 09-DEVICE-REPORT). **Còn thiếu:** chạy trên head unit thật và điền 09-DEVICE-REPORT.

Gate: cài trên Android 9 + head unit; có device report. **Dừng lại review với bạn** trước Phase 01 nếu spike phát hiện USB không truy cập được hoặc codec thiếu (cân nhắc LibVLC).

### Phase 01 — Playback core
| ID | Task | Ref | Done khi |
|---|---|---|---|
| P01-01 | `PlaybackService : MediaSessionService`, ExoPlayer duy nhất, foreground notification, audio attributes media + `handleAudioFocus=true` (một nơi xử lý focus) | CAR-01..08 | Home → audio tiếp tục (T11) |
| P01-02 | `PlaybackStateHolder`: kết nối MediaController async, expose StateFlow (item, position, isPlaying, repeat, shuffle, queue) | Arch | UI không giữ player |
| P01-03 | `QueueManager` thuần Kotlin (không phụ thuộc Android): snapshot, entry ID riêng, play next, add to end, remove, reorder, duplicates | PQ-01..09 | Unit test |
| P01-04 | Shuffle permutation + cursor, repeat off/one/all, Previous theo thứ tự phát, repeat-one chỉ khi tự kết thúc | PB-08..10, T08 | Unit test các tổ hợp |
| P01-05 | Bỏ qua file lỗi, giới hạn lượt thử, dừng + báo lỗi khi tất cả lỗi | PB-12, T09 | Unit + manual |
| P01-06 | Persistence: lưu queue + state trong 1 transaction khi queue đổi; checkpoint position mỗi 5s + khi pause/stop/track change | AR-01..05 | Kill process → khôi phục (T13) |
| P01-07 | Restore khi mở app: chờ mount tối đa 30s, trạng thái "Đang chờ nguồn", không auto-play nếu đã pause | AR-06..09 | T13 |
| P01-08 | Media keys/vô lăng qua MediaSession; xử lý mất nguồn file đang phát → next khả dụng hoặc pause | CAR, T14 | Manual trên xe |
| P01-09 | Màn test tạm: list file cứng + controls để nghiệm thu phase | — | MP3/MP4 phát, navigation không reset |

Trạng thái 2026-12-05: P01-01..09 đã có source (0.1.0-phase01); unit + instrumentation + emulator API 28 đạt (xem 07-CHANGELOG). Thiết kế đã chốt khi làm:
- ExoPlayer chỉ giữ **bài hiện tại**; `PlaybackQueue` (thuần Kotlin, có test) quyết định next/previous/repeat/shuffle. `QueuePlayer` (ForwardingPlayer) đưa next/prev/repeat/shuffle của queue ra MediaSession, nên notification/phím vô lăng/UI đi cùng một luật; queue lớn (10k–50k) không phải đồng bộ vào timeline của player.
- Controller không được `setMediaItems`; UI đổi queue qua custom command `PLAY_SNAPSHOT` / `PLAY_ENTRY`. UI đọc danh sách queue từ `PlaybackSessionState` (cùng process).
- Màn Thư viện tạm của P01-09 đã được thay ở Phase 02; màn Video tạm đã được thay ở Phase 03.
**Còn thiếu:** thử trên head unit (phím vô lăng thật, ACC). Theo dõi unmount chủ động đã làm cùng P02-02.

### Phase 02 — Storage & Library
| ID | Task | Ref | Done khi |
|---|---|---|---|
| P02-01 | `StorageAdapter` interface + capabilities (read/write/rename/delete); impl: FileApi (API 28), MediaStore, SAF tree | Arch | Unit + device |
| P02-02 | `VolumeMonitor`: StorageManager + mount/unmount broadcasts + reconcile on foreground; `storage_devices` với stable_key | ST-03..04, ST-12 | T02 |
| P02-03 | Scanner: enumerate theo lô, bounded IO, batch upsert, cancel, scan_generation; chỉ mark missing sau scan hoàn chỉnh | ST-05..09, T03 | 10k file không duplicate |
| P02-04 | Metadata extractor (MediaMetadataRetriever) lazy; đọc VIDEO_ROTATION, lưu width/height đã xoay; fallback filename; `search_text` chuẩn hóa không dấu + đ | ML, T04 | Unit test normalize |
| P02-05 | Thumbnail: Coil + video frame decoder, disk LRU 256MB, downsample, giới hạn decode video song song | Arch | Cuộn grid mượt |
| P02-06 | Library repository: filter type/source/time, group album/artist/folder, search, sort + tie-break ID, paging | ML-01..10 | T04 |
| P02-07 | Chọn thư mục thủ công (SAF) khi OEM không expose USB; thư mục loại trừ | ST-08, ST-10 | Manual |
| P02-08 | SourceChips ở TopBar: trạng thái thật, chạm để lọc theo nguồn; scan progress | ST | — |

Trạng thái 2026-12-05: P02-01..08 đã có source (0.2.0-phase02); unit + instrumentation + emulator API 28 đạt (xem 07-CHANGELOG). Thiết kế đã chốt khi làm:
- Mỗi volume chỉ quét bằng **một** root: cả volume qua File API (API ≤29) hoặc MediaStore (API 30+) nếu có quyền và volume hiện ra; nếu không thì dùng các thư mục SAF đã chọn của volume đó. Thư mục SAF trên provider OEM có khóa riêng `saf:<authority>:<docId>`.
- Missing chỉ được đặt sau khi liệt kê trọn root (`scan_generation`); unmount chỉ đổi `storage_devices.available`. Thư viện lọc `m.is_available AND s.available`.
- Library dùng `@RawQuery` observable (Room) do `LibraryQueries` (thuần Kotlin, có test) sinh ra; chưa paging.
**Còn thiếu:** đo 10k file + paging; chạy trên head unit (USB thật, MediaStore adapter ở API 30+).

### Phase 03 — Player & screens UI (theo mockup)
| ID | Task | Màn mockup | Ref |
|---|---|---|---|
| P03-01 | Trang chủ: hero, 5 card lối tắt, Phát gần đây (từ play_history), resume | Dashboard.png | UI 02 |
| P03-02 | Thư viện: tabs Tất cả/Video/Audio/Album/Ca sĩ kèm count, search, bộ lọc định dạng/nguồn/thời gian, grid/list, menu ⋮, Play all | Thu_Vien.png | ML, T06–T07 |
| P03-03 | Màn Audio (Split): art, metadata (genre/năm/codec/bitrate), seek, controls, favorite, add-to-queue, info; panel phải Hàng đợi / Thông tin | audio.png | PB, PQ |
| P03-04 | Màn Video (Split): video live Fit giữ tỷ lệ (PB-20), controls, fullscreen; panel phải danh sách video / Thông tin | Video.png | PB, T27 |
| P03-05 | Fullscreen video: Fit mặc định + chuyển Fit/Zoom (không Stretch), overlay tự ẩn 5s, double-tap ±10s, gesture sáng/âm lượng (tắt trong Driving), speed, audio-only, CC/tracks (P1) | — | PB-14/15, UI 02 |
| P03-06 | MiniPlayerBar toàn cục: art/video live, title, shuffle/prev/play/next/repeat, seek, mở queue, expand | tất cả | T10 |
| P03-07 | `PlayerSurfaceHost`: chuyển surface Split ↔ Mini ↔ Fullscreen không tạo lại player, không reset position; khung tính theo `videoSize` + PAR + rotation, Fit/letterbox nền đen ở mọi vị trí, tính lại khi `onVideoSizeChanged` | — | T10, T27 |
| P03-08 | UI states chung: loading, empty, permission required, đang chờ nguồn, scan progress, error/retry | — | UI 02 |
| P03-09 | Responsive 1024×600 (rail thu gọn icon-only, panel phải ẩn thành tab) | — | T22 |

Trạng thái 2026-12-05: P03-01..09 đã có source (0.3.0-phase03); unit + instrumentation + emulator API 28 (1920×1080 và 1024×600) đạt (xem 07-CHANGELOG). Thiết kế đã chốt khi làm:
- Một `TextureView` cho cả activity (`VideoSurfaceHost`), gắn vào MediaController một lần; các `VideoSlot` (Mini/Split/Fullscreen) chỉ mượn view theo độ ưu tiên. Không dùng `PlayerView` (nó tự quản surface/resize mode).
- Toàn màn hình là lớp phủ trong `AppScaffold`, không phải route, để Back/điều hướng không đụng tới surface.
- `NowPlayingViewModel` sống theo activity, dùng chung cho mini bar, Audio, Video, toàn màn hình.
**Còn thiếu:** danh sách "video cùng thư mục" ở panel Video; tắt gesture trong Driving Mode (Phase 05); audio-only, phụ đề/track (P1); ~~màn Lịch sử đầy đủ~~ (xong ở Phase 04); thử trên head unit.

### Phase 04 — Personal library & file ops
| ID | Task | Màn mockup | Ref |
|---|---|---|---|
| P04-01 | Yêu thích: toggle ở player/list/grid, màn Yêu thích (tabs, search, grid/list), giữ khi rút USB | yeu_thich.png | FV-01..06, T15 |
| P04-02 | Playlist: CRUD, grid card (count audio/video), detail panel, Phát tất cả, Xáo trộn, Thêm bài, reorder, xóa nhiều; card "Yêu thích" ảo (A8) | playlist.png | PL-01..05 |
| P04-03 | Queue editor: play next, remove, reorder (drag), save as playlist, clear | audio.png panel | PQ-04..08 |
| P04-04 | Lịch sử: ghi lượt khi nghe ≥30s hoặc hết bài; màn Gần đây / Phát nhiều; xóa lịch sử có xác nhận | (từ Home) | History P1 |
| P04-05 | Thư mục: cây nguồn › thư mục, breadcrumb, bảng file (tên/loại/size/duration), Phát tất cả, Thêm vào hàng đợi, Chọn | Folder Browser.png | ST, ML |
| P04-06 | File op engine: journal pending/committed/failed, khóa file đang phát, conflict (skip/rename, không overwrite), progress + cancel, reconcile sau crash | — | FM-02..11, T18–T19 |
| P04-07 | Quản lý tệp UI: cây + bảng có checkbox, Sao chép/Di chuyển/Đổi tên/Xóa/Thư mục mới, thanh "Đã chọn N tệp" + Phát/Thêm Playlist/Yêu thích, dung lượng volume | File Manager.png | FM, T16–T17 |
| P04-08 | Dialog xóa: phân biệt xóa vật lý vs gỡ khỏi playlist, nêu số file + nguồn; read-only/SAF revoked → disable + hướng dẫn | — | T17, T20 |
| P04-09 | Bookmark video (resume vị trí xem riêng từng video) | — | PB-19 |

Trạng thái 2026-12-05: P04-01..09 đã có source (0.4.0-phase04); unit + instrumentation + emulator API 28 đạt (xem 07-CHANGELOG). Thiết kế đã chốt khi làm:
- File ops đi qua `FsRoot` (File API cho volume ghi được, SAF tree cho thư mục người dùng chọn); đường dẫn tính tương đối theo volume để ID media khớp với scanner. USB trên API 28 chỉ đọc qua java.io → phải chọn thư mục SAF để ghi.
- Trùng tên chỉ có Bỏ qua / Giữ cả hai, không có Ghi đè. Xóa vật lý gỡ media khỏi yêu thích/playlist/bookmark nhưng giữ dòng `media_items` (lịch sử/queue còn tham chiếu).
- Queue/playlist reorder bằng Lên/Xuống trong menu thay cho kéo thả (dễ bấm khi xe chạy).
**Còn thiếu:** kéo thả; lưới ở Quản lý tệp; nhãn "Đã xóa" cho media bị xóa; kiểm tra 1024×600 các màn Phase 04; thử SAF/USB thật trên head unit.

### Phase 05 — Car integration
| ID | Task | Ref |
|---|---|---|
| P05-01 | Audio focus: duck khi chỉ đường, pause khi call/mất focus, resume chỉ khi tạm thời và user chưa pause | CAR-05..08, T12 |
| P05-02 | Driving Mode (D2): layout audio-only, nút lớn, ẩn search phức tạp/file ops/gesture; bật thủ công + tùy chọn tự bật khi mở app | CAR-09, T23 |
| P05-03 | Boot receiver opt-in (mặc định off), resume khi wake/ACC on | AR-07, T25 |
| P05-04 | Day/Night auto theme, Light theme | CAR-10 |
| P05-05 | Screen saver / màn hình đen (mặc định off), nhắc nghỉ ngơi (A6) | P1 |
| P05-06 | Test trên xe, ghi OEM limitations vào device report | T25 |

Trạng thái 2026-12-05: P05-01..05 đã có source (0.5.0-phase05); unit + instrumentation + emulator API 28 đạt (xem 07-CHANGELOG). P05-06 (trên xe) chưa làm. Quyết định đã chốt với người dùng khi làm:
- **D6** — Audio focus: giữ Media3 xử lý (một nơi); "Giảm âm khi chỉ đường" và "Tạm dừng khi có cuộc gọi" luôn bật, hiển thị "Luôn bật", không có công tắc (OS/Media3 không cho tắt mà không tự viết bộ xử lý focus).
- **D7** — Driving Mode: một màn toàn màn hình riêng (ảnh bìa, tên lớn, nút ~130dp, ô phát nhanh Yêu thích/Playlist, nút Thoát); video chỉ phát tiếng; không tìm kiếm/quản lý tệp/cử chỉ.
- Auto theme = night mode hệ thống hoặc ngoài 06:00–18:00. Nhắc nghỉ tính theo thời gian app trên màn hình, nghỉ ≥15 phút thì đếm lại. Chế độ Lái xe là trạng thái của process, không lưu.

### Phase 06 — Settings, backup, release
| ID | Task | Ref |
|---|---|---|
| P06-01 | Settings master-detail: Chung, Phát media, Hiển thị, Lái xe & An toàn, Ngôn ngữ, Thông tin (không có Âm thanh — D1); thêm mục Lưu trữ (thư mục quét/loại trừ, cache, rescan) và Sao lưu, Chẩn đoán | Settings_*.png, UI 02 |
| P06-02 | Backup/restore: JSON versioned (DB app data + settings, không media), validate, transaction, không tin URI grant từ máy khác | T21 |
| P06-03 | Room migration tests, upgrade APK giữ DB | T21 |
| P06-04 | Performance: 10k/50k scan, search <300ms, PSS, startup; 24h soak | T24 |
| P06-05 | Release signing (keystore ngoài repo), versionCode, R8/minify, APK release | README |
| P06-06 | Full regression T01–T26, cập nhật changelog | Test plan |

Trạng thái 2026-12-11: P06-01, P06-02, P06-05 đã có source; P06-03 (migration test có sẵn, schema vẫn v2) và P06-04 (đo tìm kiếm 10k trên emulator) làm một phần. **Còn thiếu:** tạo keystore release thật, 50k file, PSS/startup, soak 24h, regression T01–T26 trên head unit.

## 5. Thứ tự và phụ thuộc
P00 → P01 → P02 → P03 → P04 → P05 → P06. Có thể làm song song P03-01/02 (UI tĩnh với fake repository) trong lúc P02 hoàn thiện. P01-03/04 (queue) viết test-first vì là logic rủi ro nhất. Không ước lượng lịch trước khi có kết quả spike P00.

## 6. Còn mở
- Model/firmware head unit cụ thể (cần cho P00-06..09).
- Head unit có ADB không (ảnh hưởng vòng lặp dev).
