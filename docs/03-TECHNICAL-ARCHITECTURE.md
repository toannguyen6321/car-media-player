# Technical architecture — V1.0
Kotlin Native, Jetpack Compose, Media3 ExoPlayer + MediaSessionService, Room, DataStore, Coroutines/Flow, Coil, Hilt (đề xuất), Gradle Kotlin DSL. Một module app, package tạm com.carmedia.player. minSdk 28; compile/target SDK và phiên bản dependency chốt tại Phase 00 theo bộ tương thích, không giả định bản mới nhất. JDK 17 hoặc phiên bản AGP yêu cầu; Gradle wrapper được commit. Không Internet permission nếu không có nhu cầu.

```
UI Compose -> ViewModel -> Use cases -> MediaController -> MediaSessionService -> ExoPlayer
                        -> Repository -> Room / DataStore
                        -> Storage adapters -> MediaStore / SAF / File API
                        -> Scanner / Metadata / Thumbnail cache
```
Video aspect (PB-20): khung video tính kích thước từ `Player.videoSize` (width, height, pixelWidthHeightRatio) và resize theo Fit (Media3 `RESIZE_MODE_FIT` hoặc Compose `ContentScale.Fit`); Zoom = `RESIZE_MODE_ZOOM`; không dùng `RESIZE_MODE_FILL`. Rotation: ưu tiên SurfaceView (decoder áp rotation); nếu dùng TextureView phải áp `unappliedRotationDegrees`. Lắng nghe `onVideoSizeChanged` để tính lại khi đổi bài hoặc stream đổi độ phân giải. Nền khung đen. Service sở hữu duy nhất player, queue và playback state. Activity chỉ attach/detach surface, không release engine khi navigation. MediaController kết nối async; lifecycle-aware state collection; service foreground notification theo phiên bản Android. Audio focus qua Media3 hoặc một lớp điều phối duy nhất, không xử lý trùng. Media button chuẩn; MCU riêng ngoài scope. Boot receiver opt-in, không bypass giới hạn OS; resume khi mở app là fallback.

## Storage adapters
API 28: READ/WRITE_EXTERNAL_STORAGE runtime khi cần; truy cập path chỉ khi OS cho phép. API 29+: scoped storage theo target, MediaStore và SAF; API 33+: READ_MEDIA_AUDIO/VIDEO khi phù hợp. SAF tree URI persisted grants; không giả định truy cập root mọi volume. MediaStore write/delete consent theo phiên bản; không yêu cầu MANAGE_EXTERNAL_STORAGE mặc định. Volume detection StorageManager + mount events + reconcile khi foreground. USB OEM có thể không expose volume; cho phép chọn folder thủ công. Không dùng USB raw protocol trừ khi có yêu cầu riêng.

Scanner enumerate trước, metadata/thumbnail lazy; bounded IO concurrency, batch upsert, cancellation; scan generation để không đánh dấu missing khi lỗi. Thumbnail disk LRU 256MB, memory bounded, downsample, không decode video đồng thời nhiều ô. File operations qua adapter capabilities, journal pending/committed/failed, reconcile crash; cross-volume copy verify rồi delete, không đảm bảo atomic trên SAF.

## Source packages
core/{model,util}, data/{database,repository,scanner,storage,metadata}, domain/usecase, playback/{engine,service,queue,session}, ui/{home,player,library,folder,favorites,playlist,history,settings,components,theme}, receiver, di. res/values và values-vi; test, androidTest. PlaybackEngine interface tối giản; LibVLC chỉ cân nhắc sau test codec.

## Performance targets (chưa benchmark)
Cold cache startup <2s, UI transition <200ms, indexed search <300ms, local start <1s thông thường, 10k files bắt buộc/50k stress, PSS audio <150MB/video 1080p <300MB, 24h soak, resume checkpoint mỗi 5s (seek và crash có thể sai lệch thêm). Đo trên head unit thật. Không khẳng định hỗ trợ codec/USB/ACC khi chưa thử.
