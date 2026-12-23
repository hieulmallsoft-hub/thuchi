# Phát hành lên Google Play

## 1. Tạo keystore (một lần, tự giữ kỹ)
Mất keystore = không cập nhật được app nữa. Sao lưu ở nơi an toàn, **không commit**.

    keytool -genkeypair -v -keystore sothuchi-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000

## 2. Tạo `keystore.properties` ở thư mục gốc (đã nằm trong .gitignore)
    storeFile=C:/duong/dan/sothuchi-upload.jks
    storePassword=...
    keyAlias=upload
    keyPassword=...

## 3. Build bản đã ký
    ./gradlew bundleRelease
Kết quả: `app/build/outputs/bundle/release/app-release.aab` (tải file này lên Play Console).
Không có `keystore.properties` thì file vẫn build nhưng **chưa ký**, Play sẽ không nhận.

## 4. Firebase (đăng nhập Google, đồng bộ)
Lấy SHA-1 và SHA-256 của keystore:

    keytool -list -v -keystore sothuchi-upload.jks -alias upload

Thêm cả hai vào Firebase Console > Project settings > app Android `com.mewney.moneynote`.
Nếu dùng Play App Signing, thêm cả SHA của "App signing key" trong Play Console > App integrity.
Tải lại `google-services.json` nếu console yêu cầu.

## 5. Mỗi lần phát hành mới
Tăng `versionCode` (và `versionName`) trong `app/build.gradle.kts`.

## 6. Hồ sơ store
Chính sách quyền riêng tư (URL công khai), khai báo Data safety (mic, đăng nhập, dữ liệu tài chính lưu cloud),
icon 512px, ảnh chụp màn hình, mô tả, phân loại độ tuổi.
