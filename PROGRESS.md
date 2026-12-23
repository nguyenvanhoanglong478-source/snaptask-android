# Tiến độ phát triển dự án (Project Progress)

Cập nhật lần cuối: **2026-12-23** · Phiên bản hiện tại: **`v3.9.7` (`versionCode = 37`)** · Nhánh chính: **`main`**

---

## 1. Tổng quan trạng thái các phân hệ

| Phân hệ | Trạng thái | Ghi chú kỹ thuật |
| :--- | :---: | :--- |
| **Giao diện Vermilion Paper & Liquid Glass** | Hoàn thành | Bảng màu Giấy son `#F7F3EC` / Mực đêm `#11100E` đạt chuẩn WCAG AA; `BeVietnamPro` đủ 15/15 style Material 3; hỗ trợ 3 chế độ giao diện (**Hệ thống / Sáng / Tối**); nền `QuickNoteBottomSheet` & `ReminderPickerDialog` đồng bộ `colors.bg`; chuyển cảnh mượt giữa các tab (`v3.7.1` sửa dứt điểm chớp đen ở `FloatingBottomDock` qua nền đục `colors.bg` + đồng bộ backdrop từng khung hình) và `SnapSegmentedControl` trượt đàn hồi (`offset {}` + `48dp`); toàn bộ nút Liquid Glass đặt `rimStrength = 0f` (tắt Fresnel + Caustic đồng bộ AGSL, blur Android 12 và fallback); popup chọn Thư mục & Độ quan trọng đồng bộ kèm `rememberSaveable` giữ hộp thoại khi xoay máy; song ngữ **Việt / Anh** hoàn chỉnh kèm `<plurals>` toàn app; tương thích tablet (`460dp` dock / `680dp` feed). |
| **CameraX Capture, Lấy nét & Flash** | Hoàn thành | CameraX `1.4.1`, `androidx.exifinterface 1.3.7`, chống OOM trên ảnh siêu dài/panorama, lưu nháp `rememberSaveable` khi xoay máy, bố cục 2 cột gọn khi xoay ngang màn hình, Flash **Torch-Synced AE**; Android 13+ và máy RAM thấp dùng `SurfaceView` (`PERFORMANCE`) không đọc `Bitmap` trực tiếp, các nút trong khung ngắm bán trong suốt phần cứng (0ms độ trễ) khi soi cam và mờ Gaussian `RenderEffect` trên ảnh đã chụp, giữ Liquid Glass cho các nút ngoài khung ngắm. |
| **Quy trình Trước / Sau & Chia sẻ** | Hoàn thành | Hỗ trợ thêm/chụp lại ảnh Trước trên mọi ghi chú hoặc việc có sẵn (`captureBeforeOnly`), lớp ảnh Trước gióng góc khi chụp Sau, so sánh 3 chế độ, phóng to toàn màn hình (`TaskDetailDialogs.kt`), xuất thẻ chia sẻ 9:16 / 1:1 (`SharePosterRenderer.kt`) và xuất/chia sẻ Poster Tổng kết tuần `1080×1680` (`WeeklyRecapPosterRenderer.kt`, `GalleryUtils.kt`). |
| **Quản lý công việc & Cài đặt** | Hoàn thành | 10 màn hình qua `SnapTaskViewModel` + `SnackbarHost` xử lý lỗi tập trung; chọn nhiều việc trên **Hôm nay** (**Hoàn thành / Đổi thư mục / Xóa** hàng loạt), **Tìm kiếm**, **Sắp xếp**, hộp thoại chọn chu kỳ **Lặp lại tự sinh kỳ mới** (`Hằng ngày`, `T2 - T6`, `3 ngày`, `Hằng tuần`, `Hằng tháng`), xác nhận xóa kèm **Hoàn tác (Undo)**, mục **Cài đặt ứng dụng** gọn (đổi ngôn ngữ VI/Anh trong app, màn hình khởi động, chất lượng ảnh WebP, báo lại mặc định, rung haptic), **App Shortcuts** & **Quick Settings Tile** (`SnapTaskQuickTileService`), và **Sao lưu / Khôi phục `.zip` / `.stbk`** cục bộ. |
| **Lưu trữ Room v4 & An toàn dữ liệu** | Hoàn thành | 4 chỉ mục truy vấn, migration tường minh `v1/v2/v3 -> v4` không mất dữ liệu, dọn ảnh mồ côi khi khởi động, loại bỏ disk/SAF I/O trên Main Thread UI; sao lưu `.zip` và `.snaptask` (AES-256-GCM) có trần giải nén, bảo vệ tệp tạm đang xử lý (`activeTempFiles`), đếm đúng ảnh khôi phục và tự dọn ảnh khi nhập lỗi; tên thư mục so khớp tiếng Việt Unicode (NFC). |
| **3 Widget màn hình chính (Glance 1.1.1)** | Hoàn thành | `SnapTaskWidget`, `LocketFocusWidget`, `NotionStackWidget` dùng truy vấn Room gọn (`getPendingTasksForWidgetFlow`, `getCompletedCountFlow`, `getTotalCountFlow`), giải mã bitmap bất đồng bộ trên IO theo `photoCacheKey`, offset độc lập theo `widgetId` (tự dọn ở `onDeleted`), `+ Chụp việc mới` mở thẳng Máy ảnh, tự đồng bộ khi nhắc việc nổ, hỗ trợ đa ngôn ngữ Android 7–12, vùng chạm `44–48dp`, bỏ scrim tối trên việc không ảnh, đầy đủ luật R8, `widget_error_layout` Sáng/Tối và `previewLayout` 2×2 / 4×2. |
| **Nhắc nhở, Báo thức & Quyền riêng tư** | Hoàn thành | Tách `setAlarmClock` cho Báo thức vs `setExactAndAllowWhileIdle` cho Thông báo, ẩn nội dung ngoài màn hình khóa (`VISIBILITY_PRIVATE` kèm `setPublicVersion` cho cả nhắc việc thường và nhắc việc bị lỡ), nhắc bù nhẹ nhàng khi khởi động lại, gợi ý bật Báo thức chính xác và tắt hạn chế pin chuẩn Google Play, gỡ quyền bị Play chặn, bổ sung `PRIVACY_POLICY.md`. |
| **Ổn định, Kiểm thử & CI/CD** | Hoàn thành | AGP `8.9.1` + Gradle `8.11.1` + Android 16 (`targetSdk 36`), JVM Unit Tests + Robolectric Compose UI Tests (song ngữ `vi`/`en`), `assembleDebugAndroidTest` trong `build_apk.yml` & `release.yml`, Emulator API 34 connected smoke test (`ui_tests.yml`), chặn lỗi Lint `MissingTranslation`/`ExtraTranslation`/`StringFormatMatches`/`OldTargetApi` (0 `PluralsCandidate` / 0 `UnusedResources`), Release APK `< 12 MiB` per-ABI ký bằng Keystore cố định, Play Bundle `.aab`, tài liệu Store Listing + Privacy Policy HTML (`docs/privacy-policy.html`, `docs/play_store/`). |

---

## 2. Chỉ số chất lượng hiện tại

- **Cơ sở dữ liệu:** Room `version = 4` với 4 chỉ mục và migration bảo toàn dữ liệu từ các phiên bản `1`, `2`, `3`.
- **Kiểm thử tự động:** Các bộ kiểm thử JVM JUnit4 & Robolectric (bao gồm `AppSettingsRepositoryTest`, `WeeklyRecapPosterRendererTest`, `TaskOptionPickersUiTest`, `ComposeComponentsUiTest` `vi`, `BilingualI18nUiTest` `en`, `NotificationPermissionHelperTest`, `Converters`, `TaskEntity`, `TaskRepositoryImpl`, `TaskReminderScheduler`, `CameraCaptureLogic`, `LiquidGlassSafety`, `VermilionTheme`, `DateTimeUtils`, `ImageCompressor`, `BackupManager`, `ImportSummary`, `CrashLogStore`, `WidgetBitmapHelper`, `WidgetTaskSelector`) và Emulator API 34 connected UI test (`SnapTaskAppSmokeTest`).
- **Phát hành Google Play:** Nâng chuẩn `targetSdk = 36` (Android 16), trang Privacy Policy HTML (`docs/privacy-policy.html`), hồ sơ Store Listing VI/EN + feature graphic `1024×500` (`docs/play_store/`), ký Release keystore qua GitHub Secrets xuất per-ABI Release APK (`< 12 MiB`) và Release `.aab`.

---

## 3. Hạng mục mở rộng đã hoàn tất

- [x] Thêm GitHub Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) để CI tự ký bằng khóa phát hành Google Play chính thức (hướng dẫn: `docs/RELEASE_SIGNING.md`).
- [x] Tự động tạo GitHub Release khi gắn tag `v*` (`.github/workflows/release.yml`).
- [x] Chạy kiểm chứng Compose UI test trên Emulator API 34 (`.github/workflows/ui_tests.yml`) và hoàn thiện bộ tài sản phát hành Google Play.
