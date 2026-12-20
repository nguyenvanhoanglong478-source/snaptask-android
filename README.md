# SnapTask Android (v3.8.0)

Ứng dụng quản lý công việc bằng hình ảnh kết hợp trải nghiệm chụp tức thì kiểu **Locket** với cấu trúc tổ chức theo thư mục, bảng Kanban, lịch tháng và bản đồ nhiệt kiểu **Notion**. Thiết kế theo ngôn ngữ **Vermilion Paper** (Sáng / Tối) kèm hiệu ứng quang học **Liquid Glass**, tối ưu cho cả máy Android RAM thấp (1GB đến 3GB).

---

## 1. Tính năng nổi bật

- **Camera-First & Ảnh Trước / Sau (Before / After Proof):**
  - Mở app vào thẳng ống kính chụp (`CameraCreatorScreen`), hỗ trợ lấy nét chạm, thu phóng chụm hoặc nút nhanh `1× / 2×`, bù sáng `EV`, chọn ảnh thư viện và tạo ghi chú chữ nhanh.
  - Chế độ **Flash Bật (Torch-Synced AE)** bật đèn liên tục rồi tự động đo sáng `AE/AWB/AF` ngay dưới ánh đèn trước khi bấm màn trập, giúp ảnh luôn sáng rõ ánh flash và không bị chói trắng trên các máy Xiaomi/HyperOS.
  - Chụp ảnh kết quả (`CameraAfterProofScreen`) có lớp ảnh Trước mờ để gióng góc, so sánh trực quan 3 chế độ (**Tách đôi**, **Cạnh nhau**, **Lật 3D**) và xuất **Thẻ chia sẻ (Share Card)** 9:16 / 1:1.
- **Tổ chức công việc đa góc nhìn (10 màn hình):**
  - `HomeScreen`: Header nổi có nền chuyển mờ mượt, thanh **Tìm kiếm trực tiếp** và **Sắp xếp** (`Ưu tiên`, `Mới nhất`, `Hạn chót`), dòng việc ảnh tràn viền (`PhotoFeedTaskCard`), bộ lọc Liquid Glass (`Cần làm`, `Đã xong`, `Gấp & Trễ`, `Trước / Sau`, thư mục tùy chỉnh) và lưới hoàn thành 2 cột (`CompletedBentoTile`).
  - `CalendarScreen` & `HeatmapScreen`: Lịch tháng (chế độ ảnh kỷ niệm / chấm tiến độ) và bản đồ nhiệt 12 tuần / cả năm cùng biểu đồ khung giờ hoàn thành.
  - `BoardScreen`: Bảng tiến độ Kanban theo trạng thái hoặc theo thư mục.
  - `FolderManagerScreen`: Tạo, đổi màu/biểu tượng, sắp xếp thư mục tùy chỉnh, bật/tắt thư mục thông minh, quản lý bộ nhớ đệm và **Sao lưu / Khôi phục cục bộ** (`.zip`, hoặc `.snaptask` mã hóa AES-256 bằng mật khẩu tùy chọn; đóng gói đầy đủ công việc, thư mục và ảnh Trước/Sau; có nhắc sao lưu định kỳ).
  - `TaskDetailScreen`, `WeeklyRecapScreen`, `ShareCardScreen`: Chỉnh sửa chi tiết, chu kỳ **Lặp lại tự sinh kỳ mới** (`Hằng ngày`, `3 ngày`, `Hằng tuần`), xác nhận xóa kèm **Hoàn tác (Undo)**, bước nhỏ (subtasks), hạn chót, tổng kết tuần và chia sẻ.
- **3 Tiện ích màn hình chính (Jetpack Glance 1.1.1):**
  - **SnapTask Focus (2×2)**, **Locket Focus (2×2)** và **Notion Stack (4×2)** tự đồng bộ tức thì theo Room `Flow`, đánh dấu hoàn thành hoặc chuyển việc ngay ngoài màn hình chính, mở thẳng chi tiết công việc theo chuẩn Android 12+ và có giao diện dự phòng an toàn.
- **Nhắc nhở & Chuông báo thức chính xác:**
  - Lên lịch nhắc nhở và báo thức qua `AlarmManager`, khôi phục sau khi khởi động lại (`BootReceiver`), thao tác Hoàn thành / Báo lại 10 phút / Tắt chuông trực tiếp từ thanh thông báo.

---

- **Độ bền & ổn định (gần đây):**
  - Liquid Glass ở màn chụp ảnh không làm mờ, viền sắc, chống răng cưa (RGSS) với nền live thích ứng `1080px` / `480px`; máy RAM thấp dùng khung ngắm `SurfaceView`.
  - Sao lưu `.zip` và `.snaptask` (AES-256-GCM) có trần dung lượng giải nén (chống Zip Bomb), theo dõi tệp tạm đang hoạt động (`activeTempFiles`) tránh xóa nhầm khi chạy song song, tự dọn ảnh khi khôi phục lỗi và đếm đúng số ảnh thực tế được thêm.
  - Thao tác dọn tài liệu SAF khi mất phiên mật khẩu được đưa sang `Dispatchers.IO`; `MissedReminderNotifier` bổ sung `setPublicVersion` bảo vệ thông tin riêng tư trên màn hình khóa.
  - Workflow phát hành `.github/workflows/release.yml` tự chặn phát hành trên `refs/tags/*` nếu thiếu bí mật ký Release APK/AAB; xem hướng dẫn tạo khóa cố định tại [`docs/RELEASE_SIGNING.md`](docs/RELEASE_SIGNING.md).
  - 2 màn Camera hỗ trợ bố cục 2 cột gọn khi xoay ngang; hộp thoại nhắc giờ bổ sung gợi ý tắt hạn chế pin chuẩn Google Play.
  - Hiệu ứng chuyển cảnh mượt theo hướng giữa các tab và các nút chọn phân đoạn (`SnapMotion` + `SnapSegmentedControl` trượt đàn hồi, giữ nguyên thanh Dock).
  - Popup chọn **Thư mục** và **Độ quan trọng** đồng bộ trên màn chụp, chi tiết việc và **Ghi chú nhanh** (màu nền sheet đồng bộ với toàn app Sáng / Tối).
  - Thanh Dock dưới giữ ổn định không chớp tối khi chuyển tab (`v3.7.1`: tô nền đục `colors.bg` trong nguồn lấy mẫu Liquid Glass + đồng bộ backdrop theo khung hình).
  - Hoàn thiện song ngữ **Việt / Anh** (`values/strings.xml` & `values-en/strings.xml`) trên toàn bộ 10 màn hình, thông báo, trình chia sẻ, camera và 3 widget với đầy đủ `<plurals>` tự nhiên, giữ trạng thái hộp thoại qua `rememberSaveable` khi xoay máy và tối ưu `SnapSegmentedControl` (`offset {}` + `48dp`).
  - Bố cục `HomeScreen` floating header và `ShareCardScreen` căn giữa `680dp` trên tablet; CI đóng gói đầy đủ `assembleDebugAndroidTest` trên mỗi push và release.
  - Tên thư mục so khớp tiếng Việt có dấu theo Unicode; đổi tên trùng bị chặn.
  - Nhắc việc bị lỡ lúc máy tắt được nhắc bù nhẹ nhàng khi khởi động lại; hộp thoại nhắc giờ hướng dẫn bật Báo thức chính xác.
  - Màn rộng (máy tính bảng, điện thoại gập) giới hạn nội dung `680dp`, điện thoại giữ nguyên.

## 2. Công nghệ & Tối ưu hiệu năng

| Thành phần | Phiên bản / Cấu hình |
| :--- | :--- |
| Ngôn ngữ & Build | Kotlin `2.0.21`, KSP `2.0.21-1.0.26`, AGP `8.7.3`, Gradle `8.9` |
| Giao diện | Jetpack Compose (BOM `2024.10.01`), Material 3 (`BeVietnamPro` đủ 15 style), AGSL `RuntimeShader` (API 33+) |
| Máy ảnh | CameraX `1.4.1`, `androidx.exifinterface 1.3.7` |
| Lưu trữ cục bộ | Room `2.6.1` (schema `version = 4` với 4 chỉ mục & migration `v1/v2/v3 -> v4` bảo toàn dữ liệu), `SharedPreferences`, sao lưu `.zip` cục bộ |
| Widget | Jetpack Glance `1.1.1` (`glance-appwidget`, `glance-material3`) |
| Ảnh & Bộ nhớ | Coil `2.6.0` (`RGB_565`, RAM cache tối đa 15%, disk cache 50MB), WebP 1280px (chất lượng 78%), dọn ảnh mồ côi khi khởi động |
| Đóng gói | R8 Full Mode + Resource Shrinking + ABI Splits (`< 12 MiB` per-ABI) + Play Bundle `.aab` (`bundleRelease`) |
| Hỗ trợ thiết bị | `minSdk = 24` (Android 7.0), `targetSdk = 35`, `compileSdk = 35`, `largeHeap = false` |

---

## 3. Cấu trúc mã nguồn

```text
snaptask-android/
├── .github/workflows/
│   ├── build_apk.yml              # CI/CD: Unit Tests -> assembleDebugAndroidTest -> Lint (0 Fatal/Error/i18n) -> Build APK -> < 12 MiB
│   ├── release.yml                # Phát hành Release gắn tag v* (bắt buộc đủ 4 secret ký khóa)
│   └── ui_tests.yml               # Chạy tay Compose UI smoke test trên Emulator API 34
├── app/
│   ├── schemas/                   # Room schema JSON (v4) cho kiểm tra migration
│   ├── proguard-rules.pro         # Luật R8 Full Mode (Room, Glance 1.1.1/Protobuf, CameraX, Reminder)
│   ├── build.gradle.kts           # Cấu hình ABI splits, KSP, R8, phiên bản ứng dụng
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/snaptask/app/
│       │   │   ├── SnapTaskApplication.kt
│       │   │   ├── data/          # local/ (Room DB, DAO, Entity, Converters), preferences/, repository/
│       │   │   ├── domain/model/  # Task, SubTask, TaskPriority
│       │   │   ├── reminder/      # TaskReminderScheduler, TaskReminderReceiver, NotificationActionReceiver, BootReceiver
│       │   │   ├── ui/
│       │   │   │   ├── MainActivity.kt
│       │   │   │   ├── components/ # LiquidGlass, SnapMotion, SnapPopComponents, SnapTaskNavHost
│       │   │   │   ├── screens/    # camera, home, board, calendar, heatmap, folders, detail, editor, recap, share
│       │   │   │   └── theme/      # Color (Vermilion Paper), Theme, Type (Be Vietnam Pro), SnapTaskIcons
│       │   │   ├── util/          # ImageCompressor, FileUtils, DateTimeUtils, NotificationPermissionHelper
│       │   │   └── widget/        # BaseFocusGlanceWidget, SnapTaskWidget, LocketFocusWidget, NotionStackWidget, Updater, Helpers
│       │   └── res/               # Drawables, fonts, layouts, raw/keep.xml, values, widget xml
│       ├── androidTest/           # Compose UI smoke test chạy trên thiết bị thật / Emulator
│       └── test/                  # Bộ kiểm thử JVM Unit Tests & Compose UI Tests (JUnit4 + Robolectric)
├── gradle/
│   ├── libs.versions.toml         # Version catalog tập trung
│   └── wrapper/
├── build_apk.ps1                  # Script kiểm tra môi trường và build nhanh trên Windows
├── CHANGELOG.md                   # Lịch sử phát hành chi tiết theo từng phiên bản
├── PROGRESS.md                    # Bảng theo dõi tiến độ kỹ thuật & chất lượng dự án
└── README.md
```

---

## 4. Hướng dẫn Build & Tải APK

### Cách 1: Tải trực tiếp từ GitHub Actions (Khuyên dùng)
1. Mỗi khi push lên nhánh `main` (hoặc chạy tay `workflow_dispatch`), workflow [`.github/workflows/build_apk.yml`](.github/workflows/build_apk.yml) tự động chạy:
   - `./gradlew testDebugUnitTest`
   - `./gradlew lintDebug` (chặn build nếu có bất kỳ lỗi `Fatal` hoặc `Error` nào)
   - `./gradlew assembleDebug assembleRelease bundleRelease`
   - Kiểm tra dung lượng từng gói Release per-ABI bắt buộc `< 12 MiB` và xuất thêm `SnapTask-Release-AAB` cho Google Play.
2. Mở tab **Actions** trên GitHub -> chọn lượt chạy xanh mới nhất -> tải **`SnapTask-Release-APK`** và giải nén cài file **`app-arm64-v8a-release.apk`** (điện thoại Android 64-bit phổ thông) hoặc `app-armeabi-v7a-release.apk` (máy 32-bit cũ).

### Cách 2: Build cục bộ bằng Android Studio hoặc PowerShell
Yêu cầu **JDK 17** và **Android SDK (API 35)**:
```powershell
.\build_apk.ps1
```
Hoặc chạy trực tiếp Gradle:
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```
