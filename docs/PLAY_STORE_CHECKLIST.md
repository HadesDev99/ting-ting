# Google Play Console — Hướng dẫn & Mẫu khai báo phát hành Ting Ting

> Tài liệu này tổng hợp sẵn toàn bộ file build, URL Privacy Policy và nội dung khai báo bắt buộc để đưa **Ting Ting** lên Google Play Console mà không bị từ chối quyền nhạy cảm.

---

## 1. File build cần upload lên Play Console

Sau khi chạy `./gradlew bundleRelease`:
- **Android App Bundle (`.aab`):** `app/build/outputs/bundle/release/app-release.aab`
- **File giải mã R8/ProGuard (`mapping.txt`):** `app/build/outputs/mapping/release/mapping.txt` *(upload cùng bản release để xem được crash log rõ trên Android Vitals)*
- **Target SDK:** `35` (Android 15) • **Min SDK:** `26` (Android 8.0)

> Lưu ý: Hãy bật **Play App Signing** khi tạo app trên Play Console và giữ cẩn thận file `keystore/tingting-release.jks` + `keystore.properties` ở máy cá nhân.

---

## 2. Privacy Policy URL & App Content

- **Privacy Policy URL (GitHub Pages):**
  `https://hadesdev99.github.io/ting-ting/privacy-policy.html`

### Data Safety (An toàn dữ liệu)
- **Does your app collect or share any of the required user data types?** → **No**
  *(Toàn bộ thông báo và lịch sử chỉ lưu cục bộ trong Room DB & DataStore trên máy, không gửi đi bất kỳ server nào, đã tắt `android:allowBackup="false"`.)*
- **Ads:** **No, my app does not contain ads.**

---

## 3. Khai báo quyền nhạy cảm (Sensitive Permissions & Foreground Service)

### A. Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)
**Use case justification (copy dán vào Play Console):**
> Ting Ting helps small shopkeepers and street vendors verify incoming QR/bank transfers hands-free while serving customers. A persistent foreground service (`specialUse`) is required so the user's selected `NotificationListenerService` remains reliable across vendor background restrictions and provides an ongoing notification displaying today's total received amount plus a 1-tap Pause/Resume audio toggle (`Tạm tắt` / `Bật lại`). Android's standard foreground service types (mediaPlayback, dataSync, connectedDevice, etc.) do not cover continuous local payment-notification monitoring and audio status control.

### B. Notification Listener (`BIND_NOTIFICATION_LISTENER_SERVICE`)
**Explanation:**
> All payment notification reading is strictly opt-in. By default, no apps are enabled. Users manually choose which banking, e-wallet, or SMS apps Ting Ting should monitor. Incoming notifications are parsed 100% locally on-device to extract transfer amounts and read them aloud via local Android TTS. OTP and security messages are filtered out automatically, and no notification text leaves the device.

### C. Battery Optimization Exception (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
**Explanation:**
> Shopkeepers rely on immediate voice alerts for bank transfers even when the phone screen is off or locked at the counter. Aggressive OEM battery savers frequently kill or delay `NotificationListenerService` and TTS playback. Ting Ting optionally guides users to whitelist the app from battery optimization via `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` so received payments are announced reliably in real time.

### D. Quay video demo bắt buộc gửi Google Play (~20–30 giây)
Google Play Review sẽ yêu cầu link YouTube (Unlisted) hoặc file MP4 quay trực tiếp trên điện thoại cho thấy:
1. Mở app **Ting Ting** → bấm **Cài đặt → Chọn ứng dụng** → chọn 1 app (vd *Tin nhắn SMS* hoặc *Vietcombank*).
2. Hiện màn hình xin quyền **Quyền đọc thông báo** và **Tắt tiết kiệm pin** (nêu rõ lý do cho người dùng thấy).
3. Chuyển khoản / gửi 1 thông báo test → kéo thanh trạng thái thấy **notification chạy nền** đang hiện số tiền hôm nay và nút **Tạm tắt / Bật lại**, đồng thời loa đọc số tiền thành tiếng.

---

## 4. Lưu ý Closed Testing (tài khoản cá nhân mới)
- Nếu tài khoản Google Play Console của bạn là **tài khoản cá nhân tạo mới sau 11/2023**, Google yêu cầu app phải chạy **Closed Testing với tối thiểu 12 tester opt-in liên tục trong 14 ngày** trước khi mở nút *Apply for Production*.
- Kiểm tra sẵn package `com.tuan.tingting` khi tạo app trên Play Console; nếu bị báo đã tồn tại trên Play Store, chỉ cần đổi `applicationId` trong `app/build.gradle.kts` trước khi upload bản `.aab` đầu tiên.
