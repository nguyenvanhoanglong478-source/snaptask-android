# Hướng dẫn tạo Keystore cố định & ký bản phát hành (SnapTask Android)

Tài liệu này hướng dẫn cách tạo một khóa ký (`.jks`) dùng lâu dài cho **SnapTask Android**, nạp 4 secret vào GitHub Actions, và chuyển từ bản APK ký debug sang bản ký phát hành mà không mất dữ liệu.

> **Lưu ý bảo mật:** Tuyệt đối không commit tệp `.jks`, tệp mã hóa Base64 hoặc mật khẩu lên Git. Lưu khóa ở thư mục cá nhân ngoài repo và sao lưu dự phòng (ví dụ: USB riêng hoặc trình quản lý mật khẩu). Nếu mất keystore sau khi phát hành trên Google Play hoặc cài máy lâu dài, các bản cập nhật sau sẽ không thể ký cùng chữ ký.

---

## 1. Tạo tệp Keystore cố định (`.jks`)

### Cách A: Dùng dòng lệnh `keytool` (có sẵn trong JDK 17 / Android Studio)

Nếu máy Windows chưa có `keytool` / JDK 17 (có thể kiểm tra bằng `Get-Command keytool`), cài nhanh bằng `winget` trong PowerShell rồi mở lại cửa sổ PowerShell mới:

```powershell
winget install --id EclipseAdoptium.Temurin.17.JDK -e
```

Lưu tệp ra ngoài thư mục repo, ví dụ `C:\Users\<TenBan>\keys\snaptask-release.jks`:

```powershell
New-Item -ItemType Directory -Path "$env:USERPROFILE\keys" -Force | Out-Null
keytool -genkeypair -v `
  -keystore "$env:USERPROFILE\keys\snaptask-release.jks" `
  -alias snaptask `
  -keyalg RSA `
  -keysize 2048 `
  -validity 10000
```

Khi được hỏi:
- **Keystore password (`RELEASE_STORE_PASSWORD`):** đặt mật khẩu mạnh (ghi lại cẩn thận).
- **Key password (`RELEASE_KEY_PASSWORD`):** nhấn Enter để dùng chung mật khẩu keystore (khuyên dùng) hoặc đặt riêng.
- **Tên / Tổ chức / Quốc gia:** điền thông tin cá nhân hoặc thương hiệu của bạn (ví dụ `VN`).

### Cách B: Dùng giao diện Android Studio
1. Mở **Build > Generate Signed App Bundle / APK...**
2. Chọn **Android App Bundle** hoặc **APK** > bấm **Create new...**
3. Chọn nơi lưu ngoài repo (`snaptask-release.jks`), đặt **Key store password**, **Alias** (`snaptask`), **Password**, Validity `25` năm (hoặc `10000` ngày), điền Certificate rồi bấm **OK**.

---

## 2. Chuyển `.jks` sang Base64 trên Windows PowerShell

Chạy lệnh sau để copy thẳng chuỗi Base64 vào clipboard (không tạo file rác trong repo):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\keys\snaptask-release.jks")) | Set-Clipboard
```

---

## 3. Nạp 4 GitHub Secrets

Vào repo trên GitHub: **Settings > Secrets and variables > Actions > New repository secret**, thêm đúng 4 tên sau:

| Tên Secret | Giá trị |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Chuỗi Base64 vừa copy ở bước 2 |
| `RELEASE_STORE_PASSWORD` | Mật khẩu keystore đã đặt |
| `RELEASE_KEY_ALIAS` | Alias đã đặt (ví dụ `snaptask`) |
| `RELEASE_KEY_PASSWORD` | Mật khẩu key (giống mật khẩu keystore nếu bạn nhấn Enter lúc tạo) |

Hoặc nạp nhanh bằng `gh` CLI trên PowerShell (nhập từng secret an toàn):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\keys\snaptask-release.jks")) | gh secret set RELEASE_KEYSTORE_BASE64
gh secret set RELEASE_STORE_PASSWORD
gh secret set RELEASE_KEY_ALIAS
gh secret set RELEASE_KEY_PASSWORD
```

Kiểm tra đủ 4 tên đã hiện (GitHub không hiển thị lại giá trị):

```powershell
gh secret list
```

---

## 4. Chuyển từ bản APK ký debug sang bản ký khóa cố định (không mất dữ liệu)

Android không cho cài đè APK khác chữ ký. Vì các bản build trước ký bằng debug key, bạn chỉ cần làm đúng 1 lần duy nhất như sau:

1. Mở SnapTask đang cài trên điện thoại > vào tab **Thư mục** > chọn **Xuất sao lưu** (nên đặt mật khẩu để tạo tệp `.snaptask` mã hóa AES-256).
2. Lưu tệp sao lưu ra nơi dễ tìm (Downloads hoặc Google Drive).
3. Gỡ cài đặt bản SnapTask cũ ký debug.
4. Cài đặt bản SnapTask mới đã ký bằng Keystore cố định.
5. Mở app > vào tab **Thư mục** > chọn **Khôi phục từ sao lưu**, chọn lại tệp `.snaptask` vừa xuất và nhập mật khẩu. Toàn bộ công việc, thư mục, chu kỳ lặp và ảnh Trước/Sau sẽ được khôi phục nguyên vẹn.

Từ các phiên bản tiếp theo trở đi, mọi bản build CI có cùng 4 secret sẽ **cài đè cập nhật trực tiếp** mà không cần gỡ app nữa.

---

## 5. Phát hành phiên bản bằng Git tag

Sau khi đã nạp đủ 4 secret, đẩy tag để kích hoạt [`.github/workflows/release.yml`](../.github/workflows/release.yml):

```powershell
git tag v3.5.0
git push origin v3.5.0
```

Nếu thiếu bất kỳ secret nào trong 4 biến trên, workflow `release.yml` sẽ chủ động dừng lỗi để tránh phát hành nhầm bản ký debug.
