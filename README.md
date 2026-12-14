# Everest Box — Android Screen Stream lên màn hình ô tô

Ứng dụng Android cho phép **stream màn hình điện thoại** (YouTube, FPT Play, TikTok, Gọi điện, Bản đồ, Zalo và mọi app bên thứ 3) trực tiếp lên **màn hình ô tô (8" – 12.3")** thông qua **cáp USB** hoặc **Bluetooth / Android Auto không dây**.

---

## Kiến trúc & Công nghệ

- **Ngôn ngữ & UI**: Kotlin 2.0 + Jetpack Compose (Material 3) — giao diện tông xanh Everest hiện đại, hiệu ứng nhấn đàn hồi, công tắc và segmented control kiểu iOS, tự động responsive (1 cột trên điện thoại dọc, 2 cột trên màn hình ngang / tablet).
- **Luồng hình ảnh Zero-Copy GPU**: `MediaProjection` → `VirtualDisplay` → `SurfaceTexture (OES)` → `OpenGL ES 2.0` (`EglCore` + `GlRenderer` trên `HandlerThread` ưu tiên hiển thị `THREAD_PRIORITY_DISPLAY`) → Surface màn hình Android Auto.
  - Bo góc màn hình bằng shader SDF chống răng cưa.
  - Tự động co giãn giữ tỷ lệ và trừ vùng thanh điều hướng (`visibleArea`) phù hợp mọi kích thước màn hình ô tô (12 inch ngang, 12.3 inch siêu rộng, 12 inch dọc SYNC 4).
- **Mở app trực tiếp (không dùng URL web)**: `AppCatalog` + `QuickApps` dò trực tiếp toàn bộ app đã cài trên máy (YouTube, FPT Play, TikTok, Gọi điện, Google Maps, Zalo, Spotify, Zing MP3, Netflix, VietMap...) và mở đúng ứng dụng gốc trên điện thoại.
- **Ra lệnh bằng giọng nói tiếng Việt**: `VoiceController` + `VoiceCommandParser` + `AppSearchExecutor` hỗ trợ nói tự nhiên ngay trên điện thoại hoặc nút **Micro** trên màn hình Android Auto (ví dụ: *"Mở YouTube tìm nhạc Sơn Tùng"*, *"Mở TikTok tìm review Ford Everest"*, *"Mở FPT Play xem bóng đá"*, *"Chỉ đường đến sân bay Nội Bài"*, *"Gọi 0912345678"*). Với các app hỗ trợ search Intent gốc (YouTube, Google Maps, Spotify, Zing MP3...), app mở thẳng trang kết quả tìm kiếm; với app không mở Intent tìm kiếm (FPT Play, TikTok, Zalo...), dịch vụ Trợ năng tự động bấm kính lúp, nhập đúng từ khóa và nhấn tìm ngay bên trong app.
- **Điều khiển cảm ứng hai chiều**: `MirrorScreen` (`Car App Library 1.4`) nhận thao tác chạm / cuộn / vuốt nhanh (`onClick`, `onScroll`, `onFling`) từ màn hình xe → `GestureBridge` quy đổi tọa độ → `TouchInjectorService` (`AccessibilityService`) thực thi thao tác trên điện thoại.
- **Ép xoay ngang toàn máy**: `OrientationController` dùng overlay 1×1 px giúp các app (YouTube, FPT Play...) xoay ngang phủ rộng màn hình 12 inch.

### Cấu trúc thư mục

```text
app/src/main/java/com/everest/box/
├── EverestApp.kt                  # Khởi tạo Prefs & MirrorEngine
├── core/
│   ├── MirrorHub.kt               # StateFlow dùng chung giữa Phone UI, Service & Car
│   ├── Permissions.kt             # Kiểm tra & mở nhanh các màn hình cấp quyền
│   ├── Prefs.kt                   # Lưu cấu hình chất lượng, xoay ngang, bo góc...
│   └── QuickApps.kt               # Mở nhanh YouTube, FPT Play, TikTok, Gọi điện...
├── mirror/
│   ├── MirrorEngine.kt            # Pipeline OpenGL ES trên luồng riêng
│   ├── MirrorLayout.kt            # Tính toán tỷ lệ responsive & quy đổi tọa độ chạm
│   ├── IdleArt.kt                 # Màn hình chờ Everest trên xe
│   ├── OrientationController.kt   # Ép xoay ngang màn hình
│   ├── ProjectionService.kt       # Foreground Service giữ MediaProjection & WakeLock
│   └── gl/
│       ├── EglCore.kt             # Quản lý EGL context & window surface
│       └── GlRenderer.kt          # Shader nền xanh Everest & bo góc OES
├── input/
│   ├── TouchInjectorService.kt    # AccessibilityService mô phỏng chạm & vuốt
│   └── GestureBridge.kt           # Chuyển sự kiện từ màn hình xe thành cử chỉ điện thoại
├── car/
│   ├── MirrorCarAppService.kt     # Entry point Android Auto (CarAppService)
│   └── MirrorScreen.kt            # Màn hình trên xe + thanh Back/Home/Recents/Rotate/Pan
└── ui/
    ├── MainActivity.kt            # Xin quyền MediaProjection & điều phối vòng đời
    ├── HomeScreen.kt              # Dashboard responsive xanh Everest
    ├── theme/Theme.kt             # Bảng màu Everest & Typography
    └── components/
        ├── Controls.kt            # GlassCard, bouncyClickable, IosSwitch, SegmentedControl
        ├── Widgets.kt             # StreamButton, StatusPill, PermissionTile, SettingRow
        ├── CarPreviewDialog.kt    # Chế độ giả lập màn hình 12" để test ngay trên máy
        └── GuideSheet.kt          # Bottom sheet hướng dẫn kết nối USB / Bluetooth
```

---

## File APK đã build sẵn

- **Bản Release (tối ưu R8, dung lượng nhẹ — khuyên dùng để cài lên điện thoại)**:
  `dist/EverestBox-v1.0.0.apk` (copy từ `app/build/outputs/apk/release/app-release.apk`)
- **Bản Debug (dùng khi test với máy ảo / Android Auto DHU trên PC)**:
  `app/build/outputs/apk/debug/app-debug.apk`

---

## Cách test đơn giản nhất (3 cấp độ)

### Cách 1: Test ngay trên 1 chiếc điện thoại (không cần xe, không cần PC)

1. Chép file `dist/EverestBox-v1.0.0.apk` vào điện thoại Android (Android 8.0+) và cài đặt.
2. Mở **Everest Box** → cấp quyền **Cảm ứng từ xe** (Trợ năng).
   - *Lưu ý Android 13+*: Vì cài APK ngoài CH Play, nếu mục Trợ năng bị mờ, bấm **Cách kết nối → Mở Thông tin ứng dụng** → chạm dấu **3 chấm góc trên bên phải** → chọn **Cho phép cài đặt bị hạn chế**, rồi quay lại bật Trợ năng.
3. Cấp quyền **Xoay ngang** (Hiển thị trên ứng dụng khác).
4. Bấm nút tròn **Bắt đầu** → đồng ý **Bắt đầu ngay** (chọn chia sẻ *Toàn bộ màn hình* trên Android 14+).
5. Bấm **Giả lập màn 12"** ngay trên màn hình chính để:
   - Xem trực tiếp luồng hình ảnh OpenGL ES bo góc đang chạy thật.
   - Chuyển đổi qua lại giữa 3 chuẩn màn hình xe: **12" Ngang (16:9)**, **12.3" Siêu rộng (21:9)**, **12" Dọc SYNC 4 (3:4)**.
   - Bấm thử các nút thanh điều khiển xe (**Quay lại**, **Trang chủ**, **Đa nhiệm**, **Xoay ngang**).

### Cách 2: Test giao diện Android Auto thật trên màn hình ô tô (qua USB hoặc Bluetooth)

1. Trên điện thoại, vào **Cài đặt → Android Auto**:
   - Cuộn xuống dưới cùng, chạm **10 lần** vào mục **Phiên bản** để bật chế độ nhà phát triển.
   - Chạm dấu **3 chấm góc trên → Cài đặt nhà phát triển → tích chọn "Nguồn không xác định" (Unknown sources)**.
2. Cắm **cáp USB** vào xe (hoặc kết nối **Bluetooth** nếu xe hỗ trợ Android Auto không dây).
3. Trên màn hình 12 inch của xe, mở ứng dụng **Everest Box**.
4. Trên điện thoại, nhấn **Bắt đầu** → mở YouTube, FPT Play, TikTok, Gọi điện... để sử dụng trực tiếp trên màn hình xe.
   - *Mẹo cuộn TikTok / YouTube trên màn hình xe*: chạm biểu tượng **bàn tay (Pan)** ở góc màn hình Android Auto để bật chế độ vuốt cuộn.

### Cách 3: Test Android Auto trên máy tính bằng Desktop Head Unit (DHU) — giả lập màn hình xe thật

**Desktop Head Unit (DHU)** là trình giả lập màn hình ô tô Android Auto chính chủ của Google chạy trên Windows — hiển thị giao diện màn hình ô tô thật (hỗ trợ chỉnh 12 inch ngang/dọc) để test trực tiếp với điện thoại qua cáp USB:
1. Cài gói DHU bằng Android SDK (`D:\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat "extras;google;auto"`).
2. Bật **USB Debugging** trên điện thoại, cài bản **Debug APK** (`adb install dist/EverestBox-v1.0.0-debug.apk`).
3. Trong **Cài đặt Android Auto → Cài đặt nhà phát triển → Khởi động máy chủ đầu máy (Start head unit server)**.
4. Trên PC chạy: `adb forward tcp:5277 tcp:5277`, rồi chạy `D:\Android\Sdk\extras\google\auto\desktop-head-unit.exe`.

---

## Build lại APK từ mã nguồn

```powershell
$env:JAVA_HOME = 'D:\Android\jdk-21.0.13.1+2'
$env:ANDROID_HOME = 'D:\Android\Sdk'
.\gradlew.bat assembleDebug assembleRelease
```
#   e v e r e s t - b o x  
 