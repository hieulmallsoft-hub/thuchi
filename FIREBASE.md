# Bật đăng nhập và đồng bộ

App chạy bình thường khi chưa làm các bước này. Màn "Tài khoản" chỉ báo là chưa được cấu hình.

## Trên Firebase Console (https://console.firebase.google.com)

1. **Tạo dự án** (gói Spark miễn phí là đủ). Không cần bật Google Analytics.
2. **Thêm app Android** với package name `com.mewney.moneynote`.
3. **Thêm dấu vân tay SHA-1** của máy build (bắt buộc cho đăng nhập Google). Lấy bằng lệnh:

   ```
   ./gradlew signingReport
   ```

   Chép dòng `SHA1` của biến thể `debug`. Khi phát hành thật, thêm cả SHA-1 của khóa release
   (và của Play App Signing nếu đưa lên Google Play).
4. **Authentication → Sign-in method**: bật **Email/Password** và **Google**.
5. **Firestore Database → Create database**: chọn vị trí `asia-southeast1` (Singapore), chế độ production.
6. **Firestore → Rules**: dán nội dung file [firestore.rules](firestore.rules) rồi bấm **Publish**.
   Luật này để mỗi người chỉ đọc và ghi được dữ liệu của chính mình.
7. **Project settings → Your apps**: tải `google-services.json` (tải **sau** bước 3 và 4) và đặt vào thư mục `app/`.

Sau đó build lại app. File `google-services.json` đã nằm trong `.gitignore`.

## Cách đồng bộ hoạt động

- Đồng bộ khi app đang mở: lúc khởi động, sau khi bạn sửa dữ liệu, và khi bản trên tài khoản thay đổi.
- Chỉ một bên thay đổi: bên đó được chép sang bên kia.
- Cả hai cùng thay đổi: app hỏi bạn giữ bên nào. Bên không chọn bị thay thế, không gộp.
- Máy mới chưa ghi gì: tự tải dữ liệu từ tài khoản về.
- Toàn bộ dữ liệu nằm trong một tài liệu Firestore (nén gzip, tối đa khoảng 1 MB).
- Mã PIN và cài đặt không được đồng bộ.

## Chạy thử bằng Firebase giả lập (không cần dự án thật, không thử được đăng nhập Google)

Cần Node.js và Java.

```
npx firebase-tools@13 emulators:start --project demo-sothuchi
./gradlew installDebug -PfirebaseEmulator=10.0.2.2
```

`10.0.2.2` là địa chỉ máy tính nhìn từ máy ảo Android.
