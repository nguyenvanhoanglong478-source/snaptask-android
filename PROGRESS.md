# Tiến độ phát triển dự án (Project Progress)

Cập nhật lần cuối: **2026-12-15** · Phiên bản hiện tại: **`v3.2.7` (`versionCode = 16`)** · Nhánh chính: **`main`**

---

## 1. Tổng quan trạng thái các phân hệ

| Phân hệ | Trạng thái | Ghi chú kỹ thuật |
| :--- | :---: | :--- |
| **Giao diện Vermilion Paper & Liquid Glass** | Hoàn thành | Hỗ trợ Sáng/Tối đạt chuẩn tương phản WCAG AA; shader AGSL bẻ cong ánh sáng sát viền kiểu iPhone (`30px` / `28%` mép cong), chuyển động giọt nước mượt (`damping 0.62`) kèm gợn sóng từ điểm chạm và viên Dock giãn mềm theo vận tốc trượt. |
| **CameraX Capture, Lấy nét & Flash** | Hoàn thành | CameraX `1.4.1`, lấy nét chạm/chụm zoom/chỉnh EV, Flash **Torch-Synced AE** hoạt động ổn định trên Xiaomi/HyperOS, Liquid Glass trực tiếp độ nét cao (`440px` + `FilterQuality.High`, mờ `2.0dp`) chống vỡ nhòe trên các nút nhỏ. |
| **Quy trình Trước / Sau & Chia sẻ** | Hoàn thành | Lớp ảnh Trước gióng góc khi chụp Sau, so sánh 3 chế độ (Tách đôi, Cạnh nhau, Lật 3D), phóng to toàn màn hình và xuất thẻ chia sẻ 9:16 / 1:1. |
| **Quản lý công việc (Home, Lịch, Heat map, Bảng, Thư mục)** | Hoàn thành | 10 màn hình hoàn chỉnh, bộ lọc thông minh, thư mục tùy chỉnh lưu ngoài DB để bảo toàn Room v3, quản lý & dọn bộ nhớ đệm ảnh. |
| **3 Widget màn hình chính (Glance 1.1.1)** | Hoàn thành | `SnapTaskWidget`, `LocketFocusWidget`, `NotionStackWidget` kế thừa cấu trúc gọn, lắng nghe `Flow` thời gian thực, mở task chuẩn BAL Android 12+, đầy đủ luật R8 & layout dự phòng. |
| **Nhắc nhở & Báo thức** | Hoàn thành | `AlarmManager` có fallback khi thiếu quyền báo thức chính xác, hướng dẫn cấp quyền trong hộp hẹn giờ, khôi phục sau khởi động lại (`BootReceiver`). |
| **Ổn định, Kiểm thử & CI/CD** | Hoàn thành | 66 JVM Unit Tests pass 100%, Android Lint `0 Fatal / 0 Error`, Release APK ~3.96 MB per-ABI (`< 12 MiB` target), GitHub Actions tự động hóa đầy đủ. |

---

## 2. Chỉ số chất lượng hiện tại

- **Cơ sở dữ liệu:** Room `version = 3` (giữ nguyên schema [`3.json`](app/schemas/com.snaptask.app.data.local.AppDatabase/3.json) để không mất dữ liệu người dùng khi cập nhật).
- **Kiểm thử tự động:** `66` bài test JUnit4 trên 11 bộ kiểm thử (`Converters`, `TaskEntity`, `TaskRepositoryImpl`, `TaskReminderScheduler`, `CameraCaptureLogic`, `LiquidGlassSafety`, `VermilionTheme`, `DateTimeUtils`, `ImageCompressor`, `WidgetBitmapHelper`, `WidgetTaskSelector`).
- **Kích thước gói phát hành (Release R8 + ABI Splits):**
  - `app-arm64-v8a-release.apk`: ~`3.96 MB`
  - `app-armeabi-v7a-release.apk`: ~`3.96 MB`
  - `app-universal-release.apk`: ~`4.18 MB`
- **Tối ưu cấu trúc Git:** Đã loại bỏ các tệp di sản v1/v2 (`preview/index.html`, `start_preview.bat`, `open_apk_folder.bat`), mở rộng `.gitignore` và chuẩn hóa bộ tài liệu `README.md`, `CHANGELOG.md`, `PROGRESS.md`.

---

## 3. Hạng mục mở rộng tùy chọn (Backlog tương lai)

- [ ] Ký phát hành bằng Release Keystore riêng (hiện CI đang dùng debug signing key để cài thử nghiệm trực tiếp).
- [ ] Tự động tạo GitHub Release khi gắn tag `v*.*.*`.
- [ ] Dọn các nhánh phát triển cũ đã merge xong vào `main` (`design/*`, `fix/*`) khi không còn cần tra cứu lịch sử nhánh.
- [ ] Nâng cấp thư viện `androidx.exifinterface` thay thế `android.media.ExifInterface` hệ thống nếu cần hỗ trợ ảnh định dạng đặc thù từ thiết bị cũ.
