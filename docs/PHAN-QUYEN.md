# Phân quyền 3 vai trò

| Vai trò | Phạm vi | Nguyên tắc |
|---|---|---|
| **Sinh viên** | Chỉ dữ liệu của chính mình | Xem, đăng ký ở, báo sự cố, trả tiền bằng VietQR |
| **Nhân viên** | Chỉ các **tòa được giao** (bảng `staff_buildings`; chưa giao tòa nào = tất cả) | Vận hành hằng ngày. Thao tác khó đảo ngược phải **gửi đề xuất** |
| **Quản trị viên** | Toàn hệ thống | Cấu hình, tài khoản, giao tòa, tài chính, **duyệt đề xuất** |

## Bảng quyền chi tiết

✔ = được phép · ✉ = phải gửi đề xuất để quản trị viên duyệt · — = không có quyền

| Chức năng | Sinh viên | Nhân viên | Quản trị viên |
|---|:-:|:-:|:-:|
| **Tổng quan** theo vai trò | ✔ (của mình) | ✔ (tòa được giao) | ✔ |
| **Sinh viên**: xem, thêm, sửa, ngừng hồ sơ | — | ✔ | ✔ |
| Cập nhật thông tin liên hệ của mình | ✔ | — | — |
| **Phòng**: xem, chỗ trống | ✔ | ✔ (tòa được giao) | ✔ |
| Thêm, sửa, đổi trạng thái phòng | — | ✔ (tòa được giao) | ✔ |
| **Đăng ký ở**: gửi, hủy | ✔ | — | — |
| Duyệt đăng ký, phân / chuyển / trả phòng | — | ✔ (tòa được giao) | ✔ |
| **Hợp đồng**: xem | ✔ (của mình) | ✔ (tòa được giao) | ✔ |
| Lập, sửa nháp, ký, gia hạn | — | ✔ | ✔ |
| Sửa tiền phòng hợp đồng đang hiệu lực | — | — | ✔ |
| Kết thúc hợp đồng trước hạn | — | ✉ | ✔ |
| Hủy hợp đồng nháp | — | ✉ | ✔ |
| **Thu phí**: xem hóa đơn, mã VietQR | ✔ (của mình) | ✔ | ✔ |
| Ghi điện nước, lập hóa đơn, thu tiền, thêm phí | — | ✔ (tòa được giao) | ✔ |
| Sửa chỉ số điện nước đã nhập | — | — | ✔ |
| Hủy hóa đơn | — | ✉ | ✔ |
| Xóa khoản phí khỏi hóa đơn | — | — | ✔ |
| **Sự cố**: gửi, hủy yêu cầu của mình | ✔ | — | — |
| Tiếp nhận (tự nhận việc), từ chối, cập nhật, hoàn tất | — | ✔ (tòa được giao, việc của mình) | ✔ |
| Phân công / đổi người phụ trách | — | — | ✔ |
| **Báo cáo** sinh viên, sử dụng phòng, phòng trống | — | ✔ (tòa được giao) | ✔ |
| Báo cáo doanh thu & công nợ | — | — | ✔ |
| **Đề xuất**: gửi, rút | — | ✔ | — |
| Duyệt / từ chối đề xuất | — | — | ✔ |
| **Tài khoản**, vai trò, giao tòa cho nhân viên | — | — | ✔ |
| Đổi mật khẩu của mình | ✔ | ✔ | ✔ |

## Thực thi ở đâu

Mỗi quy tắc nằm ở **một** nơi để các chức năng không xung đột:

1. **Vai trò theo URL** – `security/SecurityConfig.java`.
2. **Vai trò theo thao tác** – `@PreAuthorize` trên từng controller.
3. **Phạm vi tòa** – `security/StaffScope.java`, gọi trong service phòng, phân phòng, hợp đồng, hóa đơn, điện nước, sự cố, báo cáo, tra cứu.
4. **Chủ sở hữu dữ liệu** – trong từng service (sinh viên chỉ đọc dữ liệu có `studentId` của mình).
5. **Đề xuất – duyệt** – `approval/ApprovalService.java`: khi duyệt, gọi lại đúng `ContractService.terminate/cancel`, `InvoiceService.cancel`, nên mọi kiểm tra nghiệp vụ (công nợ, trạng thái) vẫn áp dụng; nếu không hợp lệ thì hoàn tác và đề xuất vẫn chờ duyệt.
6. **Giao diện** – `frontend/assets/js/permissions.js` (hàm `can(...)`) chỉ để ẩn/hiện menu và nút; trang **Quyền của tôi** hiển thị đúng bảng này.

## Bảo mật đăng nhập

- Sinh viên tự đăng ký ở `register.html`; nếu nhà trường đã có hồ sơ (mã SV) thì phải nhập đúng ngày sinh để liên kết.
  Mật khẩu ≥ 8 ký tự, có cả chữ và số; lưu bằng BCrypt.
- Sai mật khẩu 5 lần liên tiếp với cùng tên đăng nhập (hoặc 30 lần từ cùng IP) → tạm khóa đăng nhập 5 phút.
- Mỗi tab gửi kèm mã tài khoản đang hiển thị; nếu phiên đã bị tab khác đổi sang tài khoản khác, backend từ chối và yêu cầu đăng nhập lại (tránh tab "Sinh viên" thấy dữ liệu của quản trị viên).
