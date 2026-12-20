# Chính sách Quyền riêng tư (Privacy Policy) - SnapTask

**Cập nhật lần cuối:** 21/12/2026  
**Ứng dụng:** SnapTask (`com.snaptask.app`) · Phiên bản `3.9.0`  
**Trang HTML công khai (Play Console):** [`docs/privacy-policy.html`](docs/privacy-policy.html)

---

## Phần Tiếng Việt

### 1. Nguyên tắc cốt lõi: 100% Ngoại tuyến (Offline-First)
SnapTask là ứng dụng quản lý công việc bằng hình ảnh và ghi chú chạy hoàn toàn cục bộ trên thiết bị của bạn.
- **Không cần tài khoản**, không đăng nhập.
- **Không yêu cầu quyền Internet (`android.permission.INTERNET`)**.
- **Không thu thập, không theo dõi, không phân tích hành vi (analytics)** và **không chia sẻ dữ liệu** với bất kỳ máy chủ hay bên thứ ba nào.

### 2. Lưu trữ dữ liệu & Sao lưu mã hóa cục bộ
Toàn bộ ghi chú công việc, thư mục, cài đặt cá nhân, lịch nhắc và ảnh chụp Trước / Sau đều được lưu trong bộ nhớ riêng tư (sandbox) của ứng dụng trên thiết bị (`filesDir/snaps/`, cơ sở dữ liệu SQLite Room nội bộ và `SharedPreferences`).
- Dữ liệu **không** tự động đồng bộ hay tải lên đám mây (`android:allowBackup="false"` và đã tắt sao lưu đám mây trong `data_extraction_rules.xml`).
- Ảnh chụp từ CameraX hoặc ảnh chọn từ thư viện được nén sang định dạng WebP mới, loại bỏ siêu dữ liệu EXIF nhạy cảm (bao gồm tọa độ GPS nếu có) trước khi lưu và chia sẻ.
- Bạn toàn quyền xuất tệp sao lưu `.zip` hoặc tệp mã hóa mật khẩu `.stbk` (AES-256-GCM + PBKDF2) sang thư mục bạn chọn và khôi phục bất cứ lúc nào trong mục **Thư mục**.

### 3. Giải thích các quyền hệ thống được sử dụng
- **Máy ảnh (`CAMERA`)**: Dùng để chụp ảnh hiện trạng (Ảnh Trước) và ảnh kết quả hoàn thành (Ảnh Sau), bao gồm thao tác nhanh từ Cài đặt nhanh (Quick Settings Tile) và Lối tắt (App Shortcuts). Bạn vẫn có thể tạo ghi chú văn bản hoặc chọn ảnh từ thư viện mà không cần cấp quyền máy ảnh.
- **Thông báo (`POST_NOTIFICATIONS`)**: Dùng để hiển thị nhắc việc đúng lịch bạn tự đặt (Android 13+).
- **Lịch nhắc chính xác (`SCHEDULE_EXACT_ALARM`)**: Tùy chọn giúp nhắc việc đổ chuông đúng giây bạn hẹn (Android 12+). Nếu chưa cấp, ứng dụng tự hạ về lịch nhắc tiêu chuẩn an toàn.
- **Hiển thị toàn màn hình (`USE_FULL_SCREEN_INTENT`)**: Dùng riêng cho chế độ **Báo thức lớn** do bạn tự bật trên từng công việc.
- **Khởi động lại (`RECEIVE_BOOT_COMPLETED`)**: Tự động khôi phục các lịch nhắc việc đang chờ sau khi bạn khởi động lại điện thoại.
- **Rung (`VIBRATE`)**: Dùng cho phản hồi xúc giác (haptics) và rung khi đến giờ nhắc việc.

### 4. Xóa dữ liệu
Khi bạn xóa công việc trong ứng dụng, bản ghi và toàn bộ ảnh liên quan được xóa khỏi bộ nhớ thiết bị. Gỡ cài đặt SnapTask sẽ xóa vĩnh viễn toàn bộ dữ liệu cục bộ của ứng dụng.

---

## English Summary

SnapTask (`com.snaptask.app`) is 100% offline-first and requests **no `INTERNET` permission**. No personal data, analytics, crash telemetry, or photos ever leave your device unless you explicitly export a local backup (`.zip` or AES-256-GCM encrypted `.stbk`) or share a generated Before / After / Weekly Recap poster using Android’s system share sheet. Captured and imported images are stripped of sensitive EXIF metadata (including GPS coordinates) when encoded to WebP inside the app sandbox. Uninstalling SnapTask removes all local data permanently.

### Contact
GitHub Issues: https://github.com/nguyenvanhoanglong478-source/snaptask-android/issues
