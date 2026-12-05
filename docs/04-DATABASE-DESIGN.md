# Database — logical schema V1.0
Room SQLite, FK enabled, migrations có test; không destructive migration. ID INTEGER PK trừ khi ghi khác. Timestamp epoch ms. Không lưu binary media.

| Table | Columns chính |
|---|---|
| storage_devices | id, stable_key UNIQUE, volume_uuid nullable, label, mount_path nullable, available, last_seen |
| scan_directories | id, storage_id FK, tree_uri, relative_path, enabled |
| excluded_directories | id, storage_id FK, relative_path |
| media_items | id, storage_id FK, relative_path, content_uri, file_name, media_type, extension, mime_type, title, artist, album, genre, duration_ms, file_size, modified_at, width, height, rotation_degrees (0/90/180/270, PB-20; width/height lưu kích thước đã xoay để hiển thị), bitrate, sample_rate, thumbnail_path, fingerprint nullable, is_available, missing_reason, search_text, scan_generation, created_at, updated_at |
| favorites | media_id PK/FK, added_at |
| playlists | id, name, created_at, updated_at |
| playlist_items | id, playlist_id FK, media_id FK, position |
| playback_queue | id (entry ID), media_id FK, position, shuffle_order |
| playback_state | singleton id=1, current_entry_id nullable, position_ms, play_when_ready, repeat_mode, shuffle_enabled, queue_revision, updated_at |
| play_history | id, media_id FK, played_at, listened_ms |
| video_bookmarks | media_id PK/FK, position_ms, updated_at |
| file_operation_journal | id, operation, source_uri, destination_uri, media_id nullable, state, error, updated_at |

## Indexes and constraints
UNIQUE media_items(storage_id,relative_path) nếu adapter có path ổn định; URI/document identity bổ sung khi không có path. Index media_type/is_available, storage_id/is_available, artist, album, created_at, title, playlist_items(playlist_id,position), play_history(media_id,played_at). Queue position và shuffle_order unique; reorder transaction tránh collision. Search normalized text: LIKE escaped substring cho MVP, benchmark 10k/50k; cân nhắc FTS nếu cần (không giả định index B-tree tăng tốc leading wildcard).

## Relationships and identity
Storage 1:N media; media 1:0..1 favorite; playlist N:M media qua entries; queue N:1 media; history N:1 media. Playlist deletion cascade entries, không cascade media. Media missing giữ row, không hard delete khi còn reference. Stable key ưu tiên volume UUID + adapter identity; relative path/size/mtime/fingerprint hỗ trợ reconcile, không tự merge nếu mơ hồ. Rename/move trong app giữ media ID, copy tạo mới. Queue + state commit cùng transaction; checkpoint không ghi lại toàn bộ queue mỗi 5s. Backup schema versioned, validate trước restore, transaction, không tin URI grant từ máy khác. DataStore giữ UI preferences, không chứa queue.
