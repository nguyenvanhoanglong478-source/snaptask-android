# Lịch sử chỉnh sửa bởi trợ lý AI

Ghi lại những gì trợ lý AI đã sửa, để người (hoặc AI khác) làm tiếp biết lý do và không vô tình làm ngược lại.
Mục mới nhất đặt trên cùng. Lịch sử phiên bản chung vẫn ở [CHANGELOG.md](../CHANGELOG.md).

---

## 2026-12-23 · Antigravity · `v3.9.7` (`versionCode = 37`): sửa toàn diện 10 lỗi Widget màn hình chính & đồng bộ tức thì

- **Nhánh:** `main` (tiếp nối sau `ed166c4` của `v3.9.6`).
- **Nội dung đã sửa:**
  - Nút `+ Chụp việc mới` chuyển sang `WidgetIntentFactory.openCameraIntent()` (`MainActivity.ACTION_OPEN_CAMERA`); bổ sung `activeReminderTime` và `photoCacheKey` trong `WidgetDataSupport.kt`.
  - Chuyển giải mã ảnh của `BaseFocusGlanceWidget` sang `LaunchedEffect(photoKey)` trên `Dispatchers.IO` và dùng `loadedPhoto: Pair<String?, Bitmap?>` trên cả 2×2 và `NotionStackWidget` để tránh giật luồng composition và tránh chớp nhầm ảnh cũ khi chuyển việc.
  - Bổ sung `getPendingTasksForWidgetFlow()`, `getCompletedCountFlow()`, `getTotalCountFlow()` trong `TaskDao.kt` (+ `FakeTaskDao` trong `TaskRepositoryImplTest.kt`), tách offset theo `widgetId` kèm `clearWidgetOffsets` ở `onDeleted`, hủy debounce thừa trong `updateAllWidgets` và tách `updateFocusWidget`.
  - Gọi `SnapTaskWidgetUpdater.requestUpdate(context)` trong `TaskReminderReceiver.kt`, bọc `LocaleHelper.wrapBaseContext` trong 3 widget + `WidgetFallbackRenderer`, bỏ scrim tối trên thẻ không ảnh, mở rộng vùng chạm và bổ sung `widget_error_layout` Dark mode + `widget_preview_2x2.xml` / `widget_preview_4x2.xml`.
  - Mở rộng `WidgetTaskSelectorTest.kt`, nâng `versionCode = 37`, `versionName = "3.9.7"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-23 · Antigravity · `v3.9.6` (`versionCode = 36`): đưa `rimStrength` (Fresnel + Caustic) của toàn bộ nút Liquid Glass về `0`

- **Nhánh:** `main` (tiếp nối sau `b3e7e21` của `v3.9.5`).
- **Nội dung đã sửa:**
  - Đặt `rimStrength = 0f` cho toàn bộ 13 cấu hình Sáng/Tối trong `LiquidGlassSpecs.kt` (`Neutral`, `Dock`, `Selected`, `Accent`, `CameraOverlay`, `Success`, `Urgent`).
  - Bọc tính toán Fresnel + inner caustic trong `LiquidGlassShader.kt` bằng `if (rimStrength > 0.001)` và đồng bộ `LiquidGlass.kt` (`drawFallbackCrystalGlass` + nhánh blur API 31-32) để chỉ vẽ `bottomCausticBrush` và `rimBrush` khi `rimStrength > 0.001f`, giữ nguyên `fallbackOuterEdge` mảnh giúp nút nền Sáng không bị chìm vào nền `#F7F3EC`.
  - Cập nhật `VermilionThemeTest.kt` (`spec.rimStrength == 0.0f`), nâng `versionCode = 36`, `versionName = "3.9.6"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-23 · Antigravity · `v3.9.5` (`versionCode = 35`): căn đều các ô Heat map và nhóm lưới cả năm theo từng tháng

- **Nhánh:** `main` (tiếp nối sau `e119ed5` của `v3.9.4`).
- **Nội dung đã sửa:**
  - Tách logic dựng lưới Heat map sang `HeatmapLayout.kt` (`buildRolling12Weeks`, `buildYearMonthBlocks`), tái cấu trúc `HeatmapScreen.kt` để tách dải nhãn tháng ra khỏi cột ô tuần, đồng bộ chiều cao trục thứ (`10.sp`, `includeFontPadding = false`), chia đều ô 12 tuần theo chiều rộng thẻ và nhóm chế độ cả năm thành 12 khối tháng riêng biệt tự cuộn tới tháng hiện tại.
  - Bổ sung unit test `HeatmapLayoutTest.kt`, nâng `versionCode = 35`, `versionName = "3.9.5"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-21 · Antigravity · `v3.9.4` (`versionCode = 34`): bỏ đọc Bitmap trực tiếp trên luồng camera sống (Hướng 1) & phát hành v3.9.4

- **Nhánh:** `main` (tiếp nối sau `bac267b` của `v3.9.3`).
- **Nội dung đã sửa:**
  - Gỡ bỏ hoàn toàn vòng lặp `BindLiveCameraBlur` và `TextureView.getBitmap()` trong `CameraXEngine.kt`, `CameraCaptureLogic.kt`, `CameraFrostedBlur.kt`, `CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`; bật `SurfaceView` (`PERFORMANCE`) trên Android 13+ và máy RAM thấp (`CameraPreviewSurface.kt`).
  - Dùng lớp phủ bán trong suốt phần cứng (`0ms` độ trễ, không `Bitmap`) khi đang soi camera, giữ làm mờ Gaussian `RenderEffect` qua `GraphicsLayer` trên ảnh tĩnh sau khi chụp và giữ Liquid Glass ở các nút ngoài khung ngắm.
  - Cập nhật `CameraCaptureLogicTest.kt`, nâng `versionCode = 34`, `versionName = "3.9.4"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-21 · Antigravity · `v3.9.3` (`versionCode = 33`): sửa triệt để giật và lệch blur khung camera khi xoay ngang hoặc đổi cam trước/sau

- **Nhánh:** `main` (tiếp nối sau `06de0cb` của `v3.9.2`, gồm `fcc08bc` và commit phát hành `v3.9.3`).
- **Nội dung đã sửa:**
  - Nâng cấp `CameraXEngine.kt` (`PreviewView.previewStreamState`, `isRebinding`, ma trận `blurDrawMatrix` 240px khớp `PreviewView`, `syncTargetRotation`), `CameraPreviewSurface.kt` (`onRelease`), `CameraCaptureLogic.kt` (`CAMERA_BLUR_SETTLE_DELAY_MS = 180L`, `CAMERA_BLUR_FRAME_INTERVAL_NANOS = 40_000_000L`, `isLiveBlurSizeCompatible`) và `CameraFrostedBlur.kt` (tan/hiện mượt `160ms` và kiểm tra kích thước bitmap trước khi vẽ).
  - Bổ sung unit test trong `CameraCaptureLogicTest.kt` và nâng `versionCode = 33`, `versionName = "3.9.3"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-21 · Antigravity · `v3.9.2` (`versionCode = 32`): thay kính khung camera bằng frosted blur, tối ưu mã thừa & phát hành v3.9.2

- **Nhánh:** `main` (tiếp nối sau `7b35542` của `v3.9.1`, gồm `29ebe2d` và commit phát hành `v3.9.2`).
- **Nội dung đã sửa:**
  - Chuyển các HUD bên trong khung camera (`CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`, `CameraPreviewSurface.kt`, `CameraCreatorHud.kt`, `CameraCreatorCapturedView.kt`, `CameraAfterProofHud.kt`) sang `CameraFrostedBlur.kt` (`RenderEffect.createBlurEffect` + buffer `240px` nhẹ trong `CameraCaptureLogic.kt` / `CameraXEngine.kt`), giữ Liquid Glass cho toàn bộ các nút ngoài khung camera, thanh dock và màn hình khác.
  - Dọn mã thừa ở `LiquidGlassBackdrop.kt`, `LiquidGlass.kt`, `LiquidGlassShader.kt`, `LiquidGlassSafety.kt`, `LiquidGlassSpecs.kt`, `SnapMotion.kt`, `SnapPopComponents.kt`, `CameraAfterProofControls.kt` và đồng bộ `LiquidGlassSafetyTest.kt`, `VermilionThemeTest.kt`, `CameraCaptureLogicTest.kt`.
  - Nâng `versionCode = 32`, `versionName = "3.9.2"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-21 · Antigravity · `v3.9.1` (`versionCode = 31`): đổi bộ logo ứng dụng & splash animation mới

- **Nhánh:** `main` (tiếp nối sau `0742eaa` của `v3.9.0`).
- **Nội dung đã sửa:**
  - Cập nhật `ic_launcher_background.xml` (gradient `#E24329 -> #B82612`), `ic_launcher_foreground.xml` (vòng ống kính `#FFFDF9` + chấm flash `#D4FF3A` trong vùng an toàn `66dp`), `ic_launcher_monochrome.xml` (Android 13+ themed icons) và `avd_snaptask_splash.xml` (animated splash vector đồng bộ biểu tượng mới).
  - Bổ sung biểu tượng `docs/play_store/app_icon_512x512.png` (`512×512`) và nâng `versionCode = 31`, `versionName = "3.9.1"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.

---

## 2026-12-21 · Antigravity · `v3.9.0` (`versionCode = 30`): 6 tính năng hằng ngày (Cài đặt gọn, Ảnh Trước, Shortcuts/Tile, Lặp lại/Snooze, Recap Poster, Chọn hàng loạt) + chuẩn Google Play (`targetSdk = 36`, UI Tests, Store Assets)

- **Nhánh:** `main` (tiếp nối sau `7fbf489` của `v3.8.0`).
- **Nội dung đã sửa và lý do:**
  1. **Mục Cài đặt gọn & Ngôn ngữ trong app (`AppSettingsRepository.kt`, `LocaleHelper.kt`, `locales_config.xml`, `AppSettingsSection.kt`, `FolderManagerScreen.kt`, `MainActivity.kt`, `ImageCompressor.kt`):**
     - Cho phép chọn Giao diện (`Hệ thống / Sáng / Tối`), Ngôn ngữ (`Theo máy / Tiếng Việt / English` qua `LocaleManager` API 33+ và `attachBaseContext` API < 33), Màn hình khởi động (`Máy ảnh / Hôm nay`), Chất lượng ảnh nén (`Gọn 960px/68%`, `Cân bằng 1280px/78%`, `Nét 1600px/86%`), Báo lại mặc định (`10p / 30p / 1g`) và Phản hồi rung (`LocalHapticFeedback` với `NoOpHapticFeedback`).
  2. **Thêm / Chụp lại Ảnh Trước (`CameraAfterProofScreen/Hud/Controls.kt`, `TaskDetailScreen.kt`, `TaskDetailSections.kt`, `ScreenState.CAMERA_BEFORE_REPLACE`, `SnapTaskViewModel.saveBeforePhoto`):**
     - Tái sử dụng luồng camera hậu kiểm với cờ `captureBeforeOnly` (ẩn lớp ghost/caption sau, tự dọn ảnh Trước cũ khi thay thế) và thêm nút CTA ở ghi chú chữ chưa có ảnh.
  3. **App Shortcuts & Quick Settings Tile (`shortcuts.xml`, `ic_shortcut_*.xml`, `ic_qs_tile_camera.xml`, `SnapTaskQuickTileService.kt`, `AndroidManifest.xml`, `proguard-rules.pro`):**
     - Bổ sung 3 lối tắt tĩnh (`Chụp việc`, `Ghi chú`, `Hôm nay`) qua `ACTION_OPEN_CAMERA` / `ACTION_OPEN_QUICK_NOTE` / `ACTION_OPEN_TODAY` (kèm `openQuickNoteSignal` tự reset sau khi mở sheet) và ô Quick Settings Tile cho Android 7.0+ (dùng `PendingIntent` trên Android 14+).
  4. **Lặp lại & Báo lại linh hoạt (`FolderPreferencesRepository.kt`, `DateTimeUtils.kt`, `TaskOptionPickers.kt`, `TaskReminderReceiver.kt`, `NotificationActionReceiver.kt`):**
     - Thêm `RepeatCadence.WEEKDAYS` (T2–T6) và `MONTHLY` (giữ đúng ngày cuối tháng), hộp thoại `TaskRepeatPickerDialog` dùng chung cho Camera và Chi tiết việc, cùng 2 nút báo lại động theo mức mặc định và mức phụ (`10p/30p/1g`). Xóa 3 khóa XML báo lại 10p cũ tránh `UnusedResources`.
  5. **Xuất Poster Tổng kết tuần & Dùng chung Gallery (`GalleryUtils.kt`, `WeeklyRecapPosterRenderer.kt`, `WeeklyRecapScreen.kt`, `SharePosterRenderer.kt`, `ShareCardScreen.kt`):**
     - Gom `saveBitmapToGallery`, `createShareImageUri` và `decodeSampledFile` vào `GalleryUtils` dùng chung; dựng poster `1080×1680` (có fallback `720×1120` `RGB_565` khi OOM và recycle từng bitmap) kèm nút Lưu / Chia sẻ ngay trên `WeeklyRecapScreen`.
  6. **Chọn nhiều việc trên Hôm nay (`PhotoFeedTaskCard.kt`, `QuickNoteFeedCard.kt`, `CompletedBentoTile.kt`, `HomeBulkActionBar.kt`, `HomeScreen.kt`, `TaskRepository*.kt`):**
     - Giữ lâu thẻ/ô để chọn nhiều việc (`LongArray` Bundle-safe + `BackHandler`), thanh thao tác nổi trên Dock để Hoàn thành, Đổi thư mục (`TaskFolderPickerDialog`) hoặc Xóa hàng loạt trong transaction Room.
  7. **Sẵn sàng Google Play (`targetSdk = 36`, Emulator UI Tests, Store Assets):**
     - Nâng `compileSdk = 36`, `targetSdk = 36`, AGP `8.9.1`, Gradle `8.11.1`; mở rộng unit tests (`AppSettingsRepositoryTest`, `DateTimeUtilsTest`, `TaskRepositoryImplTest`, `WeeklyRecapPosterRendererTest`, `BilingualI18nUiTest`) và `SnapTaskAppSmokeTest`; thêm `docs/privacy-policy.html`, `docs/play_store/STORE_LISTING_VI.md`, `STORE_LISTING_EN.md`, `feature_graphic_1024x500.png` và cập nhật `PRIVACY_POLICY.md`.
- **Quy tắc cần giữ đã bảo toàn:** Room schema giữ nguyên `version = 4`, không tạo `fun` cục bộ bên trong `@Composable`, không chạm `FloatingBottomDock` / `LiquidGlass` (`useBackdrop`).
- **Kiểm chứng:** Sẽ xác minh toàn bộ bằng `build_apk.yml`, `ui_tests.yml` (Emulator API 34) và quy trình phát hành `release.yml` trên tag `v3.9.0`.

---

## 2026-12-20 · Antigravity · `v3.8.0` (`versionCode = 29`) & ghi nhận `v3.7.1` (`versionCode = 28`): hoàn thiện song ngữ toàn app, `PluralsCandidate = 0`, `rememberSaveable` & tối ưu `SnapSegmentedControl`

- **Nhánh:** `main` (tiếp nối sau `78c8b3d` của `v3.7.1`).
- **Ghi nhận mốc `v3.7.1` (`78c8b3d`, `versionCode = 28`):** Sửa dứt điểm lỗi chớp đen/tối ở `FloatingBottomDock` khi chuyển tab bằng `.background(colors.bg)` đục trong `SnapTaskNavHost`, `drawRect(activeBackdropBg)` trong `LiquidGlass.kt`, đồng bộ `dockBackdropState` theo từng khung hình suốt thời gian chuyển đổi và chỉnh `fadeOut` `145ms` ở `SnapMotion.kt`.
- **Nội dung đã sửa ở `v3.8.0` và lý do:**
  1. **`SnapSegmentedControl` (`SnapPopComponents.kt`):** Đổi `.offset(x = indicatorOffset)` sang lambda `.offset { IntOffset(indicatorOffset.roundToPx(), 0) }` để xóa cảnh báo `UseOfNonLambdaOffsetOverload` và tăng chiều cao mục chọn từ `42.dp` lên `48.dp`.
  2. **Lưu trạng thái hộp thoại khi xoay màn hình:** Đổi các state popup/hộp thoại trong `CameraCreatorScreen`, `TaskDetailScreen`, `QuickNoteBottomSheet`, `FolderManagerScreen` và `ReminderPickerDialog` sang `rememberSaveable`.
  3. **Hoàn thiện song ngữ VI / EN & chuẩn hóa `<plurals>` toàn ứng dụng:**
     - Chuyển toàn bộ chuỗi còn lại ở ViewModel, thông báo, màn Hình/Chụp/Chi tiết/Bảng/Lịch/Heatmap/Nhìn lại tuần/Chia sẻ (`ShareCardScreen` + `SharePosterRenderer`), Quản lý thư mục và 3 Glance Widget (`FocusTaskWidget2x2`, `NotionStackWidget`) sang `values/strings.xml` & `values-en/strings.xml` (468 chuỗi + 22 `<plurals>` khớp 1-1, `0` chuỗi dư/thiếu).
     - Bổ sung `FolderNames.displayName` / `localizedFolderName`, `DateTimeUtils` bản nhận `Context`, `@StringRes labelRes` trên `TaskPriority`/`RepeatCadence`/`FolderColorPreset`, đồng thời giữ nguyên mọi khóa lưu trữ Room v4 và overload JVM thuần cho unit test; mở rộng `BilingualI18nUiTest`.
  4. **Tài liệu & phiên bản:** Nâng `versionCode = 29`, `versionName = "3.8.0"`, đồng bộ `CHANGELOG.md`, `README.md`, `PROGRESS.md`.
- **Quy tắc cần giữ đã bảo toàn:** Không chạm logic/đồ họa `FloatingBottomDock`, `LiquidGlass` (`useBackdrop`/RGSS) của `v3.7.1`, không thêm `fun` cục bộ trong `@Composable`, không thay đổi Room schema `version = 4`.
- **Kiểm chứng:** Sẽ xác minh toàn bộ qua GitHub Actions `build_apk.yml` và quy trình ký khóa `release.yml` trên tag `v3.8.0`.

---

## 2026-12-20 · Antigravity · `v3.7.0` (`versionCode = 27`): chuyển cảnh tab/nút chọn, popup Thư mục & Độ quan trọng, đồng bộ nền Ghi chú nhanh

- **Nhánh:** `main` (tiếp nối sau `ab8dc59`).
- **Nội dung đã sửa và lý do:**
  1. **Chuyển cảnh mượt giữa các tab & nút chọn (`SnapMotion.kt`, `SnapTaskNavHost.kt`, `SnapPopComponents.kt`, `BoardScreen.kt`, `CalendarScreen.kt`, `HeatmapScreen.kt`, `TaskDetailSections.kt`, `ShareCardScreen.kt`, `ReminderPickerDialog.kt`):**
     - Bổ sung `tabIndexForScreen`, `dockTabContentTransition`, `directionalOptionTransition` và bọc `AnimatedContent` theo hướng lựa chọn cho nội dung giữa các tab trong `SnapTaskNavHost` (không chỉnh `FloatingBottomDock` hay `dockBackdropState`).
     - Nâng cấp `SnapSegmentedControl` với viên thuốc `GlassTone.Selected` trượt mượt (`DropletDockSpring`) bằng `BoxWithConstraints` + `IntrinsicSize.Min`, áp dụng luôn cho lựa chọn Thông báo/Báo thức trong `ReminderPickerDialog` và animasi tỷ lệ `ShareCardScreen`.
  2. **Popup chọn Thư mục & Độ quan trọng (`TaskOptionPickers.kt`, `CameraCreatorScreen.kt`, `TaskDetailScreen.kt`, `QuickNoteBottomSheet.kt`):**
     - Tạo `TaskFolderPickerDialog` và `TaskPriorityPickerDialog` top-level với chuỗi song ngữ trong `values/strings.xml` & `values-en/strings.xml` (đồng thời gỡ `calendar_today` dư để sạch cảnh báo `UnusedResources`).
     - Gắn popup thay cho chạm xoay vòng ở `CameraCreatorScreen`, `TaskDetailScreen` và thay hàng chip cuộn ngang trong `QuickNoteBottomSheet`.
  3. **Đồng bộ màu nền Ghi chú nhanh & hộp thoại nhắc giờ (`QuickNoteBottomSheet.kt`, `ReminderPickerDialog.kt`):** Chuyển `containerColor` của `ModalBottomSheet` sang `colors.bg` (`tonalElevation = 0.dp`) khớp với màu nền toàn app ở Sáng/Tối, đổi nền các ô nhập bên trong `QuickNoteBottomSheet` sang `colors.surface`.
  4. **Kiểm thử & phiên bản:** Thêm `TaskOptionPickersUiTest`, nâng `versionCode = 27`, `versionName = "3.7.0"`, cập nhật `CHANGELOG.md`, `README.md`, `PROGRESS.md`.
- **Quy tắc cần giữ đã bảo toàn:** Không chạm `FloatingBottomDock`, `LiquidGlass*`, `CameraXEngine`, không thêm `fun` cục bộ trong `@Composable`, không đổi schema Room v4.
- **Kiểm chứng:** Thực hiện qua GitHub Actions `build_apk.yml` (`testDebugUnitTest`, `assembleDebugAndroidTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease`, `Verify Room schemas are committed`).

---

## 2026-12-20 · Antigravity · Hoàn thiện `v3.6.0` (`versionCode = 26`): nền tảng song ngữ Việt/Anh, `assembleDebugAndroidTest` trên CI & căn chỉnh Tablet

- **Nhánh:** `main` (tiếp nối sau `b0d4158`).
- **Nội dung đã sửa và lý do:**
  1. **Nâng cấp cổng CI (`.github/workflows/build_apk.yml`, `.github/workflows/release.yml`):** Thay `compileDebugAndroidTestKotlin` bằng `assembleDebugAndroidTest` (thêm luôn vào `release.yml`) và chặn cứng `MissingTranslation`, `ExtraTranslation`, `StringFormatMatches` trong bước kiểm tra Lint.
  2. **Căn chỉnh Tablet (`HomeScreen.kt`, `ShareCardScreen.kt`):** Bọc cụm nội dung sticky floating header của `HomeScreen` (giữ gradient tràn viền) và nội dung `ShareCardScreen` bằng `widthIn(max = 680.dp)` căn giữa.
  3. **Nền tảng song ngữ Việt/Anh & mã lỗi sao lưu có kiểu (`values/strings.xml`, `values-en/strings.xml`, `BackupCrypto.kt`, `BackupManager.kt`, `SnapTaskViewModel.kt`):**
     - Tạo `values-en/strings.xml` khớp 1-1 với `values/strings.xml` (đầy đủ thứ `T2..CN` / `Mon..Sun`, Lịch, Trang chủ, Sao lưu/Khôi phục, Nhắc bị lỡ, hộp thoại quyền/pin).
     - Bổ sung `BackupErrorCode` và `BackupException` (kế thừa `IOException`) và hàm `resolveBackupErrorMessage` / `formatImportSummary(context, ...)` để lỗi sai mật khẩu hoặc vượt trần giải nén trên máy tiếng Anh không bao giờ bị ghi đè bởi thông điệp ngoại lệ tiếng Việt viết cứng.
     - Nối `CalendarScreen`, `HomeHeader`, `FeedEmptyCard`, `BackupReminderBanner`, `BackupDialogs`, `MissedReminderNotifier`, `ReminderPickerDialog` sang `R.string.*` (giữ nguyên `titleFor(count)` và `formatImportSummary(imported, skipped, photos)` tương thích ngược với test JVM thuần).
  4. **Kiểm thử & tài liệu:** Khóa `qualifiers = "vi"` trong `ComposeComponentsUiTest`, thêm `BilingualI18nUiTest` (`qualifiers = "en"`), cập nhật `BackupManagerTest` kiểm tra `BackupErrorCode.UNZIP_LIMIT_EXCEEDED`, thêm hướng dẫn cài JDK 17 bằng `winget` trong `docs/RELEASE_SIGNING.md`, nâng `versionCode = 26` / `versionName = "3.6.0"` và cập nhật `CHANGELOG.md`, `README.md`, `PROGRESS.md`.
- **Quy tắc cần giữ đã bảo toàn:** Không chạm `LiquidGlass*`, `CameraXEngine` (giữ nguyên kính 0-blur), không thêm `fun` cục bộ trong `@Composable`, không đổi schema Room v4 (`app/schemas/` sạch).
- **Kiểm chứng:** Thực hiện qua GitHub Actions `build_apk.yml` (`testDebugUnitTest`, `assembleDebugAndroidTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease`, `Verify Room schemas are committed`).

---

## 2026-12-20 · Antigravity · Hoàn thiện `v3.5.0` (`versionCode = 25`): Camera xoay ngang, gợi ý pin OEM, sạch cảnh báo Lint code, Compose UI tests & hướng dẫn Keystore

- **Nhánh:** `main` (tiếp nối sau `3c30ba6`).
- **Nội dung đã sửa và lý do:**
  1. **Sạch toàn bộ 4 cảnh báo Lint `ModifierParameter` & chuẩn vùng chạm `48dp`:** Đưa `modifier: Modifier = Modifier` làm tham số tùy chọn đầu tiên ở `FeedEmptyCard`, `FolderManagerScreen`, `HomeHeader`, `TaskDetailScreen`; đổi 4 nút CTA trong `FeedEmptyCard` từ `height(46.dp)` sang `heightIn(min = 48.dp)`.
  2. **Gợi ý tối ưu pin / Doze thân thiện Google Play (`NotificationPermissionHelper.kt`, `ReminderPickerDialog.kt`):** Bổ sung `isIgnoringBatteryOptimizations` và `openBatteryOptimizationSettings` (không thêm quyền `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`); hiển thị gợi ý nhẹ trong `ReminderPickerDialog` khi chưa bỏ hạn chế pin, làm mới khi `ON_RESUME`, đồng thời bỏ dấu em-dash cũ trong chuỗi thông báo báo thức.
  3. **Bố cục Camera xoay ngang (`CameraCreatorScreen.kt`, `CameraAfterProofScreen.kt`):** Tách `CameraCreatorViewfinderFrame` và `CameraAfterProofViewfinderFrame` thành composable top-level (không thêm `fun` cục bộ trong `@Composable`), bổ sung bố cục 2 cột gọn cho `screenWidthDp > screenHeightDp && screenHeightDp < 600` và giữ nguyên hoàn toàn bố cục dọc.
  4. **Kiểm thử Compose UI & CI (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `ComposeComponentsUiTest.kt`, `NotificationPermissionHelperTest.kt`, `SnapTaskAppSmokeTest.kt`, `build_apk.yml`, `ui_tests.yml`):** Thêm bài test Compose UI chạy trên Robolectric (`sdk = 30`), test mở cài đặt hệ thống (`sdk = 34`), smoke test `androidTest` cho `MainActivity`, bước biên dịch `compileDebugAndroidTestKotlin` trong `build_apk.yml` và workflow Emulator chạy tay API 34 (`ui_tests.yml`).
  5. **Hướng dẫn ký phát hành & đồng bộ tài liệu:** Tạo `docs/RELEASE_SIGNING.md`, nâng `versionCode = 25` / `versionName = "3.5.0"` (`app/build.gradle.kts`, `SnapTaskApplication.kt`), cập nhật `CHANGELOG.md`, `README.md`, `PROGRESS.md`.
- **Quy tắc cần giữ đã bảo toàn:** Không chạm `LiquidGlass*`, `CameraXEngine` (giữ nguyên kính 0-blur), không thêm `fun` cục bộ trong `@Composable`, không đổi schema Room v4 (`app/schemas/` sạch), không thêm quyền bị Google Play hạn chế.
- **Kiểm chứng:** Thực hiện qua GitHub Actions `build_apk.yml` (`testDebugUnitTest`, `compileDebugAndroidTestKotlin`, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease`, `Verify Room schemas are committed`).

---

## 2026-12-20 · Antigravity · Dọn dẹp hậu kiểm toán & nâng bản `v3.4.0` (`versionCode = 24`)

- **Nhánh:** `main` (tiếp nối sau `f40ab71`).
- **Nội dung đã sửa và lý do:**
  1. **Chặn phát hành ký khóa debug trên tag (`.github/workflows/release.yml`):** Kiểm tra đủ 4 secret (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`); nếu thiếu bất kỳ biến nào khi chạy `refs/tags/*` thì dừng sớm với `::error::` và bỏ qua `Create GitHub Release` bằng biến môi trường `HAS_RELEASE_KEYSTORE`, chỉ cho phép fallback debug key khi chạy tay `workflow_dispatch`.
  2. **Đưa SAF delete khỏi Main Thread (`SnapTaskViewModel.kt`):** Trong `exportProtectedBackup`, chuyển `DocumentsContract.deleteDocument` sang `viewModelScope.launch(Dispatchers.IO)` khi phiên mật khẩu đã hết.
  3. **Bảo vệ tệp tạm sao lưu khi chạy song song (`BackupManager.kt`):** Bổ sung `activeTempFiles` đồng bộ với `createTrackedTempFile`, `trackActiveTempFile`, `untrackActiveTempFile` trước khi gọi `cleanupOrphanTempFiles` trong `exportEncrypted` và `importAuto` để tránh xóa nhầm tệp tạm của tiến trình đang chạy mà vẫn dọn sạch `.tmp` mồ côi.
  4. **Hoàn thiện UX & kiểm thử (`SnapTaskViewModel.kt`, `MissedReminderNotifier.kt`, `BackupManagerTest.kt`, `ImportSummaryTest.kt`):**
     - Bổ sung `countUniqueTaskPhotos` và `formatImportSummary` để đếm đúng số ảnh duy nhất thuộc các việc mới khôi phục (`toInsert`) và hiển thị rõ trường hợp mọi việc đều trùng.
     - Thêm `setPublicVersion(...)` tiếng Việt không lộ tên việc cho thông báo nhắc bị lỡ (`MissedReminderNotifier.notify`).
     - Nâng `versionCode = 24`, `versionName = "3.4.0"` (`app/build.gradle.kts`, fallback trong `SnapTaskApplication.kt`), cập nhật `CHANGELOG.md`, `README.md`, `PROGRESS.md`.
- **Quy tắc cần giữ đã bảo toàn:** Giữ nguyên cấu hình Liquid Glass 0-blur màn chụp ảnh (`CameraOverlay`, `LiquidGlass*`, `CameraXEngine`), không thêm `fun` cục bộ trong `@Composable`, không đổi schema Room v4 (`app/schemas/` sạch).
- **Kiểm chứng:** Thực hiện qua GitHub Actions `build_apk.yml` (`testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease`, `Verify Room schemas are committed`).

---

## 2026-12-18 · Claude (Claude Code) · Bước 5C-1: pure refactor, tách các tệp màn hình & đồ hoạ lớn

- **Nhánh:** `refactor/modularize-large-screens`, tách từ `main` tại `fc5a299`. **Đã gộp vào `main`.**
- **Bản chất:** chỉ di chuyển code, không đổi hành vi, bố cục, màu Vermilion Paper hay bất kỳ thông số/shader Liquid Glass nào (`CameraOverlay` blur 0, rim 1.04, backdrop 1080/480px, 4-tap RGSS, `FilterQuality.Medium`, guard `!isLowRam`). Không đổi Room (`app/schemas/` sạch), `versionCode`/`versionName`, thư viện hay quyền.
- **Cách làm:** các khai báo top-level được chuyển nguyên văn sang tệp mới cùng package (đã đối chiếu từng dòng với bản gốc, chỉ khác `private` thành `internal` khi phải dùng chéo tệp). Với 2 màn camera, các khối UI trong hàm composable khổng lồ được cắt thành composable `internal` có tham số; state vẫn nằm ở màn hình, các lambda dài (`onCaptured`, lưu việc) được đưa thành `val ...: () -> Unit` ở màn hình. Không có `fun` cục bộ mới trong `@Composable`.
- **Bảng số dòng (trước → sau):**

| Tệp gốc | Trước | Sau | Tệp mới (số dòng) |
|---|---|---|---|
| `ui/components/LiquidGlass.kt` | 1372 | 474 | `LiquidGlassSpecs.kt` 297, `LiquidGlassBackdrop.kt` 268, `LiquidGlassShader.kt` 264, `LiquidGlassSafety.kt` 107 |
| `ui/screens/camera/CameraXEngine.kt` | 1266 | 833 | `CameraPreviewSurface.kt` 332, `CameraCaptureLogic.kt` 123 |
| `ui/screens/camera/CameraCreatorScreen.kt` | 1478 | 614 | `CameraCreatorHud.kt` 448, `CameraCreatorControls.kt` 303, `CameraCreatorCapturedView.kt` 341 |
| `ui/screens/camera/CameraAfterProofScreen.kt` | 1022 | 499 | `CameraAfterProofHud.kt` 418, `CameraAfterProofControls.kt` 296 |
| `ui/screens/detail/TaskDetailScreen.kt` | 656 | 449 | `TaskDetailHelpers.kt` 223 |

- **Không tách:** `MainActivity.kt` (582 dòng, 1 lớp), `HomeScreen.kt` (869 dòng, 1 composable lớn), vì không có cụm tách sạch mà không phải sửa logic. `CameraXEngine.kt` vẫn giữ `CameraXSessionController` (558 dòng) như yêu cầu.
- **Cần giữ:** tên composable/hàm `internal` mới trong package `ui.screens.camera` phải khác nhau (đã có `CameraFlashBadge` cho màn Trước và `CameraAfterProofFlashBadge` cho màn Sau, vì điều kiện hiển thị khác nhau); lambda `val` trong composable không dùng được `return` trần, phải gắn nhãn (`save@{ ... return@save }`).

---

## 2026-12-18 · Claude (Claude Code) · Bước 5B: mã hoá sao lưu bằng mật khẩu tuỳ chọn + nhắc sao lưu định kỳ

- **Nhánh:** `feat/backup-encryption-reminder`, tách từ `main` tại `f424f66`. **Đã gộp vào `main`.**
- **Ràng buộc giữ nguyên:** không thêm thư viện, Room vẫn v4 (`app/schemas/` không đổi), không đổi `versionCode`/`versionName`, không thêm quyền `INTERNET`, màu Vermilion Paper và thông số Liquid Glass; không có `fun` cục bộ trong `@Composable`.
- **Đã làm (đường dẫn tính từ `app/src/main/java/com/snaptask/app/`):**
  1. `util/BackupCrypto.kt` (mới): PBKDF2-HMAC-SHA256 tự cài bằng `Mac` (vì `PBKDF2WithHmacSHA256` thiếu ở API 24–25), mặc định 120.000 vòng, khi giải mã chỉ nhận 10.000..600.000. Container: header 41 byte (`SNPTKENC`, version 1, iterations, salt 16, baseNonce 12) rồi các chunk 64 KiB AES-256-GCM; nonce = baseNonce XOR chỉ số chunk; AAD = header + chỉ số + cờ chunk cuối nên cắt cụt, đảo chunk, chèn rác đều bị phát hiện. Trần giải mã 260 MiB. Sai mật khẩu / tệp bị sửa ném `BackupAuthException`. Khoá và mật khẩu trung gian luôn `fill(0)` trong `finally`.
  2. `util/BackupManager.kt`: `exportToUri(..., password)` (rỗng = `.zip` thường như cũ; có mật khẩu = nén ra file tạm trong `cacheDir` rồi mã hoá streaming), `isEncryptedBackup(context, uri)` (chỉ đọc 8 byte đầu), `importFromUri(..., password)` (không có magic = giải nén `.zip` cũ, tương thích ngược; có magic = giải mã ra file tạm rồi đi qua đúng pipeline chống Zip Slip/Zip Bomb và rollback ảnh). File tạm `snaptask_backup_*.tmp` luôn bị xoá trong `finally`, kể cả file mồ côi cũ.
  3. `util/BackupReminderPolicy.kt` (mới): `shouldRemindBackup` thuần JVM (ít nhất 3 việc; 14 ngày kể từ lần sao lưu cuối, hoặc từ việc cũ nhất nếu chưa sao lưu; "Để sau" ẩn 7 ngày).
  4. `data/preferences/FolderPreferencesRepository.kt`: `FolderConfig.lastBackupAtMillis`, `backupReminderDismissedAtMillis` (SharedPreferences, không đụng Room), `recordBackupSuccess`, `dismissBackupReminder`.
  5. `ui/SnapTaskViewModel.kt`: `exportBackup(uri, password)` ghi mốc sao lưu khi thành công; `importBackup(uri, password)` hỏi mật khẩu qua `restorePrompt` (`RestorePrompt`), sai mật khẩu thì giữ hộp thoại và báo lỗi; `dismissBackupReminder`, `cancelRestorePrompt`.
  6. UI: `ui/screens/folders/BackupDialogs.kt` (mới: hộp thoại chọn xuất nhanh `.zip` hoặc đặt mật khẩu `.snaptask`, tối thiểu 4 ký tự, ô xác nhận, nút Hiện/Ẩn, dòng cảnh báo không lưu mật khẩu; hộp thoại nhập mật khẩu khi khôi phục), `FolderManagerScreen.kt` (hai launcher `CreateDocument`: `application/zip` và `application/octet-stream`), `MainActivity.kt` (hiện hộp thoại khôi phục), `SnapTaskNavHost.kt`, `HomeScreen.kt` + `home/components/BackupReminderBanner.kt` (thẻ nhỏ đầu danh sách với "Sao lưu ngay" mở màn Thư mục và "Để sau").
  7. Vá edge case bảo mật: mật khẩu xuất được giao cho `SnapTaskViewModel` giữ trong RAM (`stageExportPassword` / `consumeExportPassword`, qua `util/OneShotSecret.kt`, dùng 1 lần, không vào `SavedStateHandle`/Bundle) nên sống qua xoay màn hình lúc SAF mở. `exportProtectedBackup(uri)`: nếu mất phiên mật khẩu (vd. tiến trình bị kill) thì KHÔNG ghi tệp, xoá tệp SAF rỗng bằng `DocumentsContract.deleteDocument` và báo "Phiên đặt mật khẩu đã hết, bạn hãy chọn Xuất sao lưu lại nhé."; không bao giờ xuất `.snaptask` không mã hoá.
- **Cần giữ:**
  - Luồng `.snaptask` không được phép rơi về xuất không mã hoá khi thiếu mật khẩu.
  - Không bao giờ lưu mật khẩu; mật khẩu chỉ đi qua bộ nhớ và được xoá mảng sau khi dùng.
  - Đổi header/định dạng container phải tăng `VERSION` và vẫn đọc được bản cũ.
  - Tệp không có magic `SNPTKENC` luôn được coi là `.zip` thường.
  - Quên mật khẩu thì không khôi phục được tệp `.snaptask`; app không có cách mở khoá.
- **Kiểm tra:** `BackupCryptoTest` và `BackupReminderPolicyTest` (25 test) đã biên dịch và chạy cục bộ bằng compiler Kotlin 2.0.21 + JUnit, đều qua; các test còn lại (`BackupManagerTest` mới, unit test, lint, `assembleDebug`) chạy trên CI vì máy này không có Android SDK. Chưa chạy thử trên máy thật.

---

## 2026-12-18 · Claude (Claude Code) · Phase 3: dọn hàm cục bộ, vá tiểu tiết, tablet, hạ tầng

- **Nhánh:** `fix/phase3-polish-tablet-infra`, tách từ `main` tại `58c21dc`. **Đã gộp vào `main`.**
- **Ràng buộc giữ nguyên:** giao diện điện thoại (< 680dp), màu Vermilion Paper, thông số Liquid Glass; Room vẫn v4; không đổi `versionCode`/`versionName`; không thêm quyền `INTERNET`.
- **Đã làm (đường dẫn tính từ `app/src/main/java/com/snaptask/app/`):**
  1. **5A-1** Bỏ 10 hàm cục bộ trong `@Composable` của gói `ui/`: `MainActivity.kt` (4: `requestNotificationPermissionIfNeeded`, `openAfterProofWithCheck`, `openTaskDetail`, `handleDockSelect`), `FolderManagerScreen.kt` (2), `ShareCardScreen.kt` (2), `HomeScreen.kt` (1), `CalendarScreen.kt` (1). Cộng với các hàm đã bỏ ở Phase 1 là toàn bộ. `CameraXEngine.capturePhoto` còn `restoreAfterCapture` nhưng nằm trong lớp điều khiển, không phải `@Composable`.
  2. **5A-2** `FiredReminderLog.pruneEntries` sắp theo mốc giờ rồi mới `takeLast`; `QuickNoteBottomSheet` dùng `effectiveFolder`; `SnapTaskViewModel.importBackup`, `TaskRepositoryImpl.spawnNextRepeatIfNeeded` dùng `FolderNames`; `BackupManager.registerPhoto` dùng `FileUtils.toLocalFile`.
  3. **5A-3** `TaskReminderScheduler` đã an toàn (không có quyền thì dùng `setAndAllowWhileIdle`, bắt mọi `SecurityException`), không sửa. `ReminderPickerDialog` hiện thêm dòng gợi ý bật Báo thức chính xác ở chế độ Thông báo (chỉ Android 12+ khi thiếu quyền).
  4. **5A-4** `widthIn(max = 680.dp)` căn giữa cho `CalendarScreen`, `HeatmapScreen`, `WeeklyRecapScreen` (bọc thêm một `Box` nền), `TaskDetailScreen`; `FolderManagerScreen` đã có sẵn.
  5. **5A-5** Thêm `LICENSE` (MIT 2026), `gradlew` và `gradle/wrapper/gradle-wrapper.jar` (Gradle 8.9), `.github/workflows/release.yml` (tag `v*` hoặc chạy tay: test, lint, kiểm schema, ký bằng keystore từ secrets, build APK/AAB, kiểm trần 12 MiB/ABI, tạo GitHub Release). Đồng bộ `README.md`, `PROGRESS.md`, checklist "Chưa làm".
- **Cần giữ:**
  - Không viết `fun` cục bộ trong `@Composable`, kể cả trong `setContent`. Lambda kiểu hàm không dùng được tham số có tên và `return` trần.
  - Màn rộng (>= 680dp) giới hạn nội dung 680dp; điện thoại không đổi gì.
  - `release.yml` và `build_apk.yml` giữ cùng cách giải mã keystore.
- **Kiểm tra:** xem CI của nhánh. Chưa chạy thử trên máy thật.

---

## 2026-12-18 · Claude (Claude Code) · Phase 2: độ bền dữ liệu, hiệu năng máy RAM thấp, nhắc bù

- **Nhánh:** `fix/phase2-reliability-perf`, tách từ `main` tại `dc78a79`. **Đã gộp vào `main`.**
- **Ràng buộc giữ nguyên:** bố cục, màu Vermilion Paper, thông số Liquid Glass; Room vẫn v4 (không đổi `app/schemas/`, chỉ thêm câu truy vấn DAO); không thêm quyền `INTERNET`.
- **Đã sửa (đường dẫn tính từ `app/src/main/java/com/snaptask/app/`):**
  1. **FIX-08** `util/BackupManager.kt`, `ui/SnapTaskViewModel.kt`, `data/local/TaskDao.kt`, `data/repository/TaskRepository*.kt`: đếm byte thực tế khi giải nén (tổng 256 MiB, ảnh 15 MiB, JSON 20 MiB, kể cả mục lạ), vượt thì báo lỗi tiếng Việt; import lỗi giữa chừng xoá các ảnh vừa bung của phiên đó (ảnh cũ không bị đụng); khôi phục dùng `createTasks` (chèn hàng loạt, 1 lần báo thay đổi) và `FolderPreferencesRepository.setTaskRepeats` (ghi chu kỳ lặp 1 lần).
  2. **FIX-09** `data/preferences/FolderNames.kt`, `FolderPreferencesRepository.kt`, `TaskRepositoryImpl.renameFolderTasks`, `ui/MainActivity.kt`: so tên thư mục theo tiếng Việt (NFC + `vi-VN`); đổi tên trùng thư mục khác bị chặn (`SaveFolderResult.rejectedDuplicate`, VM báo bằng thông báo); đổi tên task khớp trong Kotlin rồi cập nhật theo id (SQLite NOCASE chỉ lo A-Z); `syncDiscoveredFolders` chỉ chạy lại khi tập tên thư mục đổi.
  3. **FIX-10** `util/FileUtils.toLocalFile` dùng chung ở widget, Board, Calendar, WeeklyRecap, ShareCard, SharePosterRenderer, PhotoFeedTaskCard, CompletedBentoTile, TaskDetailScreen; `widget/NotionStackWidget.kt` decode ảnh bằng ``LaunchedEffect` + `Dispatchers.IO`.
  4. **FIX-11** bỏ tham số thừa `rippleTrigger`/`rippleOriginX` (`LiquidGlass.kt`, dock), bỏ nhánh `actionColor` trùng; `SnapDateHelper.isSameDay` ủy quyền `DateTimeUtils.isSameDay`; `WeeklyRecapScreen` dùng `rememberLifecycleTickerMillis` và bỏ hàm cục bộ; `CameraCreatorScreen` chọn thư mục theo `selectedFolderId`; `CameraXEngine` chọn `PERFORMANCE` trên máy RAM thấp, `COMPATIBLE` trên máy thường (`CameraCaptureLogic.previewImplementationMode`).
  5. **FIX-BOOT-MISSED** `reminder/BootReminderPlanner.kt`, `MissedReminderNotifier.kt`, `BootReceiver.kt`: phân loại `future` / `missedRecent` (trong 24 giờ) / bỏ qua; lỡ 1 việc thì thông báo tiêu đề việc đó, từ 2 việc thì gom 1 thông báo tóm tắt, dùng kênh thông báo thường (không chuông báo thức). Nhắc đã từng hiện (`FiredReminderLog`) không bị nhắc bù lại. `BootReceiver` thêm `TIME_SET`, `TIMEZONE_CHANGED` (chỉ đặt lịch lại, không nhắc bù).
- **Cần giữ:**
  - Giới hạn giải nén phải đếm byte thực tế, không tin `entry.size`.
  - Mọi so khớp tên thư mục đi qua `FolderNames`; không dùng `COLLATE NOCASE` hay `equals(ignoreCase)` cho tên thư mục.
  - Chỉ `BOOT_COMPLETED` và `MY_PACKAGE_REPLACED` được phép nhắc bù.
  - `TaskDao` có thêm `insertTasks`, `updateFolderNameForIds`, `getPendingTasksWithReminder`: fake DAO trong test phải cài đủ.
  - `FolderDeleteTest` nay dựng dữ liệu trùng tên bằng SharedPreferences (vì `saveFolder` đã chặn đổi tên trùng).
- **Kiểm tra:** xem CI của nhánh. Chưa chạy thử trên máy thật.

---

## 2026-12-18 · Claude (Claude Code) · Phase 1: ổn định lõi và tránh crash ART API 37

- **Nhánh:** `fix/phase1-core-stability`, tách từ `main` tại `a8258da`. **Đã gộp vào `main`.**
- **Ràng buộc giữ nguyên:** bố cục, màu Vermilion Paper, thông số Liquid Glass; Room vẫn v4 (không đổi `app/schemas/`); không thêm quyền `INTERNET`.
- **Đã sửa (đường dẫn tính từ `app/src/main/java/com/snaptask/app/`):**
  1. `reminder/NotificationActionReceiver.kt`: nút "Hoàn thành" gọi `completeIfOpen` thay vì `toggleTaskStatus`, nên bấm thông báo cũ không mở lại việc đã xong. Nhánh dự phòng (không có repository) chỉ đánh dấu xong.
  2. `util/DateTimeUtils.kt` + `ui/screens/home/components/PhotoFeedTaskCard.kt`: thêm `formatCreatedLabel` (Hôm nay / Hôm qua / dd/MM / dd/MM/yyyy), bỏ chữ " · Hôm nay" gắn cứng.
  3. `ui/screens/detail/TaskDetailScreen.kt`, `SubtaskDraft.kt`, `QuickNoteBottomSheet.kt`: mở camera "Sau" sẽ lưu bản nháp đang sửa trước (giữ nguyên `isCompleted`/`completedAt` của việc); bước nhỏ đang gõ dở được gom vào danh sách khi Lưu (`mergePendingSubtask`).
  4. `ui/screens/share/SharePosterRenderer.kt`: tiêu đề cắt theo bề rộng đo thật (`ellipsizeToWidth`); lỗi ghi ảnh thì xoá bản ghi MediaStore `IS_PENDING`.
  5. `ui/screens/editor/ReminderPickerDialog.kt`, `ReminderTimeRules.kt`, `CameraAfterProofScreen.kt`: đồng bộ quyền khi `ON_RESUME` (thông báo, báo thức chính xác, camera); mốc nhắc luôn có giây và mili giây = 0; chặn mốc quá khứ bằng thông báo tiếng Việt.
  6. `QuickNoteBottomSheet.kt`: dùng danh sách thư mục thật (`folders: List<CustomFolder>`, mặc định thư mục `isDefault`), state chuyển sang `rememberSaveable`. Caller: `HomeScreen.kt`, `CameraCreatorScreen.kt`.
  7. `reminder/TaskReminderReceiver.kt`: đọc việc tươi từ DB, bỏ qua việc đã xoá, đã xong hoặc đã tắt nhắc (`shouldAlert`); ưu tiên tiêu đề, mô tả, ảnh, loại nhắc từ DB. `DateTimeUtils.computeNextRepeatMillis` nhảy gần tới hiện tại thay vì cộng từng kỳ, nên mốc cách nhiều năm không treo và luôn trả mốc sau `nowMillis`.
  8. `CameraCreatorScreen.kt` (6 hàm) và `CameraAfterProofScreen.kt` (4 hàm): bỏ hàm cục bộ trong `@Composable`, đổi sang `val ...: (...) -> Unit`.
- **Cần giữ:**
  - Không viết `fun` cục bộ bên trong `@Composable` (nguy cơ `VerifyError` trên ART Android 17 / API 37). Dùng `val x: (...) -> Unit = { ... }` hoặc hàm `private fun` ở cấp file. Lambda kiểu hàm không dùng được tham số có tên và không dùng `return` trần.
  - Nút "Hoàn thành" trên thông báo phải đi qua `completeIfOpen`.
  - `RepeatCadence` hiện chỉ có NONE, DAILY, EVERY_3_DAYS, WEEKLY (chưa có tháng/năm).
- **Kiểm tra:** xem CI của nhánh. Chưa chạy thử trên máy thật.

---

## 2026-12-17 · Khử răng cưa & giữ chi tiết sắc nét cho Liquid Glass 0-blur trên camera

- **Nhánh:** `fix/camera-glass-zero-blur` (tiếp nối commit 0-blur). **Đã gộp vào `main`.**
- **Đã sửa:**
  - `LiquidGlass.kt` (`LIQUID_GLASS_AGSL_SHADER`): mở rộng sườn ngoài `edgeBand` lên `1.35px` (`smoothstep(0.0, 1.35)` × `(1.0 - smoothstep(1.15, 3.20))`), làm mềm `outerContour` lên `2.4px`, và pha mượt biên `glassMask = 1.0 - smoothstep(-0.75, 0.75, d)` quanh `d = 0`.
  - Thu gọn 4-tap Rotated Grid AA (RGSS) đúng vào dải mép cong ngoài (`rimCurve > 0.22`, `aaRamp = smoothstep(0.22, 0.48, rimCurve)`, `stepN` tối đa `1.75px`), bật qua uniform `rimAaEnabled` (`LiquidGlassSafety.needsRimAntialiasing`) chỉ khi `blur == 0`; đồng thời tắt `centerMag` ở chế độ 0-blur để toàn bộ tâm kính lấy mẫu 1:1 sắc nét tuyệt đối.
  - Nâng bộ đệm live camera theo phần cứng (`LiquidGlassSafety.resolveLiveBackdropMaxEdge` trong `CameraXEngine.kt`): `1080px` cho máy Android 13+ có RAM ≥ 6 GB (~5× số điểm ảnh so với `480px`), giữ `480px` cho máy RAM ≤ 4 GB / Android 12, kết hợp `FilterQuality.Medium`.
  - Cập nhật `LiquidGlassSafetyTest.kt` cho ngưỡng `1080`/`480`, `resolveLiveBackdropMaxEdge` và `needsRimAntialiasing`.
- **Giữ nguyên:** toàn bộ thông số `GlassTone.CameraOverlay` (`blurRadiusDp = 0.0f`, `rimStrength = 1.04f`), bố cục, màu sắc Vermilion Paper và đường chạy nhanh 1-tap cho các tone có blur.
- **Cần giữ:** mọi `smoothstep(edge0, edge1, x)` trong AGSL phải giữ `edge0 < edge1`; không bật 4-tap RGSS cho tâm kính hay các tone đã có pre-blur.
- **Kiểm tra:** xem CI của nhánh `fix/camera-glass-zero-blur` và kiểm tra trực quan trên máy thật Android 13+.

## 2026-12-17 · Claude (Claude Code) · Liquid Glass camera không làm mờ

- **Nhánh:** `fix/camera-glass-zero-blur`, tách từ `main` tại `3fc194e`. **Đã gộp vào `main`.**
- **Đã sửa:** `GlassTone.CameraOverlay` đổi `blurRadiusDp` 2.0 → 0 và `rimStrength` 0.80 → 1.04 theo spec của chủ dự án. `LiquidGlass.kt` bỏ blur thật sự khi bán kính bằng 0 (AGSL chỉ dùng refraction; Android 12 không gắn `RenderEffect`).
- **Giữ nguyên:** bố cục, màu chữ, các tone khác. Nơi dùng `CameraOverlay` với `useBackdrop = false` vẽ như cũ vì lớp dự phòng không dùng hai thông số trên.
- **Cần giữ:** không gọi `createBlurEffect` với bán kính 0 (ném `IllegalArgumentException`); tính blur qua `LiquidGlassSafety.resolveBlurPx`.
- **Kiểm tra:** xem CI của nhánh. Chưa chạy trên máy thật.

## 2026-12-16 · Claude (Claude Code) · v3.3.4 (`versionCode = 23`)

- **Nhánh:** `fix/gallery-undo-migration`, tách từ `main` tại `c84107a` (v3.3.3). **Đã gộp vào `main` ngày 2026-12-16.**
- **Commit:** `3259454` (sửa lỗi và test), `17d39a8` (schema v4, số phiên bản trong tài liệu), cùng commit thêm file này.
- **Kiểm tra:** [CI xanh tại `17d39a8`](https://github.com/nguyenvanhoanglong478-source/snaptask-android/actions/runs/49714652062) (test, lint, build APK/AAB). **Chưa chạy thử trên máy thật.**
- **Yêu cầu của chủ dự án:** sửa các lỗi đã đánh giá và rà thêm rủi ro, **không đụng đến giao diện** (bố cục, màu sắc giữ nguyên).

Đường dẫn bên dưới tính từ `app/src/main/java/com/snaptask/app/`.

### 1. Lỗi đã sửa

| # | Triệu chứng | Nguyên nhân | Cách sửa | File |
|---|---|---|---|---|
| 1 | Chọn ảnh từ thư viện luôn báo lỗi | `decodeStream` với `inJustDecodeBounds` luôn trả `null`, bị `?: return null` bắt nhầm | Chỉ kiểm tra việc mở stream. Hai callback thư viện bắt thêm `Throwable` | `util/ImageCompressor.kt`, `ui/screens/camera/Camera*Screen.kt` |
| 2 | Hoàn tác việc lặp làm kỳ mới bị nhân đôi | Mở lại việc không xoá kỳ đã sinh | Xoá kỳ kế tiếp nếu người dùng chưa sửa gì trên đó | `data/repository/TaskRepositoryImpl.kt` |
| 3 | Đánh dấu xong từ màn chi tiết không sinh kỳ mới | Đi qua `updateTask`, không có bước sinh kỳ | `updateTask` xử lý khi trạng thái hoàn thành thay đổi | như trên |
| 4 | Đánh dấu xong từ widget không sinh kỳ mới | Widget ghi thẳng vào DAO | Widget gọi `taskRepository.completeIfOpen` | `widget/WidgetTaskActionCallbacks.kt` |
| 5 | "Hoàn tác" xoá biến mất, ảnh bị xoá hẳn | `collectLatest` huỷ snackbar khi có thông báo mới | Thông báo có nút hành động được giữ, thông báo sau chờ | `ui/FeedbackPresenter.kt`, `ui/MainActivity.kt` |
| 6 | "Hoàn thành nhanh" xoá mất ảnh "Sau" cũ | Truyền `null` ghi đè ảnh và ghi chú | Không có ảnh mới thì giữ ảnh và ghi chú cũ | `TaskRepositoryImpl.kt` |
| 7 | Không lưu được thẻ vào thư viện trên Android 7–9 | Thiếu quyền ghi bộ nhớ | Thêm `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`) và xin quyền khi lưu | `AndroidManifest.xml`, `ui/screens/share/ShareCardScreen.kt` |
| 8 | Sao lưu lớn xuất được nhưng không khôi phục được | Giới hạn nhập 2000 mục, xuất không giới hạn | Nâng lên 20.000 | `util/BackupManager.kt` |
| 9 | Xoá thư mục trùng tên cuốn theo việc của thư mục kia | Việc gắn với thư mục theo tên | Còn thư mục cùng tên thì không chuyển việc | `data/preferences/FolderPreferencesRepository.kt` |
| 10 | Ảnh nháp bị dọn khi app bị hệ thống đóng | Dọn ảnh mồ côi sau 10 phút | Giữ 24 giờ | `SnapTaskApplication.kt` |
| 11 | Nâng cấp từ database v1 mất trạng thái, ưu tiên, bước nhỏ | v1 dùng `status`, `priority` dạng số, tên cột khác hoa/thường | Ánh xạ đúng trong migration | `data/local/AppDatabase.kt` |

### 2. Quy tắc cần giữ (sửa ngược lại là lỗi quay lại)

- **Đổi trạng thái hoàn thành phải qua `TaskRepository`** (`toggleTaskStatus`, `completeIfOpen`, `reopenTask`, `completeTaskWithProof`, `updateTask`). Không gọi `taskDao.toggleCompleted` từ UI hay widget. Ngoại lệ còn lại là nhánh dự phòng trong `NotificationActionReceiver`, chỉ chạy khi không lấy được repository.
- **Liên kết giữa việc lặp và kỳ kế tiếp là `kỳ_mới.createdAt == việc_cũ.completedAt`.** Đừng ghi đè `completedAt` của việc đã xong. `buildNextOccurrence` phải cho cùng kết quả với cùng đầu vào, vì hoàn tác so sánh toàn bộ bản ghi.
- Thu thập `feedback` bằng `presentInOrder`, không dùng `collectLatest`.
- Với `inJustDecodeBounds = true`, không dựa vào giá trị trả về của `decodeStream`/`decodeFile`.
- Tăng version Room thì phải: viết migration, thêm test trong `AppDatabaseMigrationTest`, và commit file JSON mới trong `app/schemas/`. CI sẽ đỏ nếu thiếu file schema.

### 3. Test và CI

- Thêm Robolectric `4.14.1` và `androidx.test:core` (chỉ dùng cho test). Tổng cộng 90 test.
- Test mới: `AppDatabaseMigrationTest`, `ImageCompressorGalleryTest`, `FeedbackPresenterTest`, `FolderDeleteTest`, thêm ca trong `TaskRepositoryImplTest` và `BackupManagerTest`.
- `build_apk.yml`: thêm bước "Verify Room schemas are committed" và cảnh báo khi chưa có keystore.

### 4. Thay đổi hành vi cần biết

- Khi đang hiện "Hoàn tác", thông báo tiếp theo chờ nó tắt (khoảng 10 giây).
- Thêm ảnh "Sau" cho việc đã xong không còn đổi giờ hoàn thành.
- Android 9 trở xuống sẽ hỏi quyền bộ nhớ khi lưu thẻ vào thư viện.

### 5. Chưa làm

- [ ] **Keystore phát hành** (chủ dự án tự làm): thêm secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. Sao lưu `.zip` trong app trước khi chuyển sang bản ký khoá mới.
- [x] Nhắc việc đến giờ lúc máy tắt: nay nhắc bù trong 24 giờ khi khởi động lại (Phase 2).
- [x] Chưa có quyền báo thức chính xác: bộ lập lịch dự phòng an toàn và hộp thoại nhắc giờ có dòng hướng dẫn bật quyền, cả chế độ Thông báo (Phase 3).
- [x] File sao lưu `.zip` không mã hoá: nay có tuỳ chọn đặt mật khẩu, mã hoá AES-256-GCM, đuôi `.snaptask` (Bước 5B).
- [x] Đổi tên thư mục trùng thư mục khác: đã chặn, so khớp tiếng Việt qua `FolderNames` (Phase 2).
- [x] Tách các file màn hình lớn (Bước 5C-1, nhánh `refactor/modularize-large-screens`).
- [ ] Chuyển chữ cứng sang `strings.xml` (hoãn vì đụng đến giao diện). `HomeScreen`, `MainActivity` và `TaskDetailSections` vẫn là hàm/lớp lớn, chưa tách.
