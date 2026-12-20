# SnapTask — Hồ sơ Phát hành Google Play (Tiếng Việt)

## 1. Tên ứng dụng (tối đa 30 ký tự)
`SnapTask: Ghi chú & Ảnh việc` *(28 ký tự)*

## 2. Mô tả ngắn (tối đa 80 ký tự)
`Chụp nhanh việc cần làm, đối chiếu Trước / Sau & nhắc hẹn ngoại tuyến 100%.` *(77 ký tự)*

## 3. Mô tả đầy đủ (tối đa 4000 ký tự)
SnapTask là ứng dụng quản lý công việc trực quan dành cho người thích thao tác siêu nhanh: mở app lên là thấy máy ảnh để chụp ngay góc cần dọn, tài liệu cần xử lý hay việc cần làm trong ngày, kèm ảnh kết quả **Trước / Sau** và bộ lịch nhắc thông minh.

**ĐIỂM NỔI BẬT:**
- **Chụp việc 1 chạm & Ghi chú nhanh:** Mở thẳng máy ảnh, chọn từ thư viện hoặc tạo ghi chú chữ kèm danh sách bước nhỏ ngay trong vài giây.
- **Đối chiếu Trước / Sau (Before / After):** Chụp ảnh kết quả với lớp gióng góc mờ, xem lại bằng chế độ tách đôi (Split), cạnh nhau (Side by Side) hoặc lật thẻ (Flip), và xuất poster chia sẻ sắc nét.
- **Gọn nhẹ & Chuẩn mực ngay cả trên máy RAM 1GB–3GB:** Tối ưu giải mã RGB_565, tự chọn chất lượng nén WebP (*Gọn / Cân bằng / Nét*), chạy mượt không giật lag.
- **Nhắc việc & Báo thức linh hoạt:** Hỗ trợ thông báo nhẹ, báo thức lớn, lặp lại theo *Hằng ngày, Ngày làm việc (T2–T6), Mỗi 3 ngày, Hằng tuần, Hằng tháng*, và báo lại nhanh `10p / 30p / 1g`.
- **Quản lý toàn diện:** Trang *Hôm nay* (hỗ trợ chọn hàng loạt), *Lịch & Bản đồ nhiệt (Heatmap)* 12 tuần, *Bảng tiến độ (Kanban)*, *Tổng kết tuần* có xuất poster, và 3 *Widget màn hình chính*.
- **Lối tắt nhanh:** Hỗ trợ Android Quick Settings Tile (kéo thanh trạng thái để chụp ngay) và App Shortcuts từ biểu tượng app.
- **100% Ngoại tuyến & Riêng tư tuyệt đối:** Không tài khoản, không quyền Internet, tự xóa GPS EXIF khi nén ảnh, hỗ trợ sao lưu cục bộ `.zip` hoặc mã hóa AES-256-GCM `.stbk`.

## 4. Ghi chú phát hành v3.9.0 (`versionCode = 30`, <= 500 ký tự)
• Cài đặt gọn trong Thư mục: chọn ngôn ngữ Việt/Anh, màn hình khởi động, độ nén ảnh, phản hồi rung và báo lại mặc định.
• Hỗ trợ thêm hoặc chụp lại ảnh Trước cho cả ghi chú chữ.
• Lặp lại mới (Ngày làm việc T2–T6, Hằng tháng) + hộp thoại chọn chu kỳ + báo lại 10p/30p/1g.
• Xuất & chia sẻ poster Tổng kết tuần; giữ lâu thẻ trên Hôm nay để hoàn thành, đổi thư mục hoặc xóa hàng loạt.
• Thêm Lối tắt ứng dụng, ô Cài đặt nhanh và nâng chuẩn Android 16 (targetSdk 36).

## 5. Kê khai Google Play Data Safety
- **Thu thập dữ liệu:** Không thu thập bất kỳ dữ liệu nào.
- **Chia sẻ dữ liệu với bên thứ ba:** Không có.
- **Quyền nhạy cảm giải trình trên Play Console:**
  - `CAMERA`: Chụp ảnh công việc (Trước / Sau), người dùng vẫn dùng ghi chú chữ bình thường nếu từ chối.
  - `POST_NOTIFICATIONS`: Hiển thị nhắc việc và báo thức do người dùng tự hẹn.
  - `SCHEDULE_EXACT_ALARM` / `USE_FULL_SCREEN_INTENT`: Dùng riêng cho tính năng báo thức công việc do người dùng chủ động bật (báo thức đúng giờ & chuông toàn màn hình).
