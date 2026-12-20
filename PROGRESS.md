# Tiến độ phát triển dự án (Project Progress)

Cập nhật lần cuối: **2026-12-20** · Phiên bản hiện tại: **`v3.8.0` (`versionCode = 29`)** · Nhánh chính: **`main`**

---

## 1. Tổng quan trạng thái các phân hệ

| Phân hệ | Trạng thái | Ghi chú kỹ thuật |
| :--- | :---: | :--- |
| **Giao diện Vermilion Paper & Liquid Glass** | Hoàn thành | Bảng màu Giấy son `#F7F3EC` / Mực đêm `#11100E` đạt chuẩn WCAG AA; `BeVietnamPro` đủ 15/15 style Material 3; hỗ trợ 3 chế độ giao diện (**Hệ thống / Sáng / Tối**); nền `QuickNoteBottomSheet` & `ReminderPickerDialog` đồng bộ `colors.bg`; chuyển cảnh mượt giữa các tab (`v3.7.1` sửa dứt điểm chớp đen ở `FloatingBottomDock` qua nền đục `colors.bg` + đồng bộ backdrop từng khung hình) và `SnapSegmentedControl` trượt đàn hồi (`offset {}` + `48dp`); popup chọn Thư mục & Độ quan trọng đồng bộ kèm `rememberSaveable` giữ hộp thoại khi xoay máy; song ngữ **Việt / Anh** hoàn chỉnh kèm `<plurals>` toàn app; tương thích tablet (`460dp` dock / `680dp` feed). |
| **CameraX Capture, Lấy nét & Flash** | Hoàn thành | CameraX `1.4.1`, `androidx.exifinterface 1.3.7`, chống OOM trên ảnh siêu dài/panorama, lưu nháp `rememberSaveable` khi xoay máy, bố cục 2 cột gọn khi xoay ngang màn hình, Flash **Torch-Synced AE**, live backdrop VSync ~30fps (kính 0-blur, viền sắc, lấy mẫu RGSS ở mép cong, nền live thích ứng `1080px` / `480px`, 0 cấp phát rác); máy RAM thấp dùng `SurfaceView` cho khung ngắm. |
| **Quy trình Trước / Sau & Chia sẻ** | Hoàn thành | Lớp ảnh Trước gióng góc khi chụp Sau, so sánh 3 chế độ, phóng to toàn màn hình (`TaskDetailDialogs.kt`) và xuất thẻ chia sẻ 9:16 / 1:1 (`SharePosterRenderer.kt`). |
| **Quản lý công việc & Kiến trúc** | Hoàn thành | 10 màn hình qua `SnapTaskViewModel` + `SnackbarHost` xử lý lỗi tập trung; **Tìm kiếm**, **Sắp xếp**, **Lặp lại tự sinh kỳ mới**, xác nhận xóa kèm **Hoàn tác (Undo)** và **Sao lưu / Khôi phục `.zip`** cục bộ. |
| **Lưu trữ Room v4 & An toàn dữ liệu** | Hoàn thành | 4 chỉ mục truy vấn, migration tường minh `v1/v2/v3 -> v4` không mất dữ liệu, dọn ảnh mồ côi khi khởi động, loại bỏ disk/SAF I/O trên Main Thread UI; sao lưu `.zip` và `.snaptask` (AES-256-GCM) có trần giải nén, bảo vệ tệp tạm đang xử lý (`activeTempFiles`), đếm đúng ảnh khôi phục và tự dọn ảnh khi nhập lỗi; tên thư mục so khớp tiếng Việt Unicode (NFC). |
| **3 Widget màn hình chính (Glance 1.1.1)** | Hoàn thành | `SnapTaskWidget`, `LocketFocusWidget`, `NotionStackWidget` lắng nghe `Flow` thời gian thực, mở task chuẩn BAL Android 12+, đầy đủ luật R8 & layout dự phòng. |
| **Nhắc nhở, Báo thức & Quyền riêng tư** | Hoàn thành | Tách `setAlarmClock` cho Báo thức vs `setExactAndAllowWhileIdle` cho Thông báo, ẩn nội dung ngoài màn hình khóa (`VISIBILITY_PRIVATE` kèm `setPublicVersion` cho cả nhắc việc thường và nhắc việc bị lỡ), nhắc bù nhẹ nhàng khi khởi động lại, gợi ý bật Báo thức chính xác và tắt hạn chế pin chuẩn Google Play, gỡ quyền bị Play chặn, bổ sung `PRIVACY_POLICY.md`. |
| **Ổn định, Kiểm thử & CI/CD** | Hoàn thành | AGP `8.7.3` + Gradle `8.9` + `targetSdk 35`, JVM Unit Tests + Robolectric Compose UI Tests (song ngữ `vi`/`en`), `assembleDebugAndroidTest` trong `build_apk.yml` & `release.yml`, workflow Emulator API 34 (`ui_tests.yml`), chặn lỗi Lint `MissingTranslation`/`ExtraTranslation`/`StringFormatMatches` (0 `PluralsCandidate` / 0 `UnusedResources`), Release APK `< 12 MiB` per-ABI ký bằng Keystore cố định, Play Bundle `.aab`, tài liệu tạo khóa ký (`docs/RELEASE_SIGNING.md`). |

---

## 2. Chỉ số chất lượng hiện tại

- **Cơ sở dữ liệu:** Room `version = 4` với 4 chỉ mục và migration bảo toàn dữ liệu từ các phiên bản `1`, `2`, `3`.
- **Kiểm thử tự động:** Các bộ kiểm thử JVM JUnit4 & Robolectric (bao gồm `TaskOptionPickersUiTest`, `ComposeComponentsUiTest` `vi`, `BilingualI18nUiTest` `en`, `NotificationPermissionHelperTest`, `Converters`, `TaskEntity`, `TaskRepositoryImpl`, `TaskReminderScheduler`, `CameraCaptureLogic`, `LiquidGlassSafety`, `VermilionTheme`, `DateTimeUtils`, `ImageCompressor`, `BackupManager`, `ImportSummary`, `CrashLogStore`, `WidgetBitmapHelper`, `WidgetTaskSelector`) và smoke test `androidTest` (`SnapTaskAppSmokeTest`).
- **Phát hành Google Play:** Hỗ trợ ký Release keystore qua biến môi trường/GitHub Secrets, xuất đồng thời per-ABI Release APK (`< 12 MiB`) và Release `.aab`.

---

## 3. Hạng mục mở rộng tùy chọn (Backlog tương lai)

- [x] Thêm GitHub Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) để CI tự ký bằng khóa phát hành Google Play chính thức (hướng dẫn: `docs/RELEASE_SIGNING.md`).
- [x] Tự động tạo GitHub Release khi gắn tag `v*` (`.github/workflows/release.yml`).
- [x] Bổ sung smoke test `androidTest` và workflow chạy tay Emulator API 34 (`.github/workflows/ui_tests.yml`).
