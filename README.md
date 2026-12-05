# Car Media Player
Ứng dụng Android offline cho màn hình ô tô. Baseline V1.0, hiện là bộ tài liệu chuẩn bị triển khai, chưa có source Android hoặc APK.

## Documents
- [Functional specification](docs/01-FUNCTIONAL-SPEC.md)
- [UI/UX](docs/02-UI-UX-DESIGN.md)
- [Architecture](docs/03-TECHNICAL-ARCHITECTURE.md)
- [Database](docs/04-DATABASE-DESIGN.md)
- [Roadmap](docs/05-DEVELOPMENT-ROADMAP.md)
- [Test plan](docs/06-TEST-PLAN.md)
- [Changelog](docs/07-CHANGELOG.md)
- [Implementation plan](docs/08-IMPLEMENTATION-PLAN.md)
- [Device report (Phase 00 spike)](docs/09-DEVICE-REPORT.md)
- Bản review dạng HTML (mở bằng trình duyệt): [Kiến trúc](docs/review/architecture.html) · [Tính năng](docs/review/features.html)

## Trạng thái
Phase 00 (khung app + màn Chẩn đoán để kiểm chứng trên xe) đã có source và chạy trên emulator Android 9. Bước tiếp theo: cài APK lên head unit, làm theo [docs/09-DEVICE-REPORT.md](docs/09-DEVICE-REPORT.md).

## Build nhanh
Cần Android SDK (platform 35) và JDK 17. Tạo `local.properties` với `sdk.dir=...` (file này không commit), rồi:
```
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```
APK: `app\build\outputs\apk\debug\app-debug.apk`. Trong app: Cài đặt › Thông tin › Chẩn đoán.

## Chuẩn bị Phase 00 trên Windows (ghi chú gốc)
Cài Android Studio, SDK Platform 28 để test emulator và compile SDK tương thích AGP đã chọn, SDK Platform Tools, Build Tools. Dùng JDK tương thích AGP (ưu tiên embedded JDK). Tạo Empty Activity Compose Kotlin, minSdk 28, package tạm com.carmedia.player, Git repo local. Chọn bộ version Kotlin/AGP/Compose/Media3/Room tương thích và khóa trong version catalog; chưa chốt version ở tài liệu này.

Sau khi source và Gradle wrapper được tạo, lệnh dự kiến:
```
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
Nếu head unit không hỗ trợ ADB, copy APK qua USB và cài thủ công sau khi cấp quyền cài từ nguồn tương ứng. Không bật debug khi không cần. Release dùng keystore riêng, backup an toàn, không commit mật khẩu/key; giữ cùng signing key để update.

## Open decisions / blockers
Model, CPU/GPU, ABI, firmware, quyền USB ghi, codec, phím vô lăng, ACC/boot chưa xác minh. UI wireframe, schema, package, performance target, repeat-all shuffle permutation, defaults và phạm vi file ops mở rộng là đề xuất triển khai. Không có EQ. Không có cam kết mọi codec hoặc mọi ổ USB. Bước tiếp theo Phase 00: source skeleton và APK diagnostics để kiểm chứng trên xe.
