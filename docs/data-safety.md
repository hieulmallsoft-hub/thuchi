# Khai báo Data safety cho Google Play (Mewney)

Dùng làm bản nháp khi điền biểu mẫu **Data safety** trong Play Console. Trả lời theo đúng các chức năng hiện có của app.

## Thu thập và chia sẻ

| Loại dữ liệu | Thu thập? | Chia sẻ? | Bắt buộc? | Mục đích | Mã hóa khi truyền? | Có xóa được? |
|---|---|---|---|---|---|---|
| Email | Có (khi đăng ký/đăng nhập) | Không | Không (chỉ khi dùng đồng bộ) | Quản lý tài khoản | Có (HTTPS) | Có, xóa tài khoản trong app |
| Tên hiển thị | Có (nếu bạn đặt) | Không | Không | Hiển thị lời chào | Có | Có |
| Thông tin tài chính (giao dịch, ví, ngân sách) | Có | Không | Không (dùng local được) | Chức năng chính của app; đồng bộ khi đăng nhập | Có | Có |
| Ảnh (hóa đơn đính kèm) | Có (nếu bạn chụp) | Không | Không | Lưu trên máy | Không truyền đi | Có |
| Âm thanh giọng nói | Không lưu; xử lý tạm bởi dịch vụ nhận diện của điện thoại | Có thể qua dịch vụ của Google | Không | Nhập giao dịch bằng giọng nói | Có | Không lưu |
| Mã quảng cáo của thiết bị | Có (AdMob) | Có (Google AdMob) | Không | Quảng cáo | Có | Đặt lại trong cài đặt Android |
| Tương tác với quảng cáo | Có (AdMob) | Có (Google AdMob) | Không | Quảng cáo | Có | Không |

## Trả lời các câu hỏi chính

- **Có thu thập dữ liệu không?** Có.
- **Dữ liệu có được mã hóa khi truyền không?** Có.
- **Người dùng có thể yêu cầu xóa dữ liệu không?** Có: trong app (Tài khoản → Xóa tài khoản) và qua email liên hệ trong chính sách.
- **Có bán dữ liệu không?** Không.
- **App có quảng cáo không?** Có.
- **Đăng nhập có bắt buộc không?** Không. App dùng đầy đủ khi không đăng nhập; đăng nhập chỉ để đồng bộ.

## Chính sách quyền riêng tư

Link công khai: `https://hieulmallsoft-hub.github.io/thuchi/privacy-policy.html` (cần bật GitHub Pages cho thư mục `docs/` của nhánh `main`).
