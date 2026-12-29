# Nhật ký

## 1.5.1 (Phase 08)
- Sửa: app nằm sẵn trong bộ nhớ hoặc được Android khôi phục thì không xem bản mới. Giờ xem mỗi lần mở app.

## 1.5 (Phase 06, 07)
- Cài đặt chia thành trang con: Giao diện, Thư viện, Thùng rác, Thông tin. Thanh độ tối và độ mờ luôn hiện, vì widget cũng dùng.
- Nền widget là ảnh bìa của bài đang phát; bài không có ảnh bìa thì dùng nền trong Cài đặt.
- Độ tối và độ mờ của widget theo 2 thanh trong Cài đặt (trước đây cố định).

## 1.4 (Phase 05)
- Tự cập nhật từ GitHub Releases: có bản mới thì báo ở đầu màn hình chính, bấm để tải và cài. Thêm quyền Internet và quyền cài app.

## 1.3 (Phase 04)
- Bỏ nền hoàng hôn; mặc định là nền đen. Biểu tượng app đổi theo.
- Tên app là «Music». Cài đặt có ô đổi tên hiển thị: tối đa 30 ký tự, tự bỏ xuống dòng, ký tự điều khiển và ký tự đảo chiều chữ.
- Cài đặt có mục Thông tin: tác giả, mã nguồn (bấm để mở), phiên bản.

## 1.2 (Phase 03): sửa lỗi sau khi rà code
- Ảnh nền panorama không còn làm app sập; app đang kẹt sập vì ảnh cũ tự mở lại được (nền đen, chọn lại ảnh).
- Dải chữ cái chạy lại sau khi xoá bài, chạm lại cùng chữ cũng nhảy.
- Xoá bài khi đang trộn: giữ nguyên thứ tự và lịch sử «Bài trước».
- Thanh tua không giật về chỗ cũ khi thả tay.
- Hàng chờ nhiều tệp hỏng: bấm phát lại thì thử tiếp.
- Tên dạng «AC_DC-Thunder1990» không bị cắt nhầm.
- Điều kiện xoá tệp có unit test; widget đọc ảnh nền bản thu nhỏ; lưu cài đặt chỉ ở luồng chính.

## 1.1 (Phase 02)
- Giữ 1 bài để chọn nhiều và xoá; nút thùng rác ở góc trên phải trình phát; đều hỏi xác nhận.
- Cài đặt › Thùng rác: đếm ngược 30 giây, khôi phục từng bài. App đã đóng thì job hệ thống xoá, trễ thêm 5-10 giây (đo trên giả lập).
- Thêm quyền «Truy cập tất cả tệp», hỏi ở lần xoá đầu tiên.

## 1.0 (Phase 01)
- Bản đầu: thư viện + bộ lọc, trình phát, nền, widget.
- Thử trên S23 Ultra (Android 16): widget phát lại khi tiến trình app đã chết, phím tai nghe, tắt màn hình vẫn phát, cuộn 710 bài giật 0,75% khung.
