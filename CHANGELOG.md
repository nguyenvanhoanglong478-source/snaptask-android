# Lịch sử phiên bản (Changelog)

Tài liệu ghi nhận các mốc thay đổi chính của **SnapTask Android**.

## [3.9.7] - 2026-12-23
### Sửa toàn diện 10 lỗi Widget màn hình chính & đồng bộ tức thì
- **Luồng bấm nút `+ Chụp việc mới` (`WidgetDataSupport.kt`, `FocusTaskWidget2x2.kt`, `NotionStackWidget.kt`):** Bổ sung `WidgetIntentFactory.openCameraIntent()` với `MainActivity.ACTION_OPEN_CAMERA` để nút `+ Chụp việc mới` trên cả 3 widget mở thẳng ống kính máy ảnh kể cả khi app đang mở ở màn khác.
- **Giải mã Bitmap bất đồng bộ & chống chớp ảnh cũ (`FocusTaskWidget2x2.kt`, `NotionStackWidget.kt`, `WidgetTaskSelector`):** Chuyển toàn bộ thao tác giải mã ảnh widget 2×2 sang `LaunchedEffect(photoKey)` trên `Dispatchers.IO`, dùng `WidgetTaskSelector.photoCacheKey` xóa ngay ảnh cũ khi chuyển sang việc khác trên `NotionStackWidget` để không chớp nhầm ảnh giữa 2 việc.
- **Truy vấn DB gọn & tách offset riêng từng widget (`TaskDao.kt`, `SnapTaskWidgetUpdater.kt`, `SnapTaskWidgetReceiver.kt`, `LocketFocusWidget.kt`, `WidgetTaskActionCallbacks.kt`):** Bổ sung `getPendingTasksForWidgetFlow()`, `getCompletedCountFlow()`, `getTotalCountFlow()` thay cho `getAllTasksFlow()`; lưu offset độc lập theo `widgetId` và tự dọn khi gỡ widget (`onDeleted`); hủy tác vụ debounce cũ trong `updateAllWidgets` để tránh render kép khi bấm Hoàn thành.
- **Đúng trạng thái nhắc việc, tự cập nhật khi báo thức nổ & song ngữ Android 7–12 (`WidgetDataSupport.kt`, `TaskReminderReceiver.kt`, `WidgetFallbackRenderer`):** Kiểm tra `activeReminderTime` (`reminderType != "NONE"`), kích hoạt `SnapTaskWidgetUpdater.requestUpdate` ngay khi nhắc việc phát thông báo, và bọc `LocaleHelper.wrapBaseContext` cho toàn bộ chuỗi widget (Android 7–12).
- **Hoàn thiện UI, vùng chạm, Dark mode & xem trước (`widget_error_layout.xml`, `widget_preview_2x2.xml`, `widget_preview_4x2.xml`, `values-night/colors.xml`, `drawable-night/widget_fallback_bg.xml`):** Bỏ dải scrim tối trên thẻ ghi chú chữ không có ảnh, mở rộng vùng chạm checkbox/hoàn thành/chuyển task (`44dp–48dp`), hỗ trợ nền Tối cho `widget_error_layout` và bổ sung `android:previewLayout` trên 3 widget.
- **Kiểm thử (`WidgetTaskSelectorTest.kt`, `TaskRepositoryImplTest.kt`):** Bổ sung unit test cho `activeReminderTime`, `photoCacheKey` và sắp xếp loại trừ nhắc giờ `NONE`.

## [3.9.6] - 2026-12-23
### Đưa `rimStrength` (Fresnel + Caustic) của toàn bộ nút Liquid Glass về `0`
- **Tắt hiệu ứng viền Fresnel và hắt sáng Caustic (`LiquidGlassSpecs.kt`, `LiquidGlassShader.kt`, `LiquidGlass.kt`):**
  - Đặt `rimStrength = 0f` cho toàn bộ 13 cấu hình Sáng/Tối của tất cả 7 tông `GlassTone` (`Neutral`, `Dock`, `Selected`, `Accent`, `CameraOverlay`, `Success`, `Urgent`).
  - Bảo vệ nhánh tính toán `rimGlow` trong shader AGSL (`if (rimStrength > 0.001)`) để bỏ qua phép tính Fresnel + Caustic trên GPU khi `rimStrength = 0`.
  - Đồng bộ trên cả nhánh dựng fallback (`drawFallbackCrystalGlass`) và nhánh blur Android 12 (`Build.VERSION_CODES.S`): không cấp phát và không vẽ `bottomCausticBrush` hay viền `rimBrush` khi `rimStrength <= 0.001f`, giữ nguyên thân kính trong, top meniscus, khúc xạ cạnh và đường viền mảnh `fallbackOuterEdge` để nút nền Sáng vẫn phân tách rõ ràng.
- **Kiểm thử (`VermilionThemeTest.kt`):** Cập nhật kiểm chứng `spec.rimStrength == 0.0f` cho toàn bộ `GlassTone` trên cả giao diện Sáng và Tối.

## [3.9.5] - 2026-12-23
### Căn đều lưới Heat map & nhóm gọn theo từng tháng
- **Tách trục nhãn tháng & chia block theo tháng chuẩn (`HeatmapLayout.kt`, `HeatmapScreen.kt`):**
  - Tách nhãn tháng (`T1` đến `T12` / tên tháng viết tắt) lên hàng tiêu đề riêng phía trên lưới thay vì nhét chung vào cột tuần, loại bỏ hoàn toàn tình trạng giãn cột không đều khi đổi tháng.
  - Chuẩn hóa trục thứ bên trái (`T2 / T4 / T6 / CN`, `10.sp`, tắt font padding thừa) cùng chiều cao chính xác với từng hàng ô ở cả hai chế độ xem.
  - **Chế độ 12 tuần:** Tự tính kích thước ô cân xứng theo chiều rộng thẻ (`16dp` đến `26dp`) và đặt nhãn tháng ngay trên cột tuần có ngày mùng 1 của tháng mới.
  - **Chế độ Cả năm:** Gom thành 12 khối tháng riêng biệt (`buildYearMonthBlocks`), căn thẳng thứ Hai đến Chủ Nhật theo từng tháng, làm nổi bật nhãn tháng hiện tại và tự cuộn mượt tới tháng hiện tại.
  - Bổ sung unit test `HeatmapLayoutTest.kt` kiểm chứng lưới 12 tuần, năm thường 365 ngày và năm nhuận 366 ngày.

## [3.9.4] - 2026-12-21
### Bỏ đọc Bitmap trực tiếp trên camera, chuyển xem trước phần cứng mượt 60/120fps
- **Loại bỏ hoàn toàn lấy mẫu `TextureView.getBitmap()` trên luồng camera sống (`CameraCaptureLogic.kt`, `CameraXEngine.kt`, `CameraPreviewSurface.kt`, `CameraFrostedBlur.kt`, `CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`):**
  - Bật `SurfaceView` (`PreviewView.ImplementationMode.PERFORMANCE`) trên Android 13+ (`API 33+`) và thiết bị RAM thấp (giữ `TextureView` cho Android 7 đến 12 không RAM thấp để giữ bo góc 28dp), xóa toàn bộ ping-pong `Bitmap`, `blurDrawMatrix`, `StreamState` listener và coroutine lấy mẫu nền khi soi camera.
  - Khi đang soi camera, các nút/nhãn bên trong khung ngắm hiển thị lớp phủ bán trong suốt phần cứng viền mảnh (`0ms` độ trễ, không giật khi xoay màn hình hay đổi cam); sau khi chụp xong ảnh tĩnh, `cameraFrostedBlur` vẫn giữ hiệu ứng làm mờ Gaussian `RenderEffect.createBlurEffect` qua `GraphicsLayer` mà không cần `Bitmap`.
  - Giữ nguyên hiệu ứng **Liquid Glass** cho toàn bộ các nút ngoài khung ngắm, dock dưới và các màn hình khác.
  - Cập nhật `CameraCaptureLogicTest` kiểm chứng chọn chế độ `SurfaceView` / `TextureView` theo API level và cấu hình RAM.

## [3.9.3] - 2026-12-21
### Sửa giật và lệch lớp mờ nền camera khi xoay màn hình hoặc đổi cam
- **Đồng bộ phép chiếu `PreviewView` & chặn lấy mẫu khi rebind (`CameraXEngine.kt`, `CameraPreviewSurface.kt`, `CameraCaptureLogic.kt`, `CameraFrostedBlur.kt`):**
  - Chiếu lại mẫu 240px từ `TextureView` qua ma trận tọa độ `PreviewView` (`blurDrawMatrix`: tỷ lệ cắt `FILL_CENTER`, xoay, lật cam trước) bằng bộ đệm tái sử dụng không cấp phát rác, đồng thời bỏ fallback `pv.bitmap` nặng trên Main Thread.
  - Theo dõi trực tiếp `PreviewView.previewStreamState` (`STREAMING`), cờ `isRebinding` và thêm khoảng lắng `CAMERA_BLUR_SETTLE_DELAY_MS = 180L` (nhịp lấy mẫu `40ms`), kết hợp `syncTargetRotation()` và `AndroidView.onRelease` khi đổi cam hoặc xoay dọc/ngang.
  - Bổ sung kiểm tra khớp kích thước `isLiveBlurSizeCompatible(...)` và hiệu ứng tan/hiện mượt `160ms` (`blurRevealAlpha`) để không kéo giãn bitmap cũ hay chớp khung hình khi chuyển hướng.
  - Bổ sung unit test `isLiveBlurSizeCompatible_rejectsOrientationOrResizeMismatchAndAcceptsExactMatch` trong `CameraCaptureLogicTest.kt`.

## [3.9.2] - 2026-12-21
### Đổi kính khung camera sang làm mờ nền (frosted blur) & tối ưu mã nguồn
- **Khung ngắm Camera dùng frosted blur tiêu chuẩn (`CameraFrostedBlur.kt`, `CameraCaptureLogic.kt`, `CameraXEngine.kt`, `CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`):**
  - Thay hiệu ứng Liquid Glass trên các nhãn và nút nổi bên trong khung ngắm (`CameraFlashBadge`, `CameraLensControlPills`, `CameraCaptionPill`, `CameraCapturedBadge`, `CameraGhostBeforeThumbnail`, `CameraAfterProofDoneBadge`, `CameraAfterProofCaptionPill`) bằng làm mờ Gaussian tiêu chuẩn (`RenderEffect.createBlurEffect` trên Android 12+ với buffer gọn `240px` lấy mẫu VSync, nền mờ bán trong suốt trên Android < 12 và máy RAM thấp).
  - Giữ nguyên **Liquid Glass** và hiệu ứng nhấn giọt nước trên toàn bộ các nút ngoài khung ngắm, dock dưới và các màn hình còn lại.
- **Tối ưu & dọn mã thừa (`LiquidGlass*.kt`, `SnapMotion.kt`, `SnapPopComponents.kt`, `camera/*.kt`):**
  - Gỡ nhánh shader `rimAaEnabled` (4-tap RGSS cho 0-blur), gỡ luồng lấy mẫu `liveBitmap` khỏi `LiquidGlassBackdrop` / `LiquidGlass`, xóa các helper và import không còn dùng (`quantizePressGlow`, `quantizeUnit`, `OVERLAY_ENTER_MS`) và cập nhật lại `VermilionThemeTest`, `LiquidGlassSafetyTest`, `CameraCaptureLogicTest`.

## [3.9.1] - 2026-12-21
### Đổi biểu tượng ứng dụng & màn hình khởi động mới
- **Biểu tượng ứng dụng thích ứng (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`):** Cập nhật logo mới gồm nền chuyển sắc đỏ son `#E24329 -> #B82612`, vòng ống kính trắng ấm `#FFFDF9` căn giữa và chấm flash `#D4FF3A` góc trên bên phải nằm gọn trong vùng an toàn Adaptive Icon (kèm bản đơn sắc cho Android 13+).
- **Hiệu ứng Splash Screen (`avd_snaptask_splash.xml`):** Đồng bộ animated vector màn hình khởi động với vòng ống kính vẽ mượt và chấm flash nảy theo biểu tượng mới.
- **Tài sản cửa hàng (`docs/play_store/app_icon_512x512.png`):** Bổ sung biểu tượng PNG `512×512` phục vụ Google Play Console.

## [3.9.0] - 2026-12-21
### Tùy chỉnh nâng cao hằng ngày & chuẩn bị phát hành Google Play (Android 16 · `targetSdk = 36`)
- **Mục Cài đặt gọn trong Thư mục (`AppSettingsRepository.kt`, `LocaleHelper.kt`, `locales_config.xml`, `AppSettingsSection.kt`, `FolderManagerScreen.kt`, `MainActivity.kt`):**
  - Bổ sung đổi ngôn ngữ trực tiếp trong app (**Theo máy / Tiếng Việt / English**, hỗ trợ per-app language Android 13+ và `attachBaseContext` cho Android 7–12), chọn giao diện (**Tự động / Sáng / Tối**), màn hình khởi động (**Máy ảnh / Hôm nay**), chất lượng ảnh nén WebP (**Gọn 960px / Cân bằng 1280px / Nét 1600px**), thời gian báo lại mặc định (`10p / 30p / 1g`) và bật/tắt phản hồi rung (**Haptics** via `LocalHapticFeedback`).
- **Thêm / Chụp lại ảnh Trước trên mọi công việc (`CameraAfterProofScreen.kt`, `TaskDetailScreen.kt`, `TaskDetailSections.kt`, `SnapTaskViewModel.kt`, `SnapTaskNavHost.kt`):**
  - Hỗ trợ mở máy ảnh/thư viện ở chế độ `captureBeforeOnly` để bổ sung ảnh hiện trạng (Ảnh Trước) cho ghi chú chữ hoặc chụp lại ảnh Trước và tự dọn ảnh cũ.
- **Lối tắt hệ thống & Quick Settings Tile (`shortcuts.xml`, `SnapTaskQuickTileService.kt`):**
  - Thêm 3 **App Shortcuts** tĩnh (*Chụp việc*, *Ghi chú*, *Hôm nay*) khi nhấn giữ biểu tượng app và **Quick Settings Tile** để mở thẳng máy ảnh từ bảng điều khiển nhanh Android 7.0+.
- **Mở rộng Lặp lại, Popup chọn chu kỳ & Báo lại linh hoạt (`FolderPreferencesRepository.kt`, `DateTimeUtils.kt`, `TaskOptionPickers.kt`, `TaskReminderReceiver.kt`, `NotificationActionReceiver.kt`):**
  - Bổ sung chu kỳ `WEEKDAYS` (*T2 - T6*) và `MONTHLY` (*Hằng tháng*, giữ đúng ngày cuối tháng an toàn như `31/01 -> 28/02 -> 31/03`), hộp thoại chọn chu kỳ `TaskRepeatPickerDialog`, cùng hai nút báo lại linh hoạt từ thông báo theo mức mặc định và mức phụ (`10p / 30p / 1g`).
- **Xuất Poster Tổng kết tuần (`WeeklyRecapPosterRenderer.kt`, `WeeklyRecapScreen.kt`, `GalleryUtils.kt`):**
  - Gom logic lưu ảnh vào Thư viện (`MediaStore`) và tạo URI chia sẻ PNG vào `GalleryUtils` dùng chung cho cả Share Card và Weekly Recap; vẽ poster `1080×1680` kèm fallback `720×1120` `RGB_565` chống OOM, tối đa 4 ảnh nổi bật.
- **Chọn hàng loạt trên Hôm nay (`HomeScreen.kt`, `HomeBulkActionBar.kt`, `PhotoFeedTaskCard.kt`, `QuickNoteFeedCard.kt`, `CompletedBentoTile.kt`, `TaskRepositoryImpl.kt`):**
  - Nhấn giữ thẻ bất kỳ để chọn nhiều việc, hỗ trợ Chọn tất cả / Bỏ chọn, **Hoàn thành**, **Đổi thư mục** hoặc **Xóa** hàng loạt trong một transaction Room an toàn.
- **Sẵn sàng Google Play (`targetSdk = 36`, Emulator UI Tests, Store Assets):**
  - Nâng `compileSdk = 36`, `targetSdk = 36`, AGP `8.9.1`, Gradle `8.11.1`; giữ Room schema `version = 4` nguyên vẹn.
  - Bổ sung `docs/privacy-policy.html`, cập nhật `PRIVACY_POLICY.md`, tạo hồ sơ cửa hàng `docs/play_store/STORE_LISTING_VI.md`, `STORE_LISTING_EN.md`, `feature_graphic_1024x500.png`, mở rộng unit tests & `SnapTaskAppSmokeTest` (API 34 Emulator).

## [3.8.0] - 2026-12-20
### Hoàn thiện song ngữ Việt / Anh toàn ứng dụng, sạch cảnh báo Lint & bền vững khi xoay màn hình
- **Tối ưu hiệu năng & vùng chạm `SnapSegmentedControl` (`SnapPopComponents.kt`):**
  - Chuyển `.offset(x = ...)` sang `.offset { IntOffset(indicatorOffset.roundToPx(), 0) }` để tránh re-layout dư mỗi khung hình khi trượt viên thuốc Liquid Glass (xử lý `UseOfNonLambdaOffsetOverload`).
  - Nâng chiều cao mỗi nút lựa chọn từ `42.dp` lên chuẩn tiếp cận `48.dp`.
- **Giữ nguyên hộp thoại & trạng thái đang chọn khi xoay máy (`CameraCreatorScreen.kt`, `TaskDetailScreen.kt`, `QuickNoteBottomSheet.kt`, `FolderManagerScreen.kt`, `ReminderPickerDialog.kt`):**
  - Chuyển các biến `showFolderPicker`, `showPriorityPicker`, hộp thoại chi tiết, trình chỉnh sửa thư mục và trạng thái đang chọn giờ nhắc sang `rememberSaveable`.
- **Song ngữ Việt / Anh (`values/strings.xml`, `values-en/strings.xml`) trên toàn bộ màn hình & Widget:**
  - Hoàn tất chuyển đổi toàn bộ chuỗi giao diện, Toast, accessibility label, thông báo, nhắc việc và 3 Glance Widget (`BoardScreen`, `CalendarScreen`, `HeatmapScreen`, `WeeklyRecapScreen`, `ShareCardScreen`, `SharePosterRenderer`, `FolderManagerScreen`, `CameraCreator*`, `CameraAfterProof*`, `CameraXEngine`, `TaskDetail*`, `ReminderPickerDialog`, `HomeScreen*`, `SnapTaskViewModel`, `MainActivity`, `FocusTaskWidget2x2`, `NotionStackWidget`) sang `R.string.*` & `R.plurals.*`, đồng bộ tên thư mục mặc định theo ngôn ngữ thiết bị qua `FolderNames.displayName` / `localizedFolderName` mà không đổi khóa lưu trữ Room/SharedPreferences.
  - Chuẩn hóa toàn bộ cụm đếm số lượng sang `<plurals>` (xử lý sạch 15 cảnh báo `PluralsCandidate` và 0 `UnusedResources` / `MissingTranslation` / `StringFormatMatches`), mở rộng kiểm thử `BilingualI18nUiTest`.
- **Đồng bộ tài liệu:** Cập nhật đầy đủ `README.md`, `PROGRESS.md`, `CHANGELOG.md` và `docs/AI_EDIT_HISTORY.md` cho hai mốc `v3.7.1` và `v3.8.0`.

## [3.7.1] - 2026-12-20
### Sửa lỗi thanh Dock Liquid Glass bị chớp tối/đen khi chuyển tab
- **Lớp nền đục cho nguồn lấy mẫu Dock (`SnapTaskNavHost.kt`, `LiquidGlass.kt`):**
  - Bổ sung `.background(colors.bg)` trực tiếp bên trong `liquidGlassBackdropSource` của `SnapTaskNavHost` và tô nền `drawRect(color = activeBackdropBg)` bên trong `localSampleLayer.record` của `LiquidGlass.kt`, ngăn các pixel trong suốt `(0,0,0,0)` xuất hiện khi `AnimatedContent` làm mờ/trượt giữa các tab làm AGSL shader pha thành màu tối.
  - Đồng bộ lại `dockBackdropState` theo từng khung hình (`withFrameNanos`) suốt thời gian chuyển tab qua `updateTransition`, rồi làm mới thêm sau khi tab đứng yên, kết hợp nới `fadeOut` từ `115ms` lên `145ms` trong `SnapMotion.kt` để chuyển tab sáng mượt.

## [3.7.0] - 2026-12-20
### Chuyển cảnh mượt giữa các tab/nút chọn, Popup chọn Thư mục & Độ quan trọng, đồng bộ nền Ghi chú nhanh
- **Chuyển cảnh mượt (giữ nguyên thanh Dock ổn định):**
  - Thêm hiệu ứng trượt nhẹ kết hợp fade (`SnapMotion.dockTabContentTransition`, `SnapMotion.directionalOptionTransition`) giữa các tab trong `SnapTaskNavHost` (không đụng `FloatingBottomDock`).
  - Nâng cấp `SnapSegmentedControl` với viên thuốc Liquid Glass trượt đàn hồi (`DropletDockSpring`) khi chuyển qua lại ở `CalendarScreen`, `BoardScreen`, `HeatmapScreen`, `ShareCardScreen`, `TaskDetailSections` và `ReminderPickerDialog`.
  - Bọc `AnimatedContent` theo hướng lựa chọn cho lưới `CalendarScreen`, cột Kanban `BoardScreen`, bản đồ nhiệt `HeatmapScreen`, khung so sánh Trước/Sau `TaskDetailSections` và tỷ lệ/bố cục `ShareCardScreen`.
- **Popup chọn Thư mục & Độ quan trọng (`TaskOptionPickers.kt`):** Tạo `TaskFolderPickerDialog` và `TaskPriorityPickerDialog` theo chuẩn Vermilion Paper + Liquid Glass, gắn đồng bộ vào `CameraCreatorScreen`, `TaskDetailScreen` và `QuickNoteBottomSheet` (có đủ chuỗi song ngữ Việt/Anh trong `values/strings.xml` & `values-en/strings.xml`).
- **Đồng bộ nền Ghi chú nhanh & hộp thoại nhắc giờ (`QuickNoteBottomSheet.kt`, `ReminderPickerDialog.kt`):** Chuyển màu nền sheet sang `colors.bg` (`tonalElevation = 0.dp`) khớp hoàn toàn với màu nền toàn app ở cả chế độ Sáng và Tối, nâng tương phản các ô nhập liệu lên `colors.surface`.
- **Dọn cảnh báo & kiểm thử:** Xóa khóa `calendar_today` dư (`0` `UnusedResources`), bổ sung `TaskOptionPickersUiTest` kiểm thử popup Thư mục, Độ quan trọng và `SnapSegmentedControl`.

## [3.6.0] - 2026-12-20
### Nền tảng song ngữ Việt / Anh, cổng kiểm tra `assembleDebugAndroidTest` & căn chỉnh Tablet
- **Cổng kiểm tra CI chặt hơn (`.github/workflows/build_apk.yml`, `.github/workflows/release.yml`):**
  - Chuyển sang `./gradlew assembleDebugAndroidTest` để xác minh cả bước merge manifest và đóng gói APK kiểm thử trên mọi push và release.
  - Bắt buộc Lint thất bại nếu phát sinh bất kỳ lỗi `MissingTranslation`, `ExtraTranslation` hoặc `StringFormatMatches` nào.
- **Căn chỉnh bố cục Tablet (`HomeScreen.kt`, `ShareCardScreen.kt`):** Bọc phần nội dung của sticky floating header trong `HomeScreen` và bố cục `ShareCardScreen` bằng `widthIn(max = 680.dp)` căn giữa để thẳng hàng với danh sách bên dưới trên màn rộng.
- **Nền tảng song ngữ Việt / Anh (`values/strings.xml`, `values-en/strings.xml`):**
  - Bổ sung `values-en/strings.xml` đồng bộ 1-1 khóa và định dạng placeholder với `values/strings.xml`.
  - Tách chuỗi sang `R.string.*` cho `CalendarScreen` (gồm hàng thứ `T2..CN` / `Mon..Sun`), `HomeHeader`, `FeedEmptyCard`, `BackupReminderBanner`, `BackupDialogs`, `MissedReminderNotifier`, gợi ý quyền/pin trong `ReminderPickerDialog` và thông báo xuất/nhập sao lưu trong `SnapTaskViewModel`.
- **Mã lỗi sao lưu có kiểu (`BackupCrypto.kt`, `BackupManager.kt`, `SnapTaskViewModel.kt`):** Bổ sung `BackupErrorCode` và `BackupException` để khi máy chạy tiếng Anh, lỗi sai mật khẩu hoặc vượt trần giải nén luôn hiển thị chuỗi tiếng Anh chuẩn từ `R.string.*` thay vì lộ thông điệp ngoại lệ tiếng Việt viết cứng.
- **Kiểm thử & tài liệu:** Khóa `qualifiers = "vi"` cho `ComposeComponentsUiTest`, bổ sung `BilingualI18nUiTest` (`qualifiers = "en"`), cập nhật `BackupManagerTest` kiểm tra `BackupErrorCode.UNZIP_LIMIT_EXCEEDED`, bổ sung lệnh cài JDK 17 bằng `winget` trong `docs/RELEASE_SIGNING.md`.

## [3.5.0] - 2026-12-20
### Bố cục Camera xoay ngang, hướng dẫn tối ưu pin, Compose UI Tests & sạch cảnh báo Lint code
- **Bố cục ngang gọn cho 2 màn Camera (`CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`):** Tự chuyển sang bố cục 2 cột trái/phải khi ở chế độ xoay ngang chiều cao thấp (`screenWidthDp > screenHeightDp && screenHeightDp < 600`), giữ nguyên khung ngắm lớn bên trái và thanh điều khiển cuộn được bên phải. Tách `CameraCreatorViewfinderFrame` và `CameraAfterProofViewfinderFrame` thành composable top-level (không thêm `fun` cục bộ trong `@Composable`), giữ nguyên 100% bố cục dọc và Liquid Glass 0-blur.
- **Hướng dẫn tối ưu pin / Doze thân thiện Google Play (`NotificationPermissionHelper.kt`, `ReminderPickerDialog.kt`):** Bổ sung `isIgnoringBatteryOptimizations` và `openBatteryOptimizationSettings` (dùng màn danh sách cài đặt chuẩn, không thêm quyền bị hạn chế); hiển thị gợi ý nhẹ trong hộp thoại nhắc giờ khi máy vẫn bật hạn chế pin cho SnapTask và cập nhật lại khi `ON_RESUME`.
- **Sửa toàn bộ 4 cảnh báo Lint code (`ModifierParameter`) & nâng chuẩn chạm CTA (`FeedEmptyCard.kt`, `FolderManagerScreen.kt`, `HomeHeader.kt`, `TaskDetailScreen.kt`):** Đưa `modifier: Modifier = Modifier` làm tham số tùy chọn đầu tiên ở cả 4 composable và đổi chiều cao cố định `46dp` của 4 nút CTA trong `FeedEmptyCard` sang `heightIn(min = 48.dp)`.
- **Mở rộng kiểm thử giao diện Compose & CI (`ComposeComponentsUiTest.kt`, `NotificationPermissionHelperTest.kt`, `SnapTaskAppSmokeTest.kt`, `build_apk.yml`, `ui_tests.yml`):**
  - Thêm bài test Compose UI chạy trực tiếp trên JVM Robolectric (`sdk = 30`) cho `FeedEmptyCard`, `HomeHeader`, `BackupReminderBanner` và test intent cài đặt thông báo/pin/báo thức (`sdk = 34`).
  - Thêm smoke test `androidTest` cho `MainActivity`, bổ sung bước biên dịch `compileDebugAndroidTestKotlin` trong `build_apk.yml` và workflow chạy tay Emulator API 34 (`.github/workflows/ui_tests.yml`).
- **Tài liệu ký phát hành (`docs/RELEASE_SIGNING.md`):** Hướng dẫn chi tiết cách tạo Keystore `.jks` cố định, mã hóa Base64 trên PowerShell, nạp 4 GitHub Secrets và chuyển dữ liệu an toàn qua bản sao lưu `.snaptask`.

## [3.4.0] - 2026-12-20
### Dọn dẹp, gia cố quy trình phát hành, đồng bộ IO & bảo vệ tệp tạm sao lưu
- **Chặn phát hành Release ký sai khóa khi đẩy tag (`.github/workflows/release.yml`):** Buộc workflow `release.yml` dừng sớm với lỗi rõ ràng nếu thiếu bất kỳ secret ký Release nào (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) trên sự kiện `refs/tags/*`, chỉ giữ nhánh dự phòng debug key cho chạy thử `workflow_dispatch`.
- **Đưa thao tác xóa tài liệu SAF ra khỏi Main Thread (`SnapTaskViewModel.kt`):** Khi phiên mật khẩu xuất sao lưu bị mất lúc mở picker hệ thống, gọi `DocumentsContract.deleteDocument` trong `viewModelScope.launch(Dispatchers.IO)` thay vì chạy đồng bộ trên Main Thread.
- **Chống xóa nhầm tệp tạm sao lưu khi chạy song song (`BackupManager.kt`):** Theo dõi danh sách tệp tạm đang hoạt động (`activeTempFiles`) với `createTrackedTempFile` / `untrackActiveTempFile` trước khi gọi `cleanupOrphanTempFiles`, đồng thời vẫn dọn sạch các tệp `.tmp` mồ côi.
- **Thống kê chính xác ảnh khôi phục & bảo vệ màn hình khóa (`SnapTaskViewModel.kt`, `MissedReminderNotifier.kt`):**
  - Đếm số ảnh duy nhất thực sự thuộc các công việc mới được chèn (`countUniqueTaskPhotos`) và định dạng rõ thông báo khi toàn bộ việc trong bản sao lưu bị trùng (`formatImportSummary`).
  - Bổ sung `setPublicVersion(...)` tiếng Việt không chứa nội dung riêng tư cho thông báo nhắc việc bị lỡ (`MissedReminderNotifier`) đang dùng `VISIBILITY_PRIVATE`.
- **Kiểm thử JVM:** Bổ sung unit test cho cơ chế giữ tệp tạm đang hoạt động (`BackupManagerTest`) và logic đếm ảnh/thông báo khôi phục (`ImportSummaryTest`).

## [3.3.4] - 2026-12-16
### Sửa lỗi và giảm rủi ro mất dữ liệu (không đổi giao diện)
- Chọn ảnh từ thư viện luôn thất bại (`ImageCompressor.compressUri`).
- Việc lặp lại: hoàn tác/bỏ đánh dấu không còn để lại kỳ mới bị nhân đôi; hoàn thành từ màn chi tiết và widget nay tạo kỳ tiếp theo.
- Nút "Hoàn tác" không còn bị thông báo khác chiếm mất.
- Hoàn thành nhanh không còn xoá ảnh "Sau" đã chụp trước đó.
- Lưu thẻ vào thư viện trên Android 7–9; khôi phục bản sao lưu trên 2000 mục; xoá thư mục trùng tên không cuốn theo việc; ảnh nháp được giữ 24 giờ.
- Migration từ database v1 giữ đúng trạng thái, mức ưu tiên và bước nhỏ.
- Thêm test (Robolectric) và bước CI kiểm tra file schema Room.

## [3.3.3] - 2026-12-15
### Sửa dứt điểm lỗi `java.lang.VerifyError` trên ART Android 17 / API 37 (HyperOS 4) khi mở chi tiết công việc
- **Khắc phục nguyên nhân gốc `Verifier rejected class TaskDetailScreen` (`TaskDetailScreen.kt`, `TaskDetailSections.kt`):**
  - Xác định trực tiếp qua `CrashLogStore` trên máy Xiaomi HyperOS 4 (`API 37`): `TaskDetailScreen` nguyên khối dài hơn 1.290 dòng chứa hàm cục bộ `buildSnapshot(...)` với 10 tham số mặc định bắt giữ 11 biến `MutableState`, khiến tổ hợp Kotlin 2.0.21 + R8 tạo bytecode gộp thanh ghi bị bộ xác thực ART API 37 từ chối bằng `java.lang.VerifyError`.
  - Gỡ bỏ hoàn toàn các hàm cục bộ (`buildSnapshot`, `handleBackPress`, `openDueDatePicker`, `addSubtask`) khỏi hàm `@Composable`, chuyển sang hàm top-level thuần không bắt giữ trạng thái.
  - Tách `TaskDetailScreen` thành 7 phân khu `@Composable` nhỏ gọn trong `TaskDetailSections.kt` (`TaskDetailTopBar`, `TaskDetailMediaSection`, `TaskDetailMetaChipsRow`, `TaskDetailScheduleRow`, `TaskDetailSubtasksCard`, `TaskDetailBottomBar`, `TaskDetailTitleAndNote`) giúp giảm hơn 7 lần kích thước bytecode của phương thức `TaskDetailScreen`.
- **Nâng cấp bộ chẩn đoán cục bộ (`CrashLogStore.kt`):** Mở rộng độ dài thông điệp lỗi lưu trữ lên `1200` ký tự để không bị cắt ngắn các thông điệp ART chi tiết.

## [3.3.2] - 2026-12-15
### Sửa triệt để lỗi văng ứng dụng khi bấm mở công việc từ màn "Việc hôm nay"
- **Gỡ bỏ lớp `GraphicsLayer` / AGSL lồng nhau trên thanh Dock (`SnapPopComponents.kt`, `LiquidGlass.kt`):**
  - Tắt `useBackdrop = false` cho nút chụp tròn đỏ cam giữa thanh Dock (giữ nguyên hiệu ứng kính Vermilion, vệt sáng cong mép, phản xạ đáy và nảy giọt nước) để loại bỏ hoàn toàn tình trạng 2 `GraphicsLayer` + 2 `RuntimeShader` `RenderEffect` lồng nhau bên trong `FloatingBottomDock` (nguyên nhân thoái lui từ v3.2.9 gây văng HWUI/RenderThread khi chuyển từ `HomeScreen` sang `TaskDetailScreen`).
  - Đổi giá trị mặc định của `Modifier.liquidGlass` sang `useBackdrop = false` (chỉ bật tường minh `useBackdrop = true` cho vỏ ngoài `FloatingBottomDock` và các nhãn HUD trực tiếp trên khung ngắm camera).
- **Ổn định vòng đời `RenderEffect`, pha vẽ & chuyển màn hình (`LiquidGlass.kt`, `SnapTaskNavHost.kt`):**
  - Gỡ `localSampleLayer.renderEffect = null` ngay lập tức khi không vẽ kính trực tiếp (`!drewLiveGlass`) và trong `DisposableEffect.onDispose` trước khi Compose giải phóng `GraphicsLayer`.
  - Chuyển `recordedSize` và `isSourceAttached` trên `LiquidGlassBackdropState` sang biến `@Volatile` (không ghi Compose `MutableState` trong `drawWithContent`), đồng thời cập nhật kích thước an toàn ở pha bố cục (`onGloballyPositioned`).
  - Rút gọn hiệu ứng ẩn thanh Dock về `fadeOut(80ms)` (kết thúc trước pha `fadeOut(130ms)` của `HomeScreen`, không còn lớp `slideOutVertically` chồng lên `localSampleLayer` khi mở chi tiết công việc).
  - Bổ sung chặn `pow(max(..., 1e-4))` và vector pháp tuyến độ dài 0 trong shader AGSL để tránh `NaN` trên driver Adreno/Mali.
- **Gia cố `TaskDetailScreen` & Nhật ký sự cố cục bộ (`TaskDetailScreen.kt`, `CompletedBentoTile.kt`, `PhotoFeedTaskCard.kt`, `CrashLogStore.kt`, `FolderManagerScreen.kt`):**
  - Chuyển `SplitLeftClipShape`/`SplitRightClipShape` sang `Outline.Rectangle` có chặn biên hữu hạn, chuẩn hóa tiền tố `file://` đồng nhất và loại bỏ `!!` trên `reminderTime`.
  - Bổ sung `CrashLogStore` 100% cục bộ (chỉ lưu tên ngoại lệ và stack trace kỹ thuật trong `cacheDir`, không ghi dữ liệu cá nhân, tự hiện nút sao chép trong mục Thư mục nếu xảy ra lỗi JVM).

## [3.3.1] - 2026-12-15
### Bỏ hiệu ứng lóe sáng khi bấm nút & làm mượt Liquid Glass màn chụp ảnh
- **Loại bỏ hiệu ứng lóe sáng / chớp trắng khi nhấn (`LiquidGlass.kt`):** Gỡ bỏ vòng lóe `drawDropletTouchOverlay`, xung `glowAnim` và `touchHighlight` trong shader AGSL; giữ lại độ nảy giọt nước đàn hồi (`DropletPressSpring`), đường bẻ cong ánh sáng mép kính (`30px` / `28%`) và không còn biên dịch lại `RuntimeShader` khi bấm nút.
- **Tối ưu độ mượt Liquid Glass phần chụp ảnh (`CameraXEngine.kt`, `CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`, `LiquidGlass.kt`):**
  - Chuyển vòng lấy mẫu khung hình nền sang đồng bộ nhịp VSync (`withFrameNanos`, ~30fps ổn định) thay cho `delay(90L)` (~11fps gây khựng).
  - Tối ưu kích thước bộ đệm đọc `TextureView` xuống `300px` (giảm hơn 2 lần băng thông `glReadPixels`), cache sẵn tham chiếu `TextureView` + `ImageBitmap` (0 cấp phát rác mỗi khung hình) và dùng `FilterQuality.Low` (bilinear phần cứng) thay cho bicubic nặng trên GPU.

## [3.3.0] - 2026-12-15
### Hoàn thiện toàn diện 10 hạng mục ưu tiên phát hành, an toàn dữ liệu, UX & hiệu năng
- **Sẵn sàng Google Play & Bảo mật (`app/build.gradle.kts`, `AndroidManifest.xml`, `file_paths.xml`, `PRIVACY_POLICY.md`, `build_apk.yml`):**
  - Nâng cấp `compileSdk` / `targetSdk` lên **35**, AGP `8.7.3`, Gradle `8.9`, `lifecycle 2.8.7`, `core-ktx 1.15.0`, `activity-compose 1.9.3` và `androidx.exifinterface 1.3.7`.
  - Hỗ trợ ký Release qua biến môi trường/GitHub Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) và bổ sung đóng gói Google Play App Bundle (`bundleRelease` -> `SnapTask-Release-AAB`).
  - Gỡ bỏ các quyền bị Google Play kiểm duyệt/thừa (`USE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`), thu hẹp `FileProvider` xuống `snaps/`, tắt cloud backup (`allowBackup="false"`, giữ chuyển máy trực tiếp có đủ ảnh) và bổ sung `PRIVACY_POLICY.md`.
- **An toàn dữ liệu, Migration Room v4 & Sao lưu cục bộ `.zip` (`AppDatabase.kt`, `TaskEntity.kt`, `BackupManager.kt`, `FileUtils.kt`, `FolderManagerScreen.kt`):**
  - Thêm 4 chỉ mục Room (`isCompleted`, `folderName`, `createdAt`, `(isCompleted, reminderTime)`) và migration tường minh `MIGRATION_1_4`, `MIGRATION_2_4`, `MIGRATION_3_4` (loại bỏ hoàn toàn `fallbackToDestructiveMigrationFrom`).
  - Bổ sung dọn ảnh mồ côi (`pruneOrphanSnaps`) trên luồng nền khi khởi động ứng dụng.
  - Bổ sung tính năng **Sao lưu (.zip)** và **Khôi phục (.zip)** trong mục Thư mục (chống zip-slip & decompression bomb, khôi phục đủ công việc, thư mục, lặp lại và ảnh Trước/Sau).
- **Typography, Quyền riêng tư thông báo & Báo thức (`Type.kt`, `TaskReminderScheduler.kt`, `TaskReminderReceiver.kt`, `BootReceiver.kt`):**
  - Gán `BeVietnamPro` đầy đủ cho cả **15/15 style Material 3** (khắc phục fallback Roboto ở `bodyLarge`).
  - Chỉ dùng `setAlarmClock` cho chế độ **Báo thức (`ALARM`)**; chế độ **Thông báo (`NOTIFICATION`)** dùng `setExactAndAllowWhileIdle`.
  - Chuyển màu thông báo sang Đỏ son `#CC321B`, bật `VISIBILITY_PRIVATE` kèm bản công khai che nội dung/ảnh ngoài màn hình khóa, khởi tạo channel ngay khi mở app và khôi phục lịch khi người dùng cấp quyền exact alarm (`BootReceiver`).
- **Tính năng UX cốt lõi & Kiến trúc `ViewModel` (`SnapTaskViewModel.kt`, `HomeScreen.kt`, `TaskDetailScreen.kt`, `TaskDetailDialogs.kt`, `TaskRepositoryImpl.kt`):**
  - Trích xuất `SnapTaskViewModel` với `SnackbarHost` toàn cục, xử lý lỗi tập trung cho mọi thao tác DB/lưu trữ và hỗ trợ đổi giao diện 3 chế độ (**Theo hệ thống / Sáng / Tối**).
  - Bổ sung **Tìm kiếm trực tiếp**, **Sắp xếp** (`Ưu tiên`, `Mới nhất`, `Hạn chót`), hộp thoại **Xác nhận xóa** kèm **Hoàn tác (Undo)** giữ nguyên ảnh cho tới khi đóng thông báo, và kích hoạt cơ chế **Lặp lại thực sự** (tự tạo kỳ tiếp theo khi hoàn thành).
  - Chuyển trạng thái nháp camera sang `rememberSaveable` (giữ ảnh và ghi chú khi xoay máy).
- **Hiệu năng, Accessibility & Tối ưu mã nguồn (`ImageCompressor.kt`, `SnapFileHelpers.kt`, `SnapPopComponents.kt`, `SharePosterRenderer.kt`):**
  - Sửa lỗi `&& -> ||` gây OOM trên ảnh siêu dài/panorama trong `ImageCompressor.calculateInSampleSize` kèm retry `OutOfMemoryError`.
  - Loại bỏ toàn bộ lời gọi `File.exists()` trên Main Thread UI, giảm nhịp lấy khung hình nền camera xuống ~11fps, dọn sạch 7 cảnh báo Kotlin và tách `TaskDetailDialogs.kt` + `SharePosterRenderer.kt`.
  - Bổ sung vùng chạm `>= 48dp`, TalkBack semantics (`heading`, `selected`), chống cắt chữ cỡ lớn và giới hạn chiều rộng tối ưu cho tablet (`460dp` dock / `680dp` feed).

## [3.2.9] - 2026-12-15
### Sửa đè khung màn Hôm nay, rút gọn dải nút lọc, kích hoạt Liquid Glass + loang sáng cho nút cam thanh Dock & nảy giọt nước toàn ứng dụng
- **Sửa triệt để lỗi đè khung `Chưa có việc nào` (`HomeScreen.kt`):** Đặt `.onSizeChanged` trước `.statusBarsPadding()` trên header nổi cố định để đo đủ chiều cao gồm thanh trạng thái (`+ 6dp` khoảng đệm), bảo đảm nội dung `LazyColumn` luôn bắt đầu sạch sẽ dưới dải nút lọc trên mọi độ phân giải/tai thỏ.
- **Rút gọn giao diện màn Hôm nay (`HomeScreen.kt`, `WeekStripRow.kt`, `FeedEmptyCard.kt`):** Gom dải nút lọc xuống **1 hàng kính lỏng duy nhất** (ưu tiên 3 nút chính `Cần làm`, `Đã xong`, `Gấp & Trễ` trên khung nhìn đầu như bản preview; cuộn ngang để mở rộng `Trước / Sau` và thư mục), gọn hóa hàng tuần lịch (`48dp`) và thẻ trống.
- **Liquid Glass thật + hiệu ứng loang vệt sáng cho nút cam giữa & thanh Dock (`SnapPopComponents.kt`, `LiquidGlass.kt`):**
  - Bật `useBackdrop = true` cho nút chụp tròn đỏ cam giữa thanh Dock để chạy shader AGSL bẻ cong ánh sáng mép kính trực tiếp qua nền đang cuộn (kèm truyền sáng mỏng hơn ở mép cong `mix(0.76, 1.0, t)`).
  - Bổ sung xung sáng `glowAnim` và gợn sóng kép (`drawDropletTouchOverlay` + AGSL `localBloom`) khi chuyển tab hoặc bấm nút cam giữa, tạo đúng hiệu ứng **loang vệt sáng** trên cả vỏ kính thanh Dock lẫn viên chọn trượt.
- **Phủ vật lý nảy giọt nước & Liquid Glass cho toàn bộ nút tương tác trong app (`LiquidGlass.kt`, `SnapMotion.kt`, `BoardScreen`, `CalendarScreen`, `HeatmapScreen`, `FolderManagerScreen`, `TaskDetailScreen`, `ReminderPickerDialog`, `QuickNoteBottomSheet`, `CompletedBentoTile`, `HomeHeader`):**
  - Chuyển hoạt ảnh nhấn của `Modifier.liquidGlass` và `Modifier.pressScale` sang `Animatable` có lực bật đàn hồi khi nhả ngón tay (`initialVelocity` đối xứng ngang/dọc) và phát vệt sáng loang ngay lập tức kể cả khi chạm nhanh `40ms`.
  - Bổ sung phản xạ sáng đáy kính (`bottomCausticBrush`) cho các nút không lấy nền camera, và chuyển toàn bộ nút còn lại trên 10 màn hình + hộp thoại hẹn giờ / ghi chú nhanh sang `liquidGlass` + `pressScale`.

## [3.2.8] - 2026-12-15
### Đồng bộ 1:1 giao diện Android theo bản Preview Liquid Glass đã duyệt (Sáng & Tối)
- **Bảng màu & Chất kính Liquid Glass (`Color.kt`, `LiquidGlass.kt`):** Đồng bộ chính xác bảng màu Giấy son (`#F7F3EC`) và Mực đêm (`#11100E`) đạt chuẩn tương phản WCAG AA; tinh chỉnh sắc kính tối mờ sâu kiểu thủy tinh khói (`fallbackFillTop/Bottom`) cho các nút không lấy nền camera, giữ chuẩn bẻ cong ánh sáng mép kính `30px` / `28%` và độ nảy giọt nước `Êm (0.62)`.
- **Màn hình Việc hôm nay (`HomeScreen.kt`, `HomeHeader.kt`, `WeekStripRow.kt`, `PhotoFeedTaskCard.kt`, `CompletedBentoTile.kt`):**
  - Chuyển đầu trang sang **header nổi cố định** với nền chuyển mờ dần để thẻ ảnh cuộn xuyên mượt phía sau các nút lọc và thanh Dock.
  - Hiển thị nút chuỗi ngày hoàn thành (`🔥 N`) cùng nút đổi Sáng/Tối dạng kính tròn, gỡ các đường kẻ ngang rườm rà ở hàng tuần lịch.
  - Dựng lại thẻ công việc ảnh tràn viền bo góc `20dp` cao `194dp` có lớp phủ đáy mịn, huy hiệu thư mục mờ góc trái, nút hoàn thành kính tròn góc phải và hài hòa lưới hoàn thành 2 cột.
- **Màn hình Chụp ảnh (`CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`, `CameraXEngine.kt`):**
  - Đưa thanh nhập kính `"Gõ tên việc cần làm..."` vào thẳng đáy khung ngắm live (dưới cụm `1×` / `EV`) để nhập tiêu đề trước hoặc sau khi chụp đều liền mạch.
  - Cho phép chạm trực tiếp huy hiệu `FLASH BẬT` để đổi chế độ đèn, đồng bộ bo góc khung ngắm `28dp` và tỷ lệ cụm nút chụp `74dp` / `48dp`.
- **Thanh Dock Giọt Nước (`SnapPopComponents.kt`):** Đồng bộ chiều cao `64dp` (`32dp` bo tròn), nút chụp trung tâm `48dp`, tăng độ sáng chữ/biểu tượng tab đang chọn trong nền tối (`#FFD8CF`), và kích hoạt gợn sóng khúc xạ trên vỏ kính thanh Dock mỗi khi chuyển tab (`rippleTrigger` / `rippleOriginX`).

## [3.2.7] - 2026-12-15
### Sửa triệt để lỗi văng ứng dụng khi mở chi tiết công việc từ màn Hôm nay
- **Cố định vòng đời `GraphicsLayer` trong `LiquidGlass.kt`:** Giữ cố định chuỗi modifier của `liquidGlassBackdropSource` khi `enabled` đổi trạng thái, không giải phóng sớm `localSampleLayer` khi thanh Dock đang chạy hoạt ảnh ẩn (`AnimatedVisibility`), luôn đọc `currentBackdrop`/`currentSpec` qua `rememberUpdatedState` trong `onDrawBehind`, chuẩn hóa toàn bộ hàm `smoothstep(edge0, edge1, x)` đơn điệu đúng chuẩn SkSL/Vulkan và chặn tràn alpha/NaN trong hiệu ứng gợn sóng giọt nước.
- **Cô lập `dockBackdropState` trong `SnapTaskNavHost.kt`:** Tách nguồn nền thanh Dock vào riêng nhánh 5 tab chính để màn chi tiết (`TaskDetailScreen`), màn chụp và thẻ chia sẻ không bao giờ bị xung đột `RenderNode` khi chuyển cảnh; bọc các màn theo `key(selectedTask.id)`.
- **Gỡ lồng `GraphicsLayer` trong vùng cuộn của `TaskDetailScreen.kt`:** Loại bỏ ghi `GraphicsLayer.record()` chồng bên trong `verticalScroll` (trên thẻ ảnh Trước/Sau) và chuyển hiệu ứng mở màn chi tiết ở `SnapMotion.kt` sang GPU alpha fade thuần nhẹ, tránh lỗi HWUI `RenderThread` trên Android 13-15 / Xiaomi HyperOS.

## [3.2.6] - 2026-12-15
### Liquid Glass viền cong kiểu iPhone, Camera sắc nét & chuyển động giọt nước
- **Chống vỡ nhòe riêng cho Camera HUD:** Nâng bộ đệm lấy mẫu live `TextureView` từ `220px` lên `440px` (gấp 4 lần mật độ điểm ảnh, vẫn dùng 2 buffer tái sử dụng nhẹ RAM) kèm `FilterQuality.High`, hạ độ mờ `CameraOverlay` xuống `2.0dp` và tự kẹp biên khúc xạ theo kích thước nút (`minDim * 0.28`) để các nút nhỏ `1×`, `EV`, `FLASH` đọc cực nét.
- **Shader AGSL bẻ cong ánh sáng sát viền (`30px` / `28%`):** Tập trung đường cong thấu kính Snell vào dải mép cong `28%` (`rimRatio = 0.28f`) theo mật độ màn hình, giữ phần tâm kính phẳng trong, thêm phản xạ sáng mép trong (inner caustic) và giữ viền Fresnel siêu mảnh.
- **Chuyển động giọt nước mượt mà (`dampingRatio = 0.62`):** Bổ sung biến dạng đàn hồi `scaleX/scaleY` theo kích thước nút, gợn sóng khúc xạ + vầng sáng hội tụ từ đúng vị trí ngón tay chạm (`PressInteraction.Press`) trên cả shader AGSL và fallback, đồng thời nâng cấp viên chọn thanh Dock giãn mềm theo vận tốc trượt (`SnapMotion.DropletDockSpring`).

## [3.2.5] - 2026-12-15
### Cải tiến giao diện & Liquid Glass
- Đưa độ mạnh khúc xạ quang học AGSL về mức tự nhiên (`24px - 34px`), giảm mạnh độ đậm viền kính xuống đường hairline mảnh tinh tế (`0.75dp`), bỏ lớp vẽ viền chồng dày ở bản 3.2.4.
- Giữ nguyên hiệu ứng Liquid Glass trực tiếp trên màn hình chụp qua bộ đệm `TextureView` an toàn và mở rộng đồng bộ nền kính khi cuộn trên cả 4 tab thanh dock (`Hôm nay`, `Lịch / Heat map`, `Bảng`, `Thư mục`).

### Dọn code, sửa lỗi nhỏ & tối ưu kho lưu trữ
- Tách lớp dùng chung `BaseFocusGlanceWidget` cho `SnapTaskWidget` và `LocketFocusWidget` (loại bỏ ~120 dòng trùng lặp).
- Xóa nút debug `TEST THỬ (SAU 5 GIÂY)` khỏi hộp chọn giờ nhắc (`ReminderPickerDialog`), thay bằng nút `+5 phút` thực tế và bổ sung hướng dẫn cấp quyền Báo thức chính xác trên Android 12+.
- Sửa toàn bộ cảnh báo Lint ứng dụng có thể khắc phục: lambda `Modifier.offset` ở `SnapSwitch`, bỏ nhánh `SDK_INT >= M` thừa ở `TaskReminderScheduler`, chuẩn hóa tài nguyên chuỗi `@string` ở `widget_error_layout.xml` và khai báo `tools:targetApi="s"` cho 3 file cấu hình widget.
- Gỡ bỏ các tham số truyền thừa (`onSelectDockTab`, `onOpenCamera`) và import không dùng trên các màn hình chính; tối ưu `FolderManagerScreen` chỉ đo dung lượng đĩa khi số ảnh hoặc cache thay đổi.
- Dọn sạch các tệp di sản v1/v2 khỏi Git (`open_apk_folder.bat`, `start_preview.bat`, `preview/index.html`), chuẩn hóa `.gitignore`, cập nhật `README.md`, `CHANGELOG.md` và `PROGRESS.md`.

## [3.2.4] - 2026-12-15
- Khôi phục hiệu ứng Liquid Glass trực tiếp trên `CameraCreatorScreen` và `CameraAfterProofScreen` bằng cơ chế chụp khung hình thu nhỏ (`<= 220px`) 2 bộ đệm luân phiên trực tiếp từ `TextureView`, tránh hoàn toàn việc ghi `AndroidView` vào `GraphicsLayer`.
- Bổ sung đồng bộ `invalidateFrame()` khi `AsyncImage` tải xong ảnh, khi kéo thanh tách đôi Trước/Sau và khi cuộn `HomeScreen`.

## [3.2.3] - 2026-12-15
- Sửa triệt để các nguyên nhân gây sập ứng dụng: loại bỏ ghi lồng `GraphicsLayer.record()` ở `TaskDetailScreen`, chặn cấp phát `GraphicsLayer`/`RuntimeShader` thừa khi không có nền, cache `RenderEffect` bất biến theo khóa, bọc an toàn `SplashScreen.iconView` trên HyperOS và đặt `withTimeoutOrNull(8s)` cho 3 `BroadcastReceiver`.
- Sửa triệt để cả 3 widget: nâng Jetpack Glance lên `1.1.1`, bổ sung đầy đủ luật R8 cho Glance/Protobuf/WorkManager/DataStore + `res/raw/keep.xml`, thay `OpenTaskActionCallback` bằng `actionStartActivity` tuân thủ BAL Android 12+, chuyển dữ liệu widget sang thu `Flow` trực tiếp trong `provideContent`, gom nhóm cập nhật bằng `Mutex` và thêm `widget_error_layout.xml`.
- Sửa lỗi chụp Flash không có ánh sáng trên Xiaomi/HyperOS bằng cơ chế **Torch-Synced AE-Converged Capture** và đặt thứ tự bấm Flash sang `Tắt -> Bật -> Tự động -> Đèn pin`.

## [3.2.2] - 2026-12-15
- Sửa thanh đen trên đỉnh tai thỏ/đục lỗ bằng `notch.config` và `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`.
- Gom nhóm các tab dưới thanh dock vào chung một host trạng thái kèm viên kính chọn trượt lò xo, loại bỏ hiện tượng giật thanh dock khi chuyển tab.
- Khôi phục khung ngắm camera bo góc Locket gọn gàng.

## [3.2.1] - 2026-12-14
- Nâng CameraX lên `1.4.1`, giới thiệu shader AGSL Liquid Glass (`RuntimeShader` trên API 33+), sửa lỗi thanh trượt Trước/Sau, lật thẻ 3D và lớp gióng góc ảnh Trước khi chụp ảnh Sau.

## [3.2.0] - 2026-12-14
- Chuyển thanh dock cố định sang Liquid Glass, đồng bộ giao diện màn chụp theo chế độ Sáng/Tối, vẽ lại biểu tượng Bảng 2 cột và xây dựng `CameraXEngine` lấy nét/zoom/EV.

## [3.1.0] - 2026-12-14
- Tái thiết kế giao diện **Vermilion Paper** kèm logo **Shutter Seal**, nâng cấp **Kotlin 2.0.21 + KSP**, Compose BOM `2024.10.01`, SplashScreen AVD và bộ chuyển cảnh GPU nhẹ.

## [3.0.0] - 2026-10-30
- Kiến trúc hoàn chỉnh 10 màn hình, Room `version = 3`, 3 widget Glance, hệ thống nhắc giờ / báo thức và bộ kiểm thử tự động trên GitHub Actions.
