# Chính sách Quyền riêng tư (Privacy Policy) - SnapTask

**Cập nhật lần cuối:** 15/12/2026
**Ứng dụng:** SnapTask (`com.snaptask.app`)

## 1. Nguyên tắc cốt lõi: 100% Ngoại tuyến (Offline-First)
SnapTask là ứng dụng quản lý công việc bằng hình ảnh và ghi chú chạy hoàn toàn cục bộ trên thiết bị của bạn.
- **Không cần tài khoản**, không đăng nhập.
- **Không yêu cầu quyền Internet (`android.permission.INTERNET`)**.
- **Không thu thập, không theo dõi, không phân tích hành vi (analytics)** và **không chia sẻ dữ liệu** với bất kỳ máy chủ hay bên thứ ba nào.

## 2. Dữ liệu được lưu trữ ở đâu?
Toàn bộ ghi chú công việc, thư mục, lịch nhắc và ảnh chụp Trước / Sau đều được lưu trong thư mục riêng tư (sandbox) của ứng dụng trên thiết bị (`filesDir/snaps/`, cơ sở dữ liệu SQLite nội bộ và SharedPreferences).
- Dữ liệu không tự động tải lên đám mây (`android:allowBackup="false"` và tắt sao lưu đám mây trong `data_extraction_rules.xml`).
- Ảnh chụp từ CameraX hoặc ảnh chọn từ thư viện được nén lại sang định dạng WebP mới, loại bỏ siêu dữ liệu EXIF nhạy cảm (bao gồm tọa độ GPS nếu có) trước khi lưu và chia sẻ.
- Bạn toàn quyền xuất bản sao lưu (`.zip`) sang vị trí do bạn tự chọn trên máy hoặc khôi phục lại bất cứ lúc nào trong mục **Thư mục**.

## 3. Giải thích các quyền hệ thống được sử dụng
- **Máy ảnh (`CAMERA`)**: Dùng để chụp ảnh công việc (Ảnh Trước) và ảnh xác nhận hoàn thành (Ảnh Sau). Bạn vẫn có thể tạo ghi chú văn bản hoặc chọn ảnh từ thư viện mà không cần cấp quyền máy ảnh.
- **Thông báo (`POST_NOTIFICATIONS`)**: Dùng để hiển thị nhắc việc theo thời gian bạn tự đặt (Android 13+).
- **Lịch nhắc chính xác (`SCHEDULE_EXACT_ALARM`)**: Tùy chọn giúp nhắc việc đổ chuông đúng giờ bạn hẹn (Android 12+). Nếu không cấp, ứng dụng tự hạ về lịch nhắc tiêu chuẩn an toàn.
- **Rung (`VIBRATE`)**: Dùng cho phản hồi xúc giác khi bấm nút và rung khi đến giờ nhắc việc.
- **Khởi động lại (`RECEIVE_BOOT_COMPLETED`)**: Tự động khôi phục các lịch nhắc việc đang chờ sau khi bạn khởi động lại điện thoại.

## 4. Xóa dữ liệu
Khi bạn xóa một công việc trong ứng dụng, bản ghi và toàn bộ ảnh liên quan được xóa khỏi bộ nhớ thiết bị. Gỡ cài đặt SnapTask sẽ xóa vĩnh viễn toàn bộ dữ liệu cục bộ của ứng dụng.

## 5. Liên hệ
Nếu bạn có câu hỏi hoặc góp ý về quyền riêng tư, vui lòng mở issue tại kho mã nguồn chính thức:
https://github.com/nguyenvanhoanglong478-source/snaptask-android/issues
