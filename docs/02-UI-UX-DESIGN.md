# UI/UX — V1.0
Landscape responsive, thiết kế tham chiếu 1920×1080, dùng dp/sp và window insets, kiểm tra mật độ thực tế. Font Roboto (Regular/Medium/Bold, nhúng trong app), mặc định chữ Regular; Medium cho tiêu đề màn hình/mục, bài đang phát, đồng hồ; Bold chỉ cho hero. Cỡ chữ (tham chiếu 1280×720dp): headline 22–24sp, title 16–19sp, body 13–16sp, label 12–15sp. Material icons, vùng chạm >=48dp, ưu tiên 56–72dp. Dark #10141C, surface #1B2330, primary #397FF0, active #6EB6FF, text #F3F6FC, secondary #98A5B8, favorite #F16C83. Light/Auto P1. Không EQ.

| Screen | Layout / behavior |
|---|---|
| Home | Rail trái; resume card, audio/video/favorites/playlists, nguồn, gần đây |
| Library | Filter type/source/group, search, sort, list/grid, play all, menu file |
| Audio | Album art trái, metadata/seek/controls phải; favorite, queue, library |
| Video | Fullscreen Fit mặc định giữ tỷ lệ gốc (PB-20), viền đen phần thừa; overlay title, seek, controls, CC, tracks, chế độ hiển thị Fit/Zoom (không có Stretch), speed, audio-only; tự ẩn 5s |
| Split | Player trái 40%, list phải 60%; video live, audio art; không reset player |
| Mini | Library toàn vùng, thanh dưới chứa video live 16:9 nhỏ hoặc album art, title, prev/play/next/favorite, expand |
| Folders | Nguồn > cây thư mục > files; breadcrumb; menu rename/delete/copy/move/mkdir |
| Favorites | Library với phạm vi favorites; offline indicator |
| Playlists | Grid/list playlist, CRUD, detail, reorder |
| Queue | Highlight entry hiện tại, play next, remove, reorder, save |
| History | Recent, most played, clear history confirmation |
| Settings | Appearance, Playback, Storage, File management, Backup, Diagnostics |
| Driving | Audio-only, chữ/nút lớn, không tìm kiếm phức tạp |

Rail: Home/Library/Folders/Favorites/Playlists/History/Settings. Player và Queue mở từ controls. Back đóng dialog/overlay trước, quay về screen trước, không stop playback. Chuyển Split/Mini bằng nút trực tiếp, default Split, lưu lựa chọn. Khi chọn video trong library giữ layout hiện tại, mở fullscreen bằng expand. Mọi khung video (Split, Mini 16:9, fullscreen) là letterbox/pillarbox nền đen: video dọc trong khung ngang hiển thị full chiều cao, trống 2 bên; không crop/méo ở Split và Mini. Thumbnail trong grid/list được phép center-crop vì không phải khung phát. Mini live chỉ trong app; khi background tiếp tục audio, không overlay hệ thống mặc định. Dùng một video surface tại một thời điểm. Không tạo player mới khi chuyển UI.

## Wireframe tham chiếu
```
+------+----------------------------------------------------------+
| Rail | Library                 USB 1        Split / Mini        |
| Home | +----------------------+--------------------------------+ |
| Lib  | | Video live / Art     | All / Audio / Video    Heart   | |
| Dir  | |                      | Search          Source / Sort  | |
| Fav  | | Title / Artist       | Thumbnail  Title      05:26   | |
| List | | Seek 02:15 / 05:26   | Thumbnail  Title      04:32   | |
| Hist | | Prev  Pause  Next    | Thumbnail  Title      06:15   | |
| Set  | | Shuffle Repeat Fav  | Play all / Queue               | |
|      | +----------------------+--------------------------------+ |
+------+----------------------------------------------------------+
```

## Settings defaults
Vietnamese nếu locale vi, English fallback; Dark; startup last; Split; live mini; exact resume; auto scan; skip errors; duck on; gestures on (disable in driving); auto boot off; cache 256MB; screen saver off. Settings lưu DataStore. Video gesture: tap overlay, double tap seek ±10s, vertical left brightness window/right volume; disable tùy chọn. Trạng thái UI: loading, empty, permission required, offline, scan progress, error/retry. Favorite và playing có icon/text ngoài màu. File delete dialog phân biệt xóa vật lý và remove playlist; progress/cancel và báo kết quả từng file. Dịch toàn bộ strings, không hardcode, kiểm tra text dài tiếng Việt.
