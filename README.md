# Ting Ting — Loa thông báo chuyển khoản cho chủ quán

Ứng dụng Android Native (**Kotlin + Jetpack Compose + Material 3**) tự động đọc to số tiền chuyển khoản ngay khi có thông báo từ ngân hàng, ví điện tử hoặc SMS — chạy hoàn toàn trên máy, không cần internet phụ thuộc máy chủ, miễn phí và không quảng cáo.

## Tải file cài đặt (APK)

- **Tải bản chính thức mới nhất:** [Releases](https://github.com/HadesDev99/ting-ting/releases/latest) (`ting-ting-v1.0.0.apk`, ~2.2 MB, Android 8.0+ / API 26+)

### Hướng dẫn cài nhanh trên Android
1. Tải file `.apk` từ mục [Releases](https://github.com/HadesDev99/ting-ting/releases/latest) và cho phép cài đặt từ nguồn này.
2. Mở **Ting Ting** → vào **Cài đặt → Chọn ứng dụng** → chọn ngân hàng / ví / SMS bạn đang dùng.
3. Cấp các quyền được nhắc trên Trang chủ (**Quyền đọc thông báo**, **Thông báo nền**, **Tắt tiết kiệm pin**, **Giọng đọc tiếng Việt**).

---

## Tính năng chính

- **Chọn đúng app cần nghe (Opt-in):** Hỗ trợ sẵn 17 ngân hàng/ví phổ biến tại Việt Nam, SMS ngân hàng và bất kỳ ứng dụng nào cài trên máy.
- **4 chế độ lọc thông minh theo từng app:** *Chỉ tiền vào*, *Tiền vào & Tiền ra*, *Tất cả thông báo*, *Theo từ khóa* + danh sách từ khóa loại trừ & bộ lọc chặn mã OTP.
- **Linh hoạt nội dung đọc:** Chọn nhanh **Chỉ biến động số dư** (chỉ đọc số tiền) hoặc **Đọc cả nội dung** (kèm lời nhắn khách gửi) cùng xem trước câu đọc mẫu.
- **Âm thanh rõ ràng 48kHz:** 4 tiếng chuông tích hợp sẵn + chọn file `.mp3` / `.wav` riêng, đọc số tiền tiếng Việt tự nhiên qua Android TTS, điều chỉnh tốc độ và tự tăng âm lượng khi cần.
- **Tối ưu cho quầy bán hàng:**
  - Hàng đợi đọc tuần tự (FIFO), giữ `WakeLock` khi tắt màn hình.
  - Tự hoãn đọc khi đang nghe cuộc gọi (`AudioManager.mode`) và phát lại sau khi cúp máy.
  - **Giờ im lặng** tự động ban đêm (vd `22:00 – 07:00`) nhưng vẫn lưu lịch sử.
  - Nút **Tạm tắt / Bật lại** ngay trên thanh thông báo chạy nền.
  - Tổng hợp doanh thu theo ngày (tự reset `00:00`), chạm giao dịch để xem tin gốc đối chiếu khách, lọc loại giao dịch, gửi tóm tắt **Chốt ca** (Zalo / Tin nhắn) và xuất file **CSV (Excel)**.
  - Giao diện Light & Dark Mode tối giản tông Trắng – Đen Obsidian – Xanh dương.

---

## Build từ mã nguồn

Yêu cầu: **JDK 17** và **Android SDK 35** (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Để ký số bản Release minify R8 (`.apk` + `.aab`) cục bộ, tạo file `keystore.properties` ở thư mục gốc (không commit lên Git):

```properties
storeFile=keystore/tingting-release.jks
storePassword=YOUR_PASSWORD
keyAlias=tingting
keyPassword=YOUR_PASSWORD
```

Sau đó chạy:

```bash
./gradlew assembleRelease bundleRelease
```

---

## Quyền riêng tư & Google Play

- **Chính sách quyền riêng tư (Privacy Policy):** https://hadesdev99.github.io/ting-ting/privacy-policy.html
- **Hướng dẫn khai báo Google Play Console:** xem [docs/PLAY_STORE_CHECKLIST.md](./docs/PLAY_STORE_CHECKLIST.md)

## Bản quyền (License)

Copyright © 2026 HadesDev99. **All Rights Reserved** — xem chi tiết tại [LICENSE](./LICENSE).
Bạn có thể xem mã nguồn hoặc tải file APK chính thức tại [Releases](https://github.com/HadesDev99/ting-ting/releases) để sử dụng cá nhân/tại quán; nghiêm cấm sao chép, chỉnh sửa hoặc phát hành/thương mại hóa lại khi chưa có sự đồng ý bằng văn bản của tác giả.
