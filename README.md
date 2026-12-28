# Slimetan Music (`music_app`)

> Cập nhật: 2026-12-28 (Phase 01)

App nghe nhạc trong máy cho S23 Ultra và ROG Phone 6. Kotlin + Compose, phát bằng Media3, widget bằng Glance. Không quảng cáo, không xin quyền Internet.

## Tính năng
- Danh sách bài, tìm không dấu, 4 cách sắp xếp, dải chữ cái (từ 40 bài), Yêu thích, Thư mục.
- Trình phát: tua, trộn, lặp, danh sách chờ; điều khiển từ thông báo, màn hình khoá, tai nghe.
- Nền: hoàng hôn, ảnh riêng, không nền; chỉnh độ tối và độ mờ.
- Widget 4×2 và 4×1, phát được cả khi app đã đóng.
- Ẩn tệp dưới 30 giây, file ghi âm, chuông / thông báo. Không xoá gì, cho hiện lại từng tệp ở Cài đặt.

## Mã nguồn (`app/src/main/java/com/tantan/music_app/`)
| File | Việc |
|---|---|
| `Track.kt` | Luật lọc, làm gọn tên, sắp xếp, độ tối tự động. Không phụ thuộc Android, có unit test |
| `Library.kt` | Đọc MediaStore |
| `Store.kt` | Cài đặt, yêu thích, danh sách chờ, bài đang phát; tự cập nhật widget |
| `PlaybackService.kt` | Nơi duy nhất giữ trạng thái phát |
| `PlayerState.kt` | Trạng thái phát cho Compose |
| `MusicApp.kt`, `PlayerScreen.kt`, `SettingsScreen.kt`, `Components.kt` | Giao diện |
| `Background.kt`, `MusicWidget.kt` | Ảnh nền, widget |

Thư mục ghi âm riêng của hãng: thêm vào `recording_folders` trong `res/values/values.xml`.

## Build
JAVA_HOME = `C:\Program Files\Android\Android Studio\jbr`
```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
adb install --user 0 -r app/build/outputs/apk/release/app-release.apk
```
- Luôn thử bằng bản **release**: R8 từng cắt nhầm lớp của WorkManager làm app sập và widget kẹt, bản debug không lộ lỗi. Luật giữ lớp ở `app/proguard-rules.pro`.
- Bản release ký bằng khoá debug của PC này. Build ở PC khác thì phải gỡ app cũ mới cài được.
