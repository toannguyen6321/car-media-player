# Roadmap — V1.0
Mọi phase hiện chưa triển khai. Mỗi phase cần source, APK test, changelog và kết quả test; không đánh dấu done nếu chưa nghiệm thu.

| Phase | Deliverable | Gate |
|---|---|---|
| 00 Foundation | Gradle wrapper, Kotlin/Compose, theme, navigation, Room/DataStore, diagnostics, permission spike | Build debug, cài Android 9; ghi ABI/codec/USB và quyền đọc/ghi thực tế |
| 01 Playback | Service, Media3, queue, shuffle/repeat, checkpoint, notification | MP3/MP4 chạy, navigation không reset, resume và media keys cơ bản |
| 02 Storage/Library | Adapters, scan, metadata, thumbnails, filters/search/group | USB mount/unmount, 10k file, không mất favorites offline |
| 03 Player UI | Home, Audio/Video, Split/Mini live, fullscreen, responsive | Một player, đổi layout không reset, kiểm tra 1920×1080 |
| 04 Personal library & file ops | Favorites, playlist, history, queue editor, file CRUD/copy/move | Xác nhận delete, quyền ghi, cancel/crash reconcile, giữ liên kết |
| 05 Car integration | Audio focus, boot/sleep, steering, driving, screen saver | Test trên xe; ghi rõ OEM limitations |
| 06 Release | i18n, settings, backup/restore, performance, signed APK | Regression, 24h soak, backup, release upgrade giữ DB |

P2 backlog: LibVLC nếu cần, M3U, smart playlist, duplicate detection, gapless/crossfade, widget, MCU riêng. EQ loại khỏi V1.0. Ưu tiên kiểm chứng storage/codec sớm ở Phase 00 trước khi đầu tư UI. Không ước lượng lịch khi chưa có kết quả spike.
