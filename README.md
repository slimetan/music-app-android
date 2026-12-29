# Music

> Cập nhật: 2026-12-29 (Phase 07)

App nghe nhạc trong máy cho Android 14 trở lên. Không quảng cáo. Mạng chỉ dùng để xem và tải bản mới của app. Đã thử trên Galaxy S23 Ultra.

**Tải:** file APK ở mục [Releases](https://github.com/slimetan/music-app-android/releases/latest). Điện thoại sẽ hỏi cho phép cài app từ nguồn ngoài.

Tác giả: [Slimetan](https://slimetan.3ktan.com)

## Tính năng
- Danh sách bài, tìm không dấu, 4 cách sắp xếp, dải chữ cái (từ 40 bài), Yêu thích, Thư mục.
- Trình phát: tua, trộn, lặp, danh sách chờ; điều khiển từ thông báo, màn hình khoá, tai nghe.
- Nền đen hoặc ảnh riêng, chỉnh độ tối và độ mờ. Đổi được tên hiển thị ở đầu app.
- Widget 4×2 và 4×1, phát được cả khi app đã đóng. Nền widget là ảnh bìa của bài, bài không có ảnh bìa thì theo nền trong Cài đặt; độ tối và độ mờ theo Cài đặt.
- Ẩn tệp dưới 30 giây, file ghi âm, chuông / thông báo; cho hiện lại từng tệp ở Cài đặt › Thư viện.
- Xoá: giữ 1 bài để chọn nhiều, hoặc nút thùng rác ở trình phát. Bài nằm trong Thùng rác 30 giây (`TRASH_MS`) rồi bị xoá hẳn khỏi máy, khôi phục được trước lúc đó.
- Tự cập nhật: mở app mà GitHub có bản mới thì đầu màn hình hiện «Có bản …, bấm để cập nhật». Android hỏi lại trước khi cài; lần đầu phải cho phép Music cài app.

## Mã nguồn (`app/src/main/java/com/tantan/music_app/`)
| File | Việc |
|---|---|
| `Track.kt` | Luật lọc, làm gọn tên, sắp xếp, độ tối tự động. Không phụ thuộc Android, có unit test |
| `Library.kt` | Đọc MediaStore |
| `Store.kt` | Cài đặt, yêu thích, danh sách chờ, bài đang phát; tự cập nhật widget |
| `PlaybackService.kt` | Nơi duy nhất giữ trạng thái phát |
| `PlayerState.kt` | Trạng thái phát cho Compose |
| `MusicApp.kt`, `PlayerScreen.kt`, `SettingsScreen.kt`, `Components.kt` | Giao diện |
| `Trash.kt`, `TrashScreen.kt` | Thùng rác: lúc chờ tệp vẫn nằm nguyên chỗ, chỉ bị ẩn |
| `Updater.kt` | Xem, tải, cài bản mới từ GitHub Releases |
| `Background.kt`, `MusicWidget.kt` | Ảnh nền, widget |

Thư mục ghi âm riêng của hãng: thêm vào `recording_folders` trong `res/values/values.xml`.

## Quyền
- Đọc nhạc: bắt buộc.
- «Truy cập tất cả tệp»: chỉ cần khi xoá, để app tự xoá đúng giờ mà Android không hỏi từng lần. Không bật thì các phần khác vẫn chạy.
- Internet và «Cài ứng dụng không rõ nguồn gốc»: chỉ để tự cập nhật.

## Build
Cần JDK đi kèm Android Studio (`JAVA_HOME` trỏ tới thư mục `jbr`). Viết bằng Kotlin + Compose, phát bằng Media3, widget bằng Glance.
```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```
- Luôn thử bằng bản **release**: R8 từng cắt nhầm lớp của WorkManager làm app sập và widget kẹt, bản debug không lộ lỗi. Luật giữ lớp ở `app/proguard-rules.pro`.
- Phát hành: tag `v<versionName>`, file đính kèm tên `music-<versionName>.apk`, `versionCode` phải tăng; sai thì bản cũ không tự cập nhật được.
- Bản release ký bằng khoá debug của máy build. Tự build thì phải gỡ bản tải từ Releases mới cài được.
