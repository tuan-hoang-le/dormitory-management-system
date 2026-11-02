# Tài liệu dự án: Hệ thống quản lý ký túc xá

## 1. Đối tượng người dùng cuối
Hệ thống quản lý ký túc xá có thể phục vụ các nhóm người dùng chính:
- **Sinh viên:** đăng ký phòng, xem thông tin phòng, hợp đồng, phí ký túc xá, gửi yêu cầu sửa chữa.
- **Quản lý ký túc xá:** quản lý sinh viên, phòng, hợp đồng, đăng ký ở, chuyển phòng và tình trạng phòng.
- **Nhân viên:** quản lý thu phí, điện nước, tài sản và xử lý các yêu cầu của sinh viên.
- **Quản trị viên:** quản lý tài khoản, phân quyền và cấu hình hệ thống.

## 2. Sản phẩm cuối
Một ứng dụng quản lý ký túc xá có giao diện web, kết nối với cơ sở dữ liệu tập trung, giúp quản lý toàn bộ thông tin về sinh viên, phòng ở, hợp đồng, thanh toán và các hoạt động liên quan.

Sản phẩm cuối có thể gồm:
- Website quản lý cho quản trị viên và nhân viên.
- Giao diện cho sinh viên để đăng ký và tra cứu thông tin.
- Cơ sở dữ liệu lưu trữ và quản lý dữ liệu.
- Báo cáo / thống kê phục vụ quản lý.

## 3. Công nghệ sử dụng

| Thành phần | Công nghệ đề xuất |
|---|---|
| Giao diện (frontend) | HTML, CSS, JavaScript, Bootstrap |
| Máy chủ (backend) | Java Spring Boot |
| Cơ sở dữ liệu (database) | MySQL |
| ORM | Spring Data JPA / Hibernate |
| API | RESTful API |
| Công cụ phát triển | IntelliJ IDEA / VS Code |
| Quản lý mã nguồn | GitHub |
| Triển khai | Docker hoặc máy chủ cục bộ |

## 4. Chức năng chính cần đáp ứng

### 4.1. Quản lý tài khoản
- Đăng nhập, đăng xuất.
- Phân quyền sinh viên, nhân viên, quản trị viên.

### 4.2. Quản lý sinh viên
- Thêm, sửa, xóa, tìm kiếm thông tin sinh viên.
- Xem danh sách sinh viên đang ở ký túc xá.

### 4.3. Quản lý phòng
- Thêm, sửa, xóa phòng.
- Theo dõi sức chứa và số người đang ở.
- Theo dõi trạng thái phòng: trống, đang ở, bảo trì.

### 4.4. Đăng ký và phân phòng
- Sinh viên đăng ký ở.
- Kiểm tra phòng còn chỗ.
- Phân phòng hoặc chuyển phòng.

### 4.5. Quản lý hợp đồng
- Tạo và quản lý hợp đồng ký túc xá.
- Theo dõi thời hạn hợp đồng.

### 4.6. Quản lý thu phí
- Quản lý tiền phòng, điện, nước và các khoản phí khác.
- Theo dõi trạng thái đã thanh toán / chưa thanh toán.

### 4.7. Quản lý sự cố và yêu cầu
- Sinh viên gửi yêu cầu sửa chữa.
- Nhân viên tiếp nhận và cập nhật trạng thái xử lý.

### 4.8. Thống kê và báo cáo
- Số lượng sinh viên.
- Tình trạng sử dụng phòng.
- Doanh thu và các khoản chưa thanh toán.
- Danh sách phòng còn trống.

## 5. Yêu cầu phi chức năng
- **Hiệu năng:** thao tác tra cứu và cập nhật dữ liệu phải nhanh, đáp ứng tốt nhiều người dùng.
- **Bảo mật:** xác thực người dùng, phân quyền, bảo vệ thông tin cá nhân.
- **Tính chính xác:** dữ liệu phải nhất quán, đặc biệt với số phòng, hợp đồng và thanh toán.
- **Tính dễ sử dụng:** giao diện rõ ràng, dễ học và dễ thao tác.
- **Tính tin cậy:** hạn chế mất dữ liệu và có cơ chế sao lưu / phục hồi.
- **Tính mở rộng:** có thể bổ sung thêm chức năng như thanh toán trực tuyến, thông báo hoặc ứng dụng di động.
- **Tính bảo trì:** mã nguồn có cấu trúc rõ ràng, dễ sửa chữa và nâng cấp.
