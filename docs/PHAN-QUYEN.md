# Phân quyền 3 vai trò

Chức năng bám theo báo cáo phân tích thiết kế "Hệ thống quản lý ký túc xá" (quản lý sinh viên, phòng, thanh toán,
thiết bị, vi phạm, tra cứu, báo cáo thống kê). "Ban quản lý" trong báo cáo được tách thành hai vai trò:
**nhân viên thao tác, quản trị viên giám sát** (người làm khác người duyệt).

| Vai trò | Phạm vi | Nguyên tắc |
|---|---|---|
| **Sinh viên** | Chỉ dữ liệu của chính mình | Hồ sơ cá nhân, đăng ký ở, xem phòng/thiết bị phòng mình, xin gia hạn/chấm dứt HĐ, trả tiền VietQR, tra cứu vi phạm, báo sự cố |
| **Nhân viên** | Chỉ các **tòa được giao** (`staff_buildings`; chưa giao tòa nào = tất cả) | Làm toàn bộ nghiệp vụ hằng ngày. Thao tác khó đảo ngược phải **gửi đề xuất** |
| **Quản trị viên** | Toàn hệ thống | **Chỉ xem** nghiệp vụ (chế độ giám sát). Duyệt đề xuất, giao việc, nhân viên, tài khoản, bảng giá, báo cáo tài chính, điều chỉnh sai sót |

## Bảng quyền chi tiết

✔ = được phép · 👁 = chỉ xem · ✉ = gửi đề xuất để quản trị viên duyệt · — = không có quyền

| Chức năng | Sinh viên | Nhân viên | Quản trị viên |
|---|:-:|:-:|:-:|
| **Tổng quan** theo vai trò | ✔ (của mình) | ✔ (tòa được giao) | ✔ + việc cần QTV xử lý |
| **Thông tin cá nhân** (liên hệ, quê quán, dân tộc, CCCD, diện ưu tiên) | ✔ | — | — |
| **Quản lý sinh viên**: thêm, sửa, ngừng hồ sơ | — | ✔ | 👁 |
| **Quản lý phòng**: thêm, sửa, đổi trạng thái | đang ở: chỉ phòng mình; chưa có phòng: phòng còn chỗ | ✔ (tòa được giao) | 👁 |
| Bảng giá thuê theo loại phòng | 👁 | 👁 | ✔ |
| **Đăng ký ở**: gửi, hủy | ✔ | — | — |
| Duyệt đăng ký (theo diện ưu tiên), xếp / chuyển / trả phòng | — | ✔ (tòa được giao) | 👁 |
| **Quản lý hợp đồng**: lập (tiền phòng mặc định theo giá loại phòng), sửa nháp, ký, gia hạn | — | ✔ | 👁 |
| Xin gia hạn / chấm dứt hợp đồng của mình | ✔ | — | — |
| Xử lý yêu cầu của sinh viên: gia hạn ngay; chấm dứt / hủy | — | ✔ / ✉ (tự tạo đề xuất) | duyệt đề xuất |
| Kết thúc hợp đồng trước hạn, hủy hợp đồng nháp | — | ✉ | duyệt đề xuất |
| Điều chỉnh tiền phòng hợp đồng đang hiệu lực | — | — | ✔ |
| **Quản lý thanh toán**: ghi điện nước, lập hóa đơn, thu tiền, thêm phí | — | ✔ (tòa được giao) | 👁 |
| Mã VietQR; "Tôi đã thanh toán" (→ Chờ xác nhận) | ✔ | — | — |
| Xác nhận đã nhận tiền VietQR (→ Đã thanh toán) | — | ✔ | — |
| Hủy hóa đơn | — | ✉ | duyệt đề xuất |
| Sửa chỉ số điện nước đã nhập, xóa khoản phí | — | — | ✔ |
| **Quản lý thiết bị**: thêm, sửa, phân bổ, đổi tình trạng | xem phòng mình, báo hỏng | ✔ (tòa được giao) | 👁 |
| **Quản lý vi phạm**: ghi nhận, sửa, đánh dấu đã xử lý | tra cứu của mình | ✔ (tòa được giao) | 👁 |
| **Sự cố**: gửi, hủy yêu cầu của mình | ✔ | — | — |
| Tự nhận, từ chối, cập nhật, hoàn tất sự cố | — | ✔ (tòa được giao, việc của mình) | 👁 |
| Giao việc / đổi người phụ trách sự cố | — | — | ✔ |
| **Báo cáo thống kê** sinh viên, sử dụng phòng, phòng trống | — | ✔ (tòa được giao) | ✔ |
| Báo cáo doanh thu & công nợ | — | — | ✔ |
| **Đề xuất**: gửi, rút / duyệt, từ chối | — | gửi, rút | duyệt, từ chối |
| **Quản lý nhân viên** (phân tòa, giao việc, khối lượng việc), **tài khoản** | — | — | ✔ |
| **Thông báo** (chuông cạnh avatar), đổi mật khẩu | ✔ | ✔ | ✔ |

## Thực thi ở đâu

Mỗi quy tắc nằm ở **một** nơi để các chức năng không xung đột:

1. **Vai trò theo URL** – `security/SecurityConfig.java`; **quản trị viên chỉ xem nghiệp vụ** – `security/AdminSupervisionGuard.java` (từ chối mọi thao tác ghi vào nghiệp vụ, trừ giao việc sự cố, điều chỉnh tiền phòng HĐ hiệu lực, sửa chỉ số điện nước, xóa khoản phí).
2. **Vai trò theo thao tác** – `@PreAuthorize` trên từng controller.
3. **Phạm vi tòa** – `security/StaffScope.java`, gọi trong service phòng, phân phòng, hợp đồng, hóa đơn, điện nước, sự cố, báo cáo, tra cứu.
4. **Chủ sở hữu dữ liệu** – trong từng service (sinh viên chỉ đọc dữ liệu có `studentId` của mình).
5. **Đề xuất – duyệt** – `approval/ApprovalService.java`: khi duyệt, gọi lại đúng `ContractService.terminate/cancel`, `InvoiceService.cancel`, nên mọi kiểm tra nghiệp vụ (công nợ, trạng thái) vẫn áp dụng; nếu không hợp lệ thì hoàn tác và đề xuất vẫn chờ duyệt.
6. **Giao diện** – `frontend/assets/js/permissions.js` (hàm `can(...)`) chỉ để ẩn/hiện menu và nút. (Trang **Quyền của tôi** đã được ẩn khỏi menu.)
7. **Thông báo** – `notification/NotificationService.java`, gọi trong đúng giao dịch của nghiệp vụ gốc (nghiệp vụ lỗi thì không có thông báo).
   Người nhận: sinh viên liên quan; nhân viên phụ trách tòa của phòng (chưa giao tòa = tất cả) + quản trị viên; người gửi đề xuất; người được giao việc.
   Người thực hiện thao tác không nhận thông báo của chính mình. Mỗi thông báo có `link` tới đúng trang và mục (`?id=`) để mở thẳng.

## Thông báo theo sự kiện

| Sự kiện | Người nhận | Mở tới |
|---|---|---|
| Sinh viên gửi đăng ký ở / sự cố | Nhân viên phụ trách tòa + quản trị viên | Đăng ký / Sự cố (đúng mục) |
| Duyệt / từ chối đăng ký, xếp / chuyển / trả phòng | Sinh viên | Đăng ký & phân phòng |
| Tiếp nhận, giao, đổi người, cập nhật, hoàn tất, từ chối sự cố | Sinh viên; người được giao | Chi tiết sự cố |
| Lập, ký, gia hạn, kết thúc, hủy, hết hạn hợp đồng | Sinh viên | Chi tiết hợp đồng |
| Hóa đơn mới, ghi nhận thanh toán, hủy hóa đơn | Sinh viên | Chi tiết hóa đơn |
| Nhân viên gửi đề xuất | Quản trị viên | Đề xuất (tô sáng dòng) |
| Duyệt / từ chối đề xuất | Nhân viên gửi | Đề xuất (tô sáng dòng) |
| Thay đổi tòa phụ trách | Nhân viên đó | Tổng quan |
| Sinh viên tự tạo tài khoản | Quản trị viên | Sinh viên (lọc sẵn mã SV) |

## Bảo mật đăng nhập

- Sinh viên tự đăng ký ở `register.html`; nếu nhà trường đã có hồ sơ (mã SV) thì phải nhập đúng ngày sinh để liên kết.
  Mật khẩu ≥ 8 ký tự, có cả chữ và số; lưu bằng BCrypt.
- Sai mật khẩu 5 lần liên tiếp với cùng tên đăng nhập (hoặc 30 lần từ cùng IP) → tạm khóa đăng nhập 5 phút.
- Mỗi tab gửi kèm mã tài khoản đang hiển thị; nếu phiên đã bị tab khác đổi sang tài khoản khác, backend từ chối và yêu cầu đăng nhập lại (tránh tab "Sinh viên" thấy dữ liệu của quản trị viên).
