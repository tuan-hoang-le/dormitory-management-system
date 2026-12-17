# BÁO CÁO DỰ ÁN: HỆ THỐNG QUẢN LÝ KÝ TÚC XÁ

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue)
![Bootstrap](https://img.shields.io/badge/Bootstrap-5-purple)
![Tests](https://img.shields.io/badge/tests-65%20passing-success)

| | |
|---|---|
| **Môn học** | Cơ sở dữ liệu |
| **Mã lớp** | MAT3507 |
| **Giảng viên hướng dẫn** | TS. Nguyễn Thị Bích Thủy |
| **Nhóm thực hiện** | Nhóm 6 — xem [Chương 13](#chương-13-phân-công-công-việc) |
| **Mã nguồn** | https://github.com/tuan-hoang-le/dormitory-management-system |

---

## Mục lục

1. [Giới thiệu đề tài](#chương-1-giới-thiệu-đề-tài)
2. [Khảo sát và phân tích yêu cầu](#chương-2-khảo-sát-và-phân-tích-yêu-cầu)
3. [Kiến trúc và công nghệ](#chương-3-kiến-trúc-và-công-nghệ)
4. [Thiết kế cơ sở dữ liệu](#chương-4-thiết-kế-cơ-sở-dữ-liệu)
5. [Chức năng hệ thống](#chương-5-chức-năng-hệ-thống)
6. [Luồng nghiệp vụ](#chương-6-luồng-nghiệp-vụ)
7. [Bảo mật](#chương-7-bảo-mật)
8. [Hiệu năng và khả năng chịu tải](#chương-8-hiệu-năng-và-khả-năng-chịu-tải)
9. [Giao diện người dùng](#chương-9-giao-diện-người-dùng)
10. [Kiểm thử](#chương-10-kiểm-thử)
11. [Cài đặt và triển khai](#chương-11-cài-đặt-và-triển-khai)
12. [Hạn chế và hướng phát triển](#chương-12-hạn-chế-và-hướng-phát-triển)
13. [Phân công công việc](#chương-13-phân-công-công-việc)
14. [Kết luận](#chương-14-kết-luận)
- [Tài liệu tham khảo](#tài-liệu-tham-khảo) · [Phụ lục](#phụ-lục)

---

## Chương 1. Giới thiệu đề tài

### 1.1. Bối cảnh và lý do chọn đề tài

Ký túc xá của một trường đại học thường phục vụ hàng nghìn sinh viên với hàng trăm phòng ở nhiều tòa nhà. Việc quản lý bằng sổ sách hoặc bảng tính rời rạc gây ra nhiều vấn đề:

- Khó biết chính xác phòng nào còn chỗ, dễ xếp quá sức chứa.
- Tính tiền điện nước thủ công, sai sót khi sinh viên chuyển phòng giữa tháng.
- Hợp đồng hết hạn không được theo dõi, công nợ bị bỏ sót.
- Sinh viên phải đến văn phòng để đăng ký, nộp tiền, báo hỏng thiết bị.
- Không có cơ chế kiểm soát khi nhân viên thực hiện các thao tác nhạy cảm (hủy hóa đơn, chấm dứt hợp đồng).

Đề tài xây dựng một **hệ thống web quản lý ký túc xá tập trung**, số hóa toàn bộ quy trình từ đăng ký ở, xếp phòng, lập hợp đồng, thu phí đến xử lý sự cố, đồng thời đảm bảo **tính nhất quán dữ liệu** khi nhiều người dùng thao tác cùng lúc.

### 1.2. Mục tiêu hệ thống

- Quản lý tập trung thông tin sinh viên, phòng ở, hợp đồng, hóa đơn, thanh toán, thiết bị, vi phạm, sự cố.
- Cho phép sinh viên tự phục vụ: đăng ký ở, xem hợp đồng, trả tiền bằng mã VietQR, báo sự cố, nộp minh chứng diện ưu tiên.
- Phân quyền rõ ràng theo vai trò và theo tòa nhà phụ trách.
- Đảm bảo dữ liệu đúng khi nhiều người thao tác đồng thời (không xếp quá sức chứa, không lập trùng hóa đơn).
- Chịu tải tối thiểu **2.000 người dùng đồng thời** mà không lỗi.

### 1.3. Phạm vi và đối tượng sử dụng

| Vai trò | Mô tả |
|---|---|
| **Sinh viên** (`STUDENT`) | Người ở ký túc xá hoặc có nhu cầu đăng ký ở |
| **Nhân viên** (`STAFF`) | Ban quản lý, thực hiện nghiệp vụ hằng ngày trong các tòa được giao |
| **Quản trị viên** (`ADMIN`) | Giám sát toàn hệ thống, duyệt đề xuất, quản lý tài khoản, cấu hình giá |

### 1.4. Kết quả đạt được

| Hạng mục | Số lượng |
|---|---|
| Bảng cơ sở dữ liệu | **19** bảng, đều có khóa chính, khóa ngoại, ràng buộc CHECK/UNIQUE |
| Mã nguồn backend | 116 file Java, ~130 API REST |
| Giao diện | 19 trang HTML, ~4.200 dòng JavaScript |
| Kiểm thử tự động | 10 lớp test, **65 ca kiểm thử** (gồm kiểm thử đồng thời) |
| Dữ liệu mẫu | 6 tòa, 432 phòng (2.232 chỗ), 200+ sinh viên, 18 nhân viên, nghiệp vụ 3 tháng |
| Chịu tải đã đo | 2.000 người dùng × 5 trang song song: **10.000 request, 0 lỗi** |

---

## Chương 2. Khảo sát và phân tích yêu cầu

### 2.1. Yêu cầu chức năng

Đặc tả yêu cầu ban đầu nằm ở [docs/README.md](docs/README.md). Tóm tắt các nhóm chức năng:

| Mã | Nhóm chức năng | Nội dung chính |
|---|---|---|
| F1 | Tài khoản | Đăng nhập, đăng xuất, đăng ký, đổi/quên mật khẩu, phân quyền |
| F2 | Sinh viên | Thêm, sửa, ngừng, tìm kiếm hồ sơ; diện ưu tiên |
| F3 | Phòng | Thêm, sửa, xóa phòng; sức chứa, trạng thái; bảng giá loại phòng |
| F4 | Đăng ký & phân phòng | Đăng ký ở, xét duyệt theo ưu tiên, xếp/chuyển/trả phòng |
| F5 | Hợp đồng | Lập, ký, gia hạn, kết thúc, hủy; tự động hết hạn |
| F6 | Thu phí | Ghi điện nước, lập hóa đơn, thu tiền mặt/chuyển khoản, VietQR, phí khác |
| F7 | Sự cố | Sinh viên báo, nhân viên tiếp nhận và xử lý |
| F8 | Thiết bị, vi phạm | Quản lý tài sản phòng, ghi nhận vi phạm nội quy |
| F9 | Đề xuất – duyệt | Thao tác nhạy cảm của nhân viên phải được quản trị viên duyệt |
| F10 | Thông báo | Thông báo theo sự kiện tới đúng người liên quan |
| F11 | Báo cáo | Sinh viên, sử dụng phòng, phòng trống, doanh thu và công nợ |

### 2.2. Yêu cầu phi chức năng

| Yêu cầu | Cách đáp ứng |
|---|---|
| **Hiệu năng** | Phân trang, tải dần, bộ đệm, nén gzip; đo được ~600 req/s ([Chương 8](#chương-8-hiệu-năng-và-khả-năng-chịu-tải)) |
| **Bảo mật** | BCrypt, phân quyền 5 lớp, chống dò mật khẩu, kiểm tra file tải lên ([Chương 7](#chương-7-bảo-mật)) |
| **Tính chính xác** | Ràng buộc CSDL + giao dịch + khóa bi quan ([4.9](#49-giao-dịch-và-xử-lý-đồng-thời)) |
| **Dễ sử dụng** | Giao diện Bootstrap, menu theo vai trò, thông báo mở thẳng đúng mục |
| **Tin cậy** | Lịch sử thay đổi hợp đồng/sự cố; thao tác lỗi được hoàn tác toàn bộ |
| **Bảo trì** | Mã nguồn chia theo chức năng; mỗi quy tắc nghiệp vụ chỉ nằm ở một nơi |

### 2.3. Tác nhân và use case tổng quát

```mermaid
flowchart LR
    SV(["Sinh viên"])
    NV(["Nhân viên"])
    QT(["Quản trị viên"])
    JOB(["Bộ lập lịch"])

    subgraph HT["Hệ thống quản lý ký túc xá"]
        UC1["Đăng ký tài khoản / quên mật khẩu"]
        UC2["Đăng ký ở, nộp minh chứng ưu tiên"]
        UC3["Xem phòng, hợp đồng, hóa đơn"]
        UC4["Thanh toán VietQR"]
        UC5["Báo sự cố, xin gia hạn/chấm dứt HĐ"]
        UC6["Quản lý sinh viên, phòng, thiết bị, vi phạm"]
        UC7["Duyệt đăng ký, xếp/chuyển/trả phòng"]
        UC8["Lập hợp đồng, ghi điện nước, lập hóa đơn, thu tiền"]
        UC9["Xử lý sự cố, xác nhận diện ưu tiên"]
        UC10["Gửi đề xuất thao tác nhạy cảm"]
        UC11["Duyệt đề xuất"]
        UC12["Quản lý tài khoản, nhân viên, bảng giá"]
        UC13["Báo cáo thống kê, tài chính"]
        UC14["Tự chuyển hợp đồng hết hạn"]
    end

    SV --- UC1 & UC2 & UC3 & UC4 & UC5
    NV --- UC6 & UC7 & UC8 & UC9 & UC10 & UC13
    QT --- UC11 & UC12 & UC13
    JOB --- UC14
```

### 2.4. Phân quyền theo vai trò

Nguyên tắc: **người làm khác người duyệt**. Nhân viên thao tác, quản trị viên giám sát và duyệt.

| Vai trò | Phạm vi dữ liệu | Quyền chính |
|---|---|---|
| **Sinh viên** | Chỉ dữ liệu của mình | Hồ sơ cá nhân, đăng ký ở, xem phòng/thiết bị phòng mình, xin gia hạn/chấm dứt HĐ, trả tiền VietQR, tra cứu vi phạm, báo sự cố, nộp minh chứng ưu tiên |
| **Nhân viên** | Chỉ **các tòa được giao** (chưa giao tòa nào = tất cả) | Toàn bộ nghiệp vụ hằng ngày. Thao tác khó đảo ngược phải **gửi đề xuất** |
| **Quản trị viên** | Toàn hệ thống | **Chỉ xem** nghiệp vụ; duyệt đề xuất, giao việc sự cố, quản lý nhân viên/tài khoản, bảng giá, mức giảm ưu tiên, báo cáo tài chính, điều chỉnh sai sót |

Bảng quyền chi tiết từng thao tác: [docs/PHAN-QUYEN.md](docs/PHAN-QUYEN.md).

---

## Chương 3. Kiến trúc và công nghệ

### 3.1. Kiến trúc tổng thể

Hệ thống theo mô hình **Client – Server 3 lớp**, giao tiếp qua **REST API (JSON)**. Backend Spring Boot vừa cung cấp API vừa phục vụ luôn các file giao diện tĩnh, nên chỉ cần chạy **một tiến trình** cùng MySQL.

```mermaid
flowchart LR
    subgraph Browser["Trình duyệt"]
        P["pages/*.js<br/>(mỗi trang 1 file)"]
        H["http.js<br/>(fetch, cookie, X-Account-Id)"]
        U["ui.js<br/>(PagedList, InfiniteList, debounce)"]
        PERM["permissions.js<br/>(ẩn/hiện menu, nút)"]
    end
    subgraph Backend["Spring Boot :8080"]
        F["Security Filter Chain<br/>SecurityConfig, AdminSupervisionGuard"]
        C["Controller<br/>(@PreAuthorize, @Valid)"]
        S["Service<br/>(@Transactional, quy tắc nghiệp vụ, StaffScope)"]
        R["Repository<br/>(Spring Data JPA)"]
        JOB["ContractStatusJob<br/>(@Scheduled 00:05)"]
        FS["ProofStorage"]
    end
    DB[("MySQL<br/>dormitory_db<br/>19 bảng")]
    UP[("Thư mục uploads/<br/>file minh chứng")]
    QR["img.vietqr.io"]
    P --> H -->|"REST/JSON + cookie JSESSIONID"| F --> C --> S --> R -->|"HikariCP (30 kết nối)"| DB
    JOB --> S
    S --> FS --> UP
    Browser -.->|"ảnh mã QR"| QR
```

### 3.2. Công nghệ sử dụng

| Thành phần | Công nghệ | Lý do lựa chọn |
|---|---|---|
| Giao diện | HTML5, Bootstrap 5, Bootstrap Icons, JavaScript thuần | Nhẹ, không cần build, dễ học; Bootstrap cho giao diện responsive |
| Máy chủ | Java 17, Spring Boot 3.3.5, Tomcat nhúng | Hệ sinh thái mạnh, cấu hình tự động, chạy bằng một lệnh |
| Bảo mật | Spring Security 6 | Session, BCrypt, phân quyền theo URL và theo phương thức |
| ORM | Spring Data JPA, Hibernate 6 | Ánh xạ bảng ↔ đối tượng, JPQL, khóa bi quan `@Lock` |
| Kiểm tra dữ liệu vào | Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Size`) | Kiểm tra ngay ở tầng controller |
| Pool kết nối | HikariCP | Pool nhanh nhất cho JDBC, mặc định của Spring Boot |
| CSDL | MySQL 8 / MariaDB 10.4+ | Phổ biến, hỗ trợ InnoDB (giao dịch, khóa dòng, khóa ngoại) |
| CSDL kiểm thử | H2 (chế độ `MODE=MySQL`) | Chạy test không cần cài MySQL |
| Giảm mã lặp | Lombok | `@Getter`, `@Setter`, `@RequiredArgsConstructor` |
| Kiểm thử | JUnit 5, Spring Boot Test, MockMvc, Spring Security Test | Kiểm thử tích hợp toàn luồng |
| Đo tải | Node.js script (`tools/load-test.mjs`) | Mô phỏng hàng nghìn người dùng đồng thời |
| Build | Maven Wrapper (`mvnw`) | Không cần cài Maven |
| Thanh toán | VietQR (`img.vietqr.io`) | Mã QR chuẩn Napas, quét được bằng mọi app ngân hàng |
| Quản lý mã nguồn | Git, GitHub (Pull Request theo nhánh chức năng) | Làm việc nhóm |

### 3.3. Cấu trúc thư mục dự án

```
dormitory-management-system/
├── backend/                 Spring Boot (xem backend/README.md)
│   ├── src/main/java/vn/edu/ktx/dms/   Mã nguồn theo chức năng
│   ├── src/main/resources/application.yml
│   └── src/test/java/      10 lớp kiểm thử
├── frontend/                19 trang HTML
│   └── assets/
│       ├── css/style.css
│       └── js/              http.js, ui.js, layout.js, permissions.js, pickers.js,
│                            priority.js, fee-targets.js, contract-requests.js, pages/*.js
├── database/                (xem database/README.md)
│   ├── schema.sql           Tạo 19 bảng
│   ├── data.sql             Dữ liệu khởi tạo
│   ├── mock/                Dữ liệu mẫu quy mô lớn
│   └── migrations/          Nâng cấp CSDL đã có
├── docs/                    Đặc tả yêu cầu, phân quyền, chịu tải
├── tools/load-test.mjs      Công cụ đo tải
└── uploads/                 File minh chứng (tự tạo khi chạy, không đưa lên Git)
```

### 3.4. Cấu trúc backend

Mã nguồn tổ chức **theo chức năng** (package by feature). Mỗi gói gồm Controller (nhận request), DTO (dữ liệu vào/ra), Service (quy tắc nghiệp vụ):

| Gói | Trách nhiệm |
|---|---|
| `auth` | Đăng nhập, đăng ký, quên mật khẩu, tài khoản, nhân viên |
| `student` | Hồ sơ sinh viên, tự cập nhật hồ sơ |
| `room` | Phòng, tính lại trạng thái phòng (`RoomOccupancyService`) |
| `registration` | Đăng ký ở, xếp / chuyển / trả phòng |
| `contract` | Hợp đồng, yêu cầu của sinh viên, job tự hết hạn |
| `billing` | Chỉ số điện nước, hóa đơn, thanh toán, VietQR |
| `priority` | Diện ưu tiên: minh chứng, mức giảm, lưu file |
| `maintenance` | Sự cố / sửa chữa |
| `equipment`, `violation` | Thiết bị, vi phạm |
| `approval` | Đề xuất – duyệt, hộp việc cần xử lý của nhân viên |
| `notification` | Thông báo |
| `dashboard`, `report`, `lookup` | Tổng quan, báo cáo, tra cứu |
| `config` | Bảng giá loại phòng, đồng hồ hệ thống |
| `security` | Cấu hình bảo mật, phạm vi tòa, chống dò mật khẩu, thu hồi phiên |
| `domain`, `repository` | Entity JPA, Enum, Repository |
| `common` | `PageResult`, `BusinessException`, xử lý lỗi tập trung |

Luồng xử lý một request:

```mermaid
sequenceDiagram
    participant B as Trình duyệt
    participant SF as Security Filter
    participant C as Controller
    participant S as Service
    participant R as Repository
    participant DB as MySQL
    B->>SF: POST /api/assignments (cookie, JSON)
    SF->>SF: Kiểm tra phiên, vai trò theo URL,<br/>chặn ghi của ADMIN, khớp X-Account-Id
    SF->>C: chuyển tiếp
    C->>C: @PreAuthorize, @Valid
    C->>S: assign(request)
    S->>R: findByIdForUpdate (khóa dòng)
    R->>DB: SELECT ... FOR UPDATE
    S->>S: Kiểm tra quy tắc nghiệp vụ, phạm vi tòa
    S->>R: save
    R->>DB: INSERT / UPDATE (COMMIT)
    S-->>C: DTO
    C-->>B: 200 JSON
    Note over S,B: Lỗi nghiệp vụ → BusinessException →<br/>GlobalExceptionHandler → {status, message}
```

### 3.5. Cấu trúc frontend

| File | Vai trò |
|---|---|
| `http.js` | Bọc `fetch`: gửi cookie, header `X-Account-Id`, xử lý 401 (chuyển về đăng nhập) |
| `layout.js` | Vẽ menu bên và thanh trên theo quyền, chuông thông báo |
| `permissions.js` | **Bảng phân quyền duy nhất** phía giao diện, hàm `can(...)` để ẩn/hiện nút |
| `ui.js` | Thành phần dùng chung: `PagedList`, `InfiniteList`, `debounce`, modal, toast, skeleton |
| `pickers.js` | Ô tìm và chọn sinh viên/phòng gợi ý từ máy chủ |
| `pages/*.js` | Logic riêng của từng trang |

---

## Chương 4. Thiết kế cơ sở dữ liệu

### 4.1. Phân tích thực thể

| Nhóm | Thực thể | Bảng |
|---|---|---|
| Người dùng | Tài khoản, Sinh viên, Phân tòa nhân viên | `accounts`, `students`, `staff_buildings` |
| Cơ sở vật chất | Phòng, Giá loại phòng, Thiết bị | `rooms`, `room_type_prices`, `equipment` |
| Cư trú | Đăng ký ở, Lượt cư trú | `room_registrations`, `room_assignments` |
| Hợp đồng | Hợp đồng, Lịch sử HĐ, Yêu cầu HĐ | `contracts`, `contract_history`, `contract_requests` |
| Tài chính | Chỉ số điện nước, Hóa đơn, Dòng hóa đơn, Thanh toán | `utility_readings`, `invoices`, `invoice_items`, `payments` |
| Ưu tiên | Minh chứng ưu tiên, Mức giảm theo diện | `priority_requests`, `priority_discounts` |
| Vận hành | Sự cố, Lịch sử sự cố, Vi phạm | `maintenance_requests`, `maintenance_request_history`, `violations` |
| Hệ thống | Đề xuất duyệt, Thông báo | `approval_requests`, `notifications` |

### 4.2. Sơ đồ thực thể – liên kết (ERD)

```mermaid
erDiagram
    accounts ||--o| students : "liên kết"
    accounts ||--o{ staff_buildings : "phụ trách tòa"
    accounts ||--o{ notifications : "nhận"
    accounts ||--o{ approval_requests : "gửi / duyệt"
    students ||--o{ room_registrations : "đăng ký"
    rooms ||--o{ room_registrations : "phòng mong muốn"
    students ||--o{ room_assignments : "cư trú"
    rooms ||--o{ room_assignments : "chứa"
    room_registrations |o--o{ room_assignments : "sinh ra"
    contracts |o--o{ room_assignments : "gắn với"
    students ||--o{ contracts : "ký"
    contracts ||--o{ contract_history : "lịch sử"
    contracts ||--o{ contract_requests : "yêu cầu"
    approval_requests |o--o{ contract_requests : "chuyển thành"
    students ||--o{ invoices : "phải trả"
    contracts ||--o{ invoices : "lập theo"
    invoices ||--|{ invoice_items : "gồm"
    invoices ||--o{ payments : "được trả"
    rooms ||--o{ utility_readings : "chỉ số"
    students ||--o{ maintenance_requests : "báo"
    rooms ||--o{ maintenance_requests : "tại"
    maintenance_requests ||--o{ maintenance_request_history : "lịch sử"
    students ||--o{ violations : "vi phạm"
    rooms |o--o{ equipment : "trang bị"
    students ||--o{ priority_requests : "nộp minh chứng"
```

Hai bảng tra cứu độc lập: `room_type_prices` (khóa là `room_type`, tra theo `rooms.room_type`) và `priority_discounts` (khóa là `priority_group`, tra theo `students.priority_group`).

### 4.3. Lược đồ quan hệ

Ký hiệu: <u>gạch chân</u> = khóa chính, *in nghiêng* = khóa ngoại.

```
accounts(account_id, username, password_hash, full_name, role, status, created_at, last_login_at, phone_number, position)
students(student_id, student_code, full_name, date_of_birth, gender, phone_number, email, class_name, faculty,
         address, hometown, ethnicity, id_number, priority_group, status, *account_id*, created_at, updated_at)
staff_buildings(*account_id*, building)                                  -- PK ghép
rooms(room_id, room_code, room_name, building, room_type, floor_number, capacity, status, description, created_at, updated_at)
room_type_prices(room_type, monthly_price, description, updated_at)
room_registrations(registration_id, *student_id*, *preferred_room_id*, status, registered_at, *reviewed_by*, reviewed_at, rejection_reason)
contracts(contract_id, contract_code, *student_id*, start_date, end_date, signed_at, monthly_fee, status,
          terminated_at, terminated_reason, *created_by*, created_at, updated_at)
contract_history(history_id, *contract_id*, action, old_value, new_value, note, *changed_by*, created_at)
room_assignments(assignment_id, *contract_id*, *student_id*, *room_id*, *registration_id*, *assigned_by*,
                 start_date, end_date, status, reason, created_at)
utility_readings(reading_id, *room_id*, utility_type, billing_period, previous_index, current_index, unit_price, *recorded_by*, created_at)
invoices(invoice_id, invoice_code, *student_id*, *contract_id*, billing_period, total_amount, due_date, status,
         *created_by*, created_at, updated_at, transfer_claimed_at)
invoice_items(item_id, *invoice_id*, fee_type, description, quantity, unit_price, amount)
payments(payment_id, *invoice_id*, amount, payment_method, paid_at, *recorded_by*, transaction_code, created_at)
maintenance_requests(request_id, request_code, *student_id*, *room_id*, title, category, description, image_url, priority,
                     status, *assigned_to*, resolution_note, rejection_reason, resolved_at, created_at, updated_at)
maintenance_request_history(history_id, *request_id*, *updated_by*, old_status, new_status, note, created_at)
approval_requests(approval_id, action_type, target_id, target_label, payload, reason, status, *requested_by*, *reviewed_by*,
                  review_note, created_at, reviewed_at)
notifications(notification_id, *account_id*, type, title, message, link, is_read, created_at)
contract_requests(request_id, *contract_id*, request_type, requested_date, reason, status, *requested_by*, *handled_by*,
                  handle_note, *approval_id*, created_at, handled_at)
violations(violation_id, violation_code, *student_id*, violation_date, rule_violated, description, penalty, status,
           *recorded_by*, *resolved_by*, resolution_note, resolved_at, created_at)
equipment(equipment_id, equipment_code, name, *room_id*, quantity, unit_value, status, note, created_at, updated_at)
priority_requests(request_id, *student_id*, priority_group, note, file_name, stored_name, content_type, file_size, status,
                  *handled_by*, handle_note, created_at, handled_at)
priority_discounts(priority_group, discount_percent, updated_at)
```

### 4.4. Từ điển dữ liệu

Toàn bộ định nghĩa nằm trong [database/schema.sql](database/schema.sql). Dưới đây là chi tiết từng bảng.

<details open>
<summary><b>accounts</b>: tài khoản đăng nhập</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| account_id | BIGINT | PK, AUTO_INCREMENT | Mã tài khoản |
| username | VARCHAR(50) | NOT NULL, UNIQUE | Tên đăng nhập |
| password_hash | VARCHAR(255) | NOT NULL | Bản băm BCrypt của mật khẩu |
| full_name | VARCHAR(100) | NOT NULL | Họ tên hiển thị |
| role | VARCHAR(20) | NOT NULL, CHECK ∈ {STUDENT, STAFF, ADMIN} | Vai trò |
| status | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE', CHECK ∈ {ACTIVE, LOCKED} | Trạng thái |
| created_at | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Ngày tạo |
| last_login_at | DATETIME | NULL | Lần đăng nhập gần nhất |
| phone_number | VARCHAR(20) | NULL | Số điện thoại (nhân viên) |
| position | VARCHAR(100) | NULL | Chức vụ (nhân viên) |
</details>

<details>
<summary><b>students</b>: hồ sơ sinh viên</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| student_id | BIGINT | PK | Mã nội bộ |
| student_code | VARCHAR(20) | NOT NULL, UNIQUE | Mã sinh viên |
| full_name | VARCHAR(100) | NOT NULL | Họ tên |
| date_of_birth | DATE | NULL | Ngày sinh (dùng xác minh khi tự đăng ký) |
| gender, phone_number, email | VARCHAR | NULL | Thông tin liên hệ |
| class_name, faculty | VARCHAR | NULL | Lớp, khoa |
| address, hometown, ethnicity, id_number | VARCHAR | NULL | Địa chỉ, quê quán, dân tộc, CCCD |
| priority_group | VARCHAR(30) | NULL | Diện ưu tiên (enum `PriorityGroup`, 7 diện) |
| status | VARCHAR(20) | NOT NULL, CHECK ∈ {ACTIVE, INACTIVE} | Trạng thái hồ sơ |
| account_id | BIGINT | FK → accounts, UNIQUE, NULL | Tài khoản liên kết (1–1) |
| created_at, updated_at | DATETIME | NOT NULL | Thời điểm tạo / sửa |
</details>

<details>
<summary><b>staff_buildings</b>: tòa nhân viên phụ trách</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| account_id | BIGINT | PK (ghép), FK → accounts | Nhân viên |
| building | VARCHAR(20) | PK (ghép) | Mã tòa (A, B, …). Nhân viên không có dòng nào = phụ trách tất cả |
</details>

<details>
<summary><b>rooms</b>: phòng ở</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| room_id | BIGINT | PK | Mã nội bộ |
| room_code | VARCHAR(20) | NOT NULL, UNIQUE | Mã phòng (A101…) |
| room_name | VARCHAR(100) | NULL | Tên phòng |
| building | VARCHAR(20) | NOT NULL | Tòa |
| room_type | VARCHAR(50) | NULL | Loại phòng, tra giá ở `room_type_prices` |
| floor_number | INT | NULL | Tầng |
| capacity | INT | NOT NULL, CHECK > 0 | Sức chứa |
| status | VARCHAR(20) | NOT NULL, CHECK ∈ {EMPTY, OCCUPIED, MAINTENANCE, INACTIVE} | Trạng thái |
| description | VARCHAR(1000) | NULL | Mô tả |
| created_at, updated_at | DATETIME | NOT NULL | |
</details>

<details>
<summary><b>room_type_prices</b>: giá thuê theo loại phòng</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| room_type | VARCHAR(50) | PK | Loại phòng |
| monthly_price | DECIMAL(15,2) | NOT NULL, CHECK ≥ 0 | Giá/tháng |
| description | VARCHAR(255) | NULL | |
| updated_at | DATETIME | NOT NULL | |
</details>

<details>
<summary><b>room_registrations</b>: đơn đăng ký ở</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| registration_id | BIGINT | PK | |
| student_id | BIGINT | NOT NULL, FK → students | Người đăng ký |
| preferred_room_id | BIGINT | NULL, FK → rooms | Phòng mong muốn |
| status | VARCHAR(20) | CHECK ∈ {PENDING, APPROVED, REJECTED, CANCELLED} | |
| registered_at | DATETIME | NOT NULL | Thời điểm gửi (để xét theo thứ tự) |
| reviewed_by | BIGINT | NULL, FK → accounts | Người duyệt |
| reviewed_at | DATETIME | NULL | |
| rejection_reason | VARCHAR(500) | NULL | Lý do từ chối |
</details>

<details>
<summary><b>contracts</b>: hợp đồng ở</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| contract_id | BIGINT | PK | |
| contract_code | VARCHAR(30) | NOT NULL, UNIQUE | Mã hợp đồng |
| student_id | BIGINT | NOT NULL, FK → students | |
| start_date, end_date | DATE | NOT NULL, CHECK end_date ≥ start_date | Thời hạn |
| signed_at | DATETIME | NULL | Thời điểm ký |
| monthly_fee | DECIMAL(15,2) | NOT NULL, CHECK ≥ 0 | Tiền phòng/tháng |
| status | VARCHAR(20) | CHECK ∈ {DRAFT, ACTIVE, EXPIRED, TERMINATED, CANCELLED} | |
| terminated_at, terminated_reason | DATETIME, VARCHAR(500) | NULL | Kết thúc trước hạn |
| created_by | BIGINT | NOT NULL, FK → accounts | Người lập |
| created_at, updated_at | DATETIME | NOT NULL | |

Chỉ mục: `idx_contracts_student_status (student_id, status)`, `idx_contracts_end_date (end_date)`.
</details>

<details>
<summary><b>contract_history</b>: lịch sử thay đổi hợp đồng</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| history_id | BIGINT | PK | |
| contract_id | BIGINT | NOT NULL, FK → contracts | |
| action | VARCHAR(20) | CHECK ∈ {CREATE, UPDATE, SIGN, ACTIVATE, EXTEND, TERMINATE, CANCEL, EXPIRE} | Hành động |
| old_value, new_value, note | VARCHAR(500) | NULL | Giá trị trước / sau |
| changed_by | BIGINT | NULL, FK → accounts | NULL = hệ thống (job) |
| created_at | DATETIME | NOT NULL | |
</details>

<details>
<summary><b>room_assignments</b>: lượt cư trú</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| assignment_id | BIGINT | PK | |
| contract_id | BIGINT | NULL, FK → contracts | Hợp đồng gắn với lượt ở |
| student_id | BIGINT | NOT NULL, FK → students | |
| room_id | BIGINT | NOT NULL, FK → rooms | |
| registration_id | BIGINT | NULL, FK → room_registrations | Đơn đăng ký sinh ra lượt ở |
| assigned_by | BIGINT | NULL, FK → accounts | |
| start_date | DATE | NOT NULL | Ngày bắt đầu ở |
| end_date | DATE | NULL | Ngày rời phòng (NULL = đang ở) |
| status | VARCHAR(20) | CHECK ∈ {ACTIVE, ENDED} | |
| reason | VARCHAR(500) | NULL | Lý do xếp / chuyển |
| created_at | DATETIME | NOT NULL | |

Chỉ mục: `(student_id, status)`, `(room_id, status)`.
</details>

<details>
<summary><b>utility_readings</b>: chỉ số điện nước</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| reading_id | BIGINT | PK | |
| room_id | BIGINT | NOT NULL, FK → rooms | |
| utility_type | VARCHAR(20) | CHECK ∈ {ELECTRICITY, WATER} | |
| billing_period | VARCHAR(7) | NOT NULL | Kỳ `YYYY-MM` |
| previous_index, current_index | DECIMAL(12,2) | CHECK current ≥ previous ≥ 0 | Chỉ số cũ / mới |
| unit_price | DECIMAL(15,2) | CHECK ≥ 0 | Đơn giá |
| recorded_by | BIGINT | NOT NULL, FK → accounts | |
| created_at | DATETIME | NOT NULL | |

**UNIQUE (room_id, utility_type, billing_period)**: mỗi phòng chỉ có một chỉ số điện và một chỉ số nước mỗi kỳ.
</details>

<details>
<summary><b>invoices</b>: hóa đơn</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| invoice_id | BIGINT | PK | |
| invoice_code | VARCHAR(30) | NOT NULL, UNIQUE | Mã hóa đơn (dùng làm nội dung chuyển khoản) |
| student_id | BIGINT | NOT NULL, FK → students | |
| contract_id | BIGINT | NOT NULL, FK → contracts | |
| billing_period | VARCHAR(7) | NOT NULL | Kỳ |
| total_amount | DECIMAL(15,2) | CHECK ≥ 0 | Tổng tiền (= tổng các dòng) |
| due_date | DATE | NOT NULL | Hạn thanh toán |
| status | VARCHAR(20) | CHECK ∈ {UNPAID, PARTIALLY_PAID, PAID, CANCELLED} | |
| created_by | BIGINT | NOT NULL, FK → accounts | |
| transfer_claimed_at | DATETIME | NULL | Lúc sinh viên báo đã chuyển khoản (chờ xác nhận) |
| created_at, updated_at | DATETIME | NOT NULL | |

Chỉ mục: `(contract_id, billing_period)`, `(student_id)`, `(status, due_date)`.
</details>

<details>
<summary><b>invoice_items</b>: dòng chi tiết hóa đơn</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| item_id | BIGINT | PK | |
| invoice_id | BIGINT | NOT NULL, FK → invoices | |
| fee_type | VARCHAR(20) | CHECK ∈ {ROOM, ELECTRICITY, WATER, OTHER} | Loại phí |
| description | VARCHAR(255) | NOT NULL | Diễn giải (số ngày, cách chia, mức giảm) |
| quantity | DECIMAL(12,2) | CHECK ≥ 0 | Số lượng (tỷ lệ tháng, kWh, m³) |
| unit_price | DECIMAL(15,2) | CHECK ≥ 0 | Đơn giá |
| amount | DECIMAL(15,2) | CHECK ≥ 0 | Thành tiền |
</details>

<details>
<summary><b>payments</b>: lần thanh toán</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| payment_id | BIGINT | PK | |
| invoice_id | BIGINT | NOT NULL, FK → invoices | |
| amount | DECIMAL(15,2) | CHECK > 0 | Số tiền |
| payment_method | VARCHAR(20) | CHECK ∈ {CASH, BANK_TRANSFER} | |
| paid_at | DATETIME | NOT NULL | Thời điểm trả |
| recorded_by | BIGINT | NOT NULL, FK → accounts | |
| transaction_code | VARCHAR(100) | UNIQUE, NULL | Mã giao dịch ngân hàng (chống ghi trùng) |
| created_at | DATETIME | NOT NULL | |

Chỉ mục: `idx_payments_paid_at (paid_at)` cho báo cáo doanh thu.
</details>

<details>
<summary><b>maintenance_requests</b> và <b>maintenance_request_history</b>: sự cố</summary>

| Cột (maintenance_requests) | Kiểu | Ràng buộc |
|---|---|---|
| request_id | BIGINT | PK |
| request_code | VARCHAR(30) | UNIQUE |
| student_id / room_id | BIGINT | FK → students / rooms |
| title, description | VARCHAR(200), VARCHAR(2000) | NOT NULL |
| category | VARCHAR(20) | CHECK ∈ {ELECTRICAL, PLUMBING, EQUIPMENT, FACILITY, OTHER} |
| priority | VARCHAR(10) | CHECK NULL hoặc ∈ {LOW, MEDIUM, HIGH} |
| status | VARCHAR(20) | CHECK ∈ {PENDING, IN_PROGRESS, RESOLVED, REJECTED, CANCELLED} |
| assigned_to | BIGINT | FK → accounts |
| image_url, resolution_note, rejection_reason, resolved_at | | NULL |

`maintenance_request_history(history_id PK, request_id FK, updated_by FK, old_status, new_status, note, created_at)` ghi mọi lần đổi trạng thái. Chỉ mục `(status, created_at)`.
</details>

<details>
<summary><b>approval_requests</b>: đề xuất chờ duyệt</summary>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| approval_id | BIGINT | PK | |
| action_type | VARCHAR(30) | CHECK ∈ {CONTRACT_TERMINATE, CONTRACT_CANCEL, INVOICE_CANCEL, PASSWORD_RESET} | Loại thao tác |
| target_id | BIGINT | NOT NULL | Id đối tượng (hợp đồng, hóa đơn, tài khoản) |
| target_label | VARCHAR(100) | NOT NULL | Nhãn hiển thị |
| payload | VARCHAR(2000) | NULL | Tham số (ví dụ ngày kết thúc) |
| reason | VARCHAR(1000) | NOT NULL | Lý do |
| status | VARCHAR(20) | CHECK ∈ {PENDING, APPROVED, REJECTED, FAILED} | |
| requested_by / reviewed_by | BIGINT | FK → accounts | Người gửi / người duyệt |
| review_note, created_at, reviewed_at | | | |
</details>

<details>
<summary><b>notifications</b>, <b>contract_requests</b>, <b>violations</b>, <b>equipment</b></summary>

**notifications**: `notification_id` PK, `account_id` FK, `type`, `title`, `message`, `link` (trang mở khi bấm), `is_read` BOOLEAN, `created_at`. Chỉ mục `(account_id, is_read, created_at)`.

**contract_requests**: `request_id` PK, `contract_id` FK, `request_type` CHECK ∈ {EXTEND, TERMINATE}, `requested_date`, `reason`, `status` CHECK ∈ {PENDING, FORWARDED, APPROVED, REJECTED, WITHDRAWN}, `requested_by` / `handled_by` FK → accounts, `approval_id` FK → approval_requests. Chỉ mục `(contract_id, status)`.

**violations**: `violation_id` PK, `violation_code` UNIQUE, `student_id` FK, `violation_date`, `rule_violated`, `description`, `penalty`, `status` CHECK ∈ {PENDING, RESOLVED}, `recorded_by` / `resolved_by` FK. Chỉ mục `(student_id, violation_date)`.

**equipment**: `equipment_id` PK, `equipment_code` UNIQUE, `name`, `room_id` FK NULL (NULL = trong kho), `quantity` / `unit_value` CHECK ≥ 0, `status` CHECK ∈ {GOOD, BROKEN, REPAIRING, LIQUIDATED}. Chỉ mục `(room_id)`.
</details>

<details>
<summary><b>priority_requests</b> và <b>priority_discounts</b>: diện ưu tiên</summary>

| Cột (priority_requests) | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| request_id | BIGINT | PK | |
| student_id | BIGINT | FK → students | |
| priority_group | VARCHAR(30) | NOT NULL | Diện xin xác nhận |
| note | VARCHAR(500) | NULL | |
| file_name | VARCHAR(150) | NOT NULL | Tên file gốc |
| stored_name | VARCHAR(50) | NOT NULL, UNIQUE | Tên file ngẫu nhiên trên đĩa |
| content_type, file_size | VARCHAR(50), BIGINT | NOT NULL | Loại và kích thước file |
| status | VARCHAR(20) | CHECK ∈ {PENDING, APPROVED, REJECTED} | |
| handled_by, handle_note, handled_at | | NULL | Người xác nhận |

| Cột (priority_discounts) | Kiểu | Ràng buộc |
|---|---|---|
| priority_group | VARCHAR(30) | PK |
| discount_percent | INT | CHECK 0–100 |
| updated_at | DATETIME | |

Mức giảm mặc định: Chính sách 50%, Con người có công 50%, Mồ côi 50%, Vùng khó khăn 30%, Dân tộc thiểu số 30%, Hộ nghèo 30%, Đội xung kích 10%.
</details>

### 4.5. Chuẩn hóa

Lược đồ đạt **dạng chuẩn 3 (3NF)**:

- **1NF:** mọi thuộc tính đều nguyên tố. Danh sách tòa phụ trách của nhân viên được tách thành bảng `staff_buildings` thay vì lưu chuỗi "A,B,C"; các dòng phí của hóa đơn tách thành `invoice_items`.
- **2NF:** các bảng có khóa chính đơn (surrogate key) nên không có phụ thuộc bộ phận. Bảng duy nhất có khóa ghép là `staff_buildings (account_id, building)`, và bảng này không có thuộc tính không khóa nào.
- **3NF:** không có phụ thuộc bắc cầu. Ví dụ giá thuê không lưu trong `rooms` mà tách ra `room_type_prices` (vì `room_type → monthly_price`); mức giảm tách ra `priority_discounts` (vì `priority_group → discount_percent`).

**Phi chuẩn hóa có chủ đích** (đánh đổi để truy vấn nhanh, được đồng bộ trong cùng giao dịch):

| Thuộc tính | Có thể tính từ | Lý do lưu | Cách giữ đồng bộ |
|---|---|---|---|
| `invoices.total_amount` | `SUM(invoice_items.amount)` | Lọc/sắp xếp hóa đơn theo số tiền không cần JOIN | `Invoice.addItem/removeItem` cập nhật tổng ngay |
| `rooms.status` (EMPTY/OCCUPIED) | Đếm `room_assignments` ACTIVE | Hiển thị danh sách phòng nhanh | `RoomOccupancyService.refreshStatus` sau mỗi lần xếp/chuyển/trả |
| `contracts.monthly_fee` | `room_type_prices` | **Không phải dư thừa**: giá trên hợp đồng phải giữ nguyên khi bảng giá thay đổi về sau | Ghi một lần khi lập hợp đồng |
| `invoice_items.unit_price` | `utility_readings.unit_price` | Hóa đơn là chứng từ lịch sử, không được thay đổi theo dữ liệu gốc | Ghi một lần khi lập hóa đơn |

### 4.6. Ràng buộc toàn vẹn

| Loại | Ví dụ | Ý nghĩa nghiệp vụ |
|---|---|---|
| **Khóa chính** | `BIGINT AUTO_INCREMENT` cho mọi bảng | Định danh duy nhất, không phụ thuộc dữ liệu nghiệp vụ |
| **Khóa ngoại** | 40+ ràng buộc `FOREIGN KEY` | Không thể có hóa đơn của sinh viên không tồn tại |
| **UNIQUE nghiệp vụ** | `uk_utility_readings (room_id, utility_type, billing_period)` | Không nhập trùng chỉ số trong một kỳ |
| | `uk_payments_transaction (transaction_code)` | Không ghi một giao dịch ngân hàng hai lần |
| | `uk_students_account (account_id)` | Một tài khoản chỉ gắn một sinh viên (quan hệ 1–1) |
| | `uk_priority_requests_file (stored_name)` | Không trùng file trên đĩa |
| **CHECK miền giá trị** | `capacity > 0`, `amount > 0`, `discount_percent BETWEEN 0 AND 100` | Chặn dữ liệu vô lý ngay ở CSDL |
| **CHECK liên thuộc tính** | `end_date >= start_date`, `current_index >= previous_index` | Logic giữa các cột |
| **CHECK liệt kê** | `status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'CANCELLED')` | Thay cho ENUM, dễ mở rộng bằng migration |
| **Kiểu dữ liệu tiền** | `DECIMAL(15,2)` | Không sai số làm tròn như FLOAT/DOUBLE |

Các quy tắc phức tạp không biểu diễn được bằng ràng buộc (ví dụ "số người đang ở ≤ sức chứa", "không có hai hợp đồng chồng thời gian") được kiểm tra trong tầng Service **bên trong giao dịch có khóa dòng** (xem 4.9).

### 4.7. Chỉ mục

| Chỉ mục | Truy vấn được phục vụ |
|---|---|
| `idx_assignments_room_status (room_id, status)` | Đếm số người đang ở một phòng (kiểm tra còn chỗ) |
| `idx_assignments_student_status (student_id, status)` | Tìm phòng hiện tại của sinh viên |
| `idx_contracts_student_status (student_id, status)` | Kiểm tra sinh viên đã có hợp đồng hiệu lực chưa |
| `idx_contracts_end_date (end_date)` | Job hằng ngày tìm hợp đồng hết hạn, danh sách sắp hết hạn |
| `idx_invoices_contract_period (contract_id, billing_period)` | Kiểm tra đã lập hóa đơn kỳ này chưa |
| `idx_invoices_status_due (status, due_date)` | Lọc hóa đơn quá hạn, công nợ |
| `idx_invoices_student (student_id)` | Hóa đơn của một sinh viên |
| `idx_payments_paid_at (paid_at)` | Báo cáo doanh thu theo thời gian |
| `idx_maintenance_requests_status (status, created_at)` | Hàng đợi sự cố chờ xử lý |
| `idx_notifications_account (account_id, is_read, created_at)` | Đếm thông báo chưa đọc trên chuông |
| `idx_approval_requests_status (status, created_at)` | Danh sách đề xuất chờ duyệt |
| `idx_contract_requests_contract (contract_id, status)` | Yêu cầu đang mở của một hợp đồng |
| `idx_violations_student (student_id, violation_date)` | Vi phạm của một sinh viên |
| `idx_equipment_room (room_id)` | Thiết bị của một phòng |

Ngoài ra MySQL tự tạo chỉ mục cho mọi khóa chính, UNIQUE và khóa ngoại.

### 4.8. Truy vấn SQL tiêu biểu

Ứng dụng dùng JPQL qua Spring Data JPA. Dưới đây là các câu SQL tương đương để minh họa logic.

**a) Phòng còn chỗ trống:**

```sql
SELECT r.room_code, r.building, r.capacity,
       COUNT(a.assignment_id)              AS occupied,
       r.capacity - COUNT(a.assignment_id) AS free_beds
FROM rooms r
LEFT JOIN room_assignments a ON a.room_id = r.room_id AND a.status = 'ACTIVE'
WHERE r.status IN ('EMPTY', 'OCCUPIED')
GROUP BY r.room_id, r.room_code, r.building, r.capacity
HAVING free_beds > 0
ORDER BY r.building, r.room_code;
```

**b) Công nợ quá hạn của từng sinh viên:**

```sql
SELECT s.student_code, s.full_name, i.invoice_code, i.due_date,
       i.total_amount - COALESCE(SUM(p.amount), 0) AS remaining
FROM invoices i
JOIN students s      ON s.student_id = i.student_id
LEFT JOIN payments p ON p.invoice_id = i.invoice_id
WHERE i.status IN ('UNPAID', 'PARTIALLY_PAID') AND i.due_date < CURRENT_DATE
GROUP BY i.invoice_id, s.student_code, s.full_name, i.invoice_code, i.due_date, i.total_amount
HAVING remaining > 0
ORDER BY i.due_date;
```

**c) Doanh thu theo tháng và theo hình thức:**

```sql
SELECT DATE_FORMAT(paid_at, '%Y-%m') AS month, payment_method, SUM(amount) AS revenue
FROM payments
GROUP BY month, payment_method
ORDER BY month;
```

**d) Khóa phòng trước khi xếp sinh viên** (sinh ra từ `@Lock(PESSIMISTIC_WRITE)`):

```sql
START TRANSACTION;
SELECT * FROM rooms WHERE room_id = ? FOR UPDATE;          -- request khác phải chờ
SELECT COUNT(*) FROM room_assignments WHERE room_id = ? AND status = 'ACTIVE';
-- nếu count < capacity:
INSERT INTO room_assignments (...) VALUES (...);
UPDATE rooms SET status = 'OCCUPIED' WHERE room_id = ?;
COMMIT;
```

**e) Chia tiền điện nước theo số ngày ở** (thực hiện trong `InvoiceService`):

```
Tiền của sinh viên X = Tổng tiền điện (nước) của phòng × (Số ngày X ở trong tháng) / (Tổng số ngày ở của mọi người trong phòng)
Tiền phòng           = monthly_fee × (Số ngày hiệu lực HĐ trong tháng / Số ngày của tháng) × (1 − % giảm diện ưu tiên)
```

Ví dụ: phòng dùng 300.000đ tiền điện; A ở đủ 30 ngày, B chuyển đến ngày 16 (ở 15 ngày) → A trả 300.000 × 30/45 = 200.000đ, B trả 100.000đ.

### 4.9. Giao dịch và xử lý đồng thời

**Giao dịch:** mọi thao tác ghi đều nằm trong `@Transactional`. Nếu bất kỳ bước nào ném lỗi, **toàn bộ** thay đổi (kể cả thông báo, lịch sử) được hoàn tác. Thao tác đọc dùng `@Transactional(readOnly = true)` để Hibernate bỏ qua kiểm tra thay đổi.

**Mức cô lập:** `READ COMMITTED` (cấu hình trong HikariCP). Mức này tránh đọc dữ liệu chưa commit và giảm khóa khoảng (gap lock) so với mặc định `REPEATABLE READ` của InnoDB. Các tình huống tranh chấp được xử lý tường minh bằng **khóa bi quan**.

**Khóa bi quan (`SELECT … FOR UPDATE`)** được dùng tại các điểm tranh chấp:

| Tình huống | Đối tượng khóa | Kết quả |
|---|---|---|
| Hai nhân viên cùng xếp người vào chỗ cuối của một phòng | Dòng `rooms` + dòng `students` | Request thứ hai chờ, đếm lại và nhận lỗi "Phòng đã đủ sức chứa" |
| Chuyển phòng chéo đồng thời (A→B và B→A) | 2 dòng `rooms`, **khóa theo id tăng dần** | Không deadlock |
| Hai người cùng bấm "Lập hóa đơn kỳ" | Toàn bộ hợp đồng cần lập (`lockAllByIds`) | Mỗi hợp đồng chỉ có một hóa đơn mỗi kỳ |
| Sinh viên bấm "Đăng ký" hai lần | Dòng `students` | Không tạo đơn trùng |
| Hai quản trị viên cùng duyệt một đề xuất | Dòng `approval_requests` | Người thứ hai nhận "đã được xử lý" |
| Duyệt đăng ký, thanh toán | Dòng `room_registrations`, `invoices` | Không xử lý hai lần |

Hai trường hợp đầu được kiểm chứng tự động trong `ConcurrencyTest`: 12 request xếp phòng đồng thời vào phòng còn 2 chỗ → đúng **2 thành công, 10 bị từ chối (409)**; 5 request lập hóa đơn đồng thời → đúng **3 hóa đơn** cho 3 hợp đồng.

Khi chờ khóa quá lâu, `PessimisticLockingFailureException` được chuyển thành thông báo thân thiện thay vì lỗi 500.

### 4.10. Khởi tạo và lưu trữ dữ liệu

**Khởi tạo** (cấu hình trong [application.yml](backend/src/main/resources/application.yml)):

1. Chuỗi kết nối có `createDatabaseIfNotExist=true` → MySQL tự tạo database `dormitory_db`.
2. Khi biến môi trường `DB_INIT=always`, Spring chạy `schema.sql` rồi lần lượt các file trong `DB_DATA`.
3. Hibernate chạy ở chế độ `ddl-auto: validate`: **không tự sinh bảng**, chỉ kiểm tra Entity khớp với bảng. Lược đồ hoàn toàn do SQL viết tay quản lý.
4. Các file dữ liệu mẫu viết dạng `INSERT … SELECT … WHERE NOT EXISTS` nên **chạy lại nhiều lần không bị trùng**.
5. CSDL đã có từ phiên bản cũ được nâng cấp bằng các script trong `database/migrations/`.

**Nơi lưu trữ:**

| Dữ liệu | Nơi lưu |
|---|---|
| Dữ liệu nghiệp vụ | MySQL, database `dormitory_db`, engine InnoDB (thư mục dữ liệu của MySQL, ví dụ `C:\ProgramData\MySQL\MySQL Server 8.0\Data\dormitory_db\` hoặc `C:\xampp\mysql\data\dormitory_db\`) |
| Mật khẩu | Cột `accounts.password_hash`, **chỉ bản băm BCrypt** |
| File minh chứng ưu tiên | Thư mục `uploads/` (biến `UPLOAD_DIR`), tên file ngẫu nhiên; CSDL chỉ lưu tên và metadata |
| Phiên đăng nhập | Bộ nhớ của ứng dụng (HttpSession), cookie `JSESSIONID` |
| Bộ đếm đăng nhập sai, bộ đệm Tổng quan, bảng giá | Bộ nhớ của ứng dụng (`ConcurrentHashMap`) |
| Thông tin người dùng phía trình duyệt | `sessionStorage` của tab |

---

## Chương 5. Chức năng hệ thống

Danh sách API đầy đủ: [Phụ lục A](#phụ-lục-a-danh-sách-api).

### 5.1. Xác thực

| Chức năng | Mô tả | Kỹ thuật |
|---|---|---|
| Đăng nhập | Tên đăng nhập + mật khẩu, tạo phiên 4 giờ | `AuthenticationManager`, `DaoAuthenticationProvider`, BCrypt, HttpSession |
| Đăng ký (sinh viên) | Tự tạo tài khoản ở `register.html`; nếu trường đã có hồ sơ mã SV thì phải nhập đúng ngày sinh để liên kết | Mật khẩu ≥ 8 ký tự, có chữ và số |
| Quên mật khẩu | Sinh viên nhập mã SV ở `forgot-password.html` → tạo đề xuất `PASSWORD_RESET` → quản trị viên duyệt → mật khẩu về mặc định, phiên cũ bị hủy | `ForgotPasswordGuard` (tối đa 20 yêu cầu/10 phút/IP); thông báo trả về giống nhau dù mã đúng hay sai, nên không dò được mã SV |
| Đổi mật khẩu | Phải nhập đúng mật khẩu hiện tại | |
| Chống dò mật khẩu | Sai 5 lần cùng tên (hoặc 30 lần cùng IP) → khóa 5 phút | `LoginAttemptGuard` |

### 5.2. Quản lý tài khoản và nhân viên (quản trị viên)

- Tạo, sửa, khóa/mở, đổi vai trò, đặt lại mật khẩu, xóa tài khoản.
- **Thao tác hàng loạt** tới 5.000 tài khoản; mật khẩu mới chỉ hiện một lần và tải về dạng CSV. Kỹ thuật: băm BCrypt **song song** (`parallelStream`) để xử lý hàng nghìn tài khoản trong vài giây.
- **Thu hồi phiên tức thì** (`AccountRevocations`): khi khóa tài khoản, đặt lại mật khẩu hoặc đổi vai trò, phiên đang mở của người đó bị hủy ở request kế tiếp.
- Phân tòa phụ trách cho nhân viên, xem khối lượng việc.

### 5.3. Quản lý sinh viên

- Thêm, sửa, ngừng hồ sơ; lọc theo khoa, lớp, trạng thái, đang ở / chưa có phòng, tòa.
- Sinh viên tự cập nhật liên hệ, quê quán, dân tộc, CCCD ở trang Hồ sơ.
- Kỹ thuật: API phân đoạn `/api/students/page`, ô tìm sinh viên gợi ý từ máy chủ.

### 5.4. Quản lý phòng và bảng giá

- Thêm, sửa, xóa phòng; đổi trạng thái (bảo trì, ngừng sử dụng).
- Trạng thái EMPTY/OCCUPIED được **tự tính lại** sau mỗi lần xếp, chuyển, trả phòng.
- Quản trị viên cấu hình giá thuê theo loại phòng; hợp đồng mới lấy giá này làm mặc định.
- Sinh viên đang ở chỉ xem được phòng mình; sinh viên chưa có phòng xem được các phòng còn chỗ.

### 5.5. Diện ưu tiên

- Có 7 diện: chính sách, con người có công, vùng khó khăn, dân tộc thiểu số, mồ côi, hộ nghèo, đội xung kích.
- Sinh viên **nộp minh chứng** (ảnh JPG/PNG/WEBP hoặc PDF, tối đa 5 MB) → nhân viên phụ trách xem file và xác nhận hoặc từ chối (kèm lý do).
- Diện đã xác nhận được dùng để **xếp thứ tự xét duyệt đăng ký** và **giảm tiền phòng** theo `priority_discounts` (quản trị viên chỉnh mức %).
- Kỹ thuật: `ProofStorage` kiểm tra **chữ ký nhị phân** (magic bytes) của file thay vì tin phần đuôi tên file; lưu với tên ngẫu nhiên; chỉ chủ hồ sơ và nhân viên được tải xem.

### 5.6. Đăng ký ở và xếp phòng

- Sinh viên gửi đăng ký, có thể chọn phòng mong muốn; hủy khi còn chờ.
- Hàng chờ duyệt sắp xếp: **đơn đang chờ → diện ưu tiên cao hơn → gửi sớm hơn**.
- Nhân viên duyệt (chọn phòng), từ chối (kèm lý do), xếp trực tiếp, chuyển phòng, ghi nhận trả phòng.
- Kiểm tra: sinh viên còn hoạt động, chưa có phòng, phòng không bảo trì, còn chỗ, thuộc tòa được giao.

### 5.7. Hợp đồng

- Lập bản nháp (sinh viên phải đã có phòng; tiền phòng mặc định theo loại phòng), sửa nháp, ký, gia hạn.
- Kết thúc trước hạn / hủy bản nháp: nhân viên **gửi đề xuất**, quản trị viên duyệt. Kết thúc yêu cầu sinh viên **không còn nợ**.
- Quản trị viên được điều chỉnh tiền phòng của hợp đồng đang hiệu lực.
- **Job tự động** (`@Scheduled`, 00:05 hằng ngày và lúc khởi động) chuyển hợp đồng quá hạn sang EXPIRED.
- Sinh viên gửi yêu cầu gia hạn / chấm dứt; nhân viên chấp nhận gia hạn ngay, còn chấm dứt thì được chuyển thành đề xuất cho quản trị viên.
- Mọi thay đổi được ghi vào `contract_history`.

### 5.8. Điện nước, hóa đơn, thanh toán

- **Ghi chỉ số** điện nước theo phòng, theo kỳ; hệ thống tự điền chỉ số kỳ trước. Không cho sửa chỉ số khi phòng đã có hóa đơn kỳ đó.
- **Lập hóa đơn cả kỳ** một lần: tiền phòng (tính theo số ngày hiệu lực, trừ giảm ưu tiên) + điện + nước (chia theo số ngày ở) + phí khác. Kỹ thuật: tải trước toàn bộ chỉ số và lượt ở của kỳ vào bộ nhớ (tránh N+1), khóa tất cả hợp đồng một lần.
- Thêm **phí khác** cho từng sinh viên hoặc cả phòng.
- **Thu tiền** mặt hoặc chuyển khoản; cho phép trả từng phần (UNPAID → PARTIALLY_PAID → PAID).
- **VietQR**: sinh viên quét mã QR có sẵn số tiền còn nợ và nội dung là mã hóa đơn → bấm "Tôi đã thanh toán" → hóa đơn vào hàng chờ → nhân viên xác nhận (ghi nhận thanh toán) hoặc từ chối.
- Hủy hóa đơn (chưa có thanh toán) phải qua đề xuất duyệt.

### 5.9. Sự cố / sửa chữa

- Sinh viên báo sự cố (loại, mức độ, mô tả), hủy khi còn chờ.
- Nhân viên trong tòa tự nhận việc, cập nhật tiến độ, hoàn tất hoặc từ chối; quản trị viên giao việc / đổi người phụ trách.
- Mọi lần đổi trạng thái ghi vào `maintenance_request_history`.

### 5.10. Thiết bị và vi phạm

- **Thiết bị**: phân bổ về phòng hoặc để trong kho; tình trạng Tốt / Hỏng / Đang sửa / Thanh lý; tổng giá trị tài sản. Sinh viên xem thiết bị phòng mình.
- **Vi phạm**: nhân viên ghi nhận, sửa, đánh dấu đã xử lý; sinh viên tra cứu vi phạm của mình.

### 5.11. Đề xuất – duyệt và hộp việc

- Nhân viên gửi đề xuất cho các thao tác khó đảo ngược; quản trị viên duyệt hoặc từ chối (bắt buộc ghi lý do).
- **Khi duyệt, hệ thống gọi lại đúng hàm nghiệp vụ gốc** trong cùng giao dịch, nên mọi kiểm tra (công nợ, trạng thái) vẫn áp dụng. Nếu không hợp lệ, toàn bộ được hoàn tác và đề xuất vẫn chờ duyệt.
- **Hộp việc** (`StudentInboxService`): gom mọi việc nhân viên cần xử lý về một nơi (yêu cầu hợp đồng, đăng ký ở, báo chuyển khoản, sự cố, minh chứng ưu tiên), sắp xếp theo thời gian.

### 5.12. Thông báo

- Chuông thông báo cạnh avatar, đếm số chưa đọc; bấm vào mở thẳng đúng trang và mục (`?id=`).
- Gửi tới: sinh viên liên quan; nhân viên phụ trách tòa + quản trị viên; người gửi đề xuất; người được giao việc. Người thực hiện thao tác không nhận thông báo của chính mình.
- Thông báo được ghi **trong cùng giao dịch** với nghiệp vụ: nghiệp vụ lỗi thì không có thông báo.

### 5.13. Tổng quan và báo cáo

- **Tổng quan** theo vai trò: sinh viên (phòng, hợp đồng, công nợ, sự cố); nhân viên/quản trị (tỷ lệ lấp đầy, việc chờ, hóa đơn quá hạn, hợp đồng sắp hết hạn, sự cố khẩn).
- **Báo cáo**: sinh viên theo khoa/lớp, tình trạng sử dụng phòng, phòng trống; **doanh thu và công nợ** (chỉ quản trị viên).

---

## Chương 6. Luồng nghiệp vụ

### 6.1. Luồng tổng: từ đăng ký đến thanh toán

```mermaid
flowchart TD
    A["SV tạo tài khoản"] --> A2{"Có diện ưu tiên?"}
    A2 -->|"Có"| A3["Nộp minh chứng → NV xác nhận"]
    A2 -->|"Không"| B
    A3 --> B["SV gửi đăng ký ở (PENDING)"]
    B --> C{"NV xét theo thứ tự<br/>ưu tiên → thời gian"}
    C -->|"Từ chối"| X["REJECTED + lý do → thông báo SV"]
    C -->|"Duyệt + chọn phòng"| D["Khóa SV + phòng, kiểm tra còn chỗ"]
    D --> E["Tạo lượt cư trú ACTIVE, cập nhật trạng thái phòng"]
    E --> F["Lập hợp đồng DRAFT (giá theo loại phòng)"]
    F --> G["Ký → ACTIVE"]
    G --> H["Hằng tháng: NV ghi chỉ số điện nước"]
    H --> I["Lập hóa đơn kỳ: phòng (trừ ưu tiên) + điện + nước + phí khác"]
    I --> J{"SV thanh toán"}
    J -->|"Tiền mặt"| K["NV ghi nhận"]
    J -->|"VietQR"| L["SV quét QR → 'Tôi đã thanh toán'"]
    L --> M["NV xác nhận"]
    K --> P["PARTIALLY_PAID / PAID"]
    M --> P
    G --> Q{"Kết thúc hợp đồng"}
    Q -->|"Quá end_date"| R["Job 00:05 → EXPIRED"]
    Q -->|"Trước hạn"| S["Đề xuất → QTV duyệt (hết nợ) → TERMINATED"]
```

### 6.2. Vòng đời hợp đồng

```mermaid
stateDiagram-v2
    [*] --> DRAFT : NV lập (SV đã có phòng)
    DRAFT --> ACTIVE : Ký
    DRAFT --> CANCELLED : Hủy (đề xuất → QTV duyệt)
    ACTIVE --> ACTIVE : Gia hạn
    ACTIVE --> EXPIRED : Job hằng ngày khi quá hạn
    ACTIVE --> TERMINATED : Kết thúc trước hạn (đề xuất → duyệt, không còn nợ)
    EXPIRED --> [*]
    TERMINATED --> [*]
    CANCELLED --> [*]
```

### 6.3. Vòng đời hóa đơn

```mermaid
stateDiagram-v2
    [*] --> UNPAID : Lập hóa đơn kỳ
    UNPAID --> PARTIALLY_PAID : Trả một phần
    UNPAID --> PAID : Trả đủ / xác nhận VietQR
    PARTIALLY_PAID --> PAID : Trả nốt
    UNPAID --> CANCELLED : Hủy (đề xuất → duyệt, chưa có thanh toán)
    state UNPAID {
        [*] --> ChuaBao
        ChuaBao --> ChoXacNhan : SV báo đã chuyển khoản
        ChoXacNhan --> ChuaBao : NV từ chối
    }
```

### 6.4. Vòng đời sự cố

```mermaid
stateDiagram-v2
    [*] --> PENDING : SV báo sự cố
    PENDING --> IN_PROGRESS : NV tự nhận / QTV giao việc
    PENDING --> REJECTED : NV từ chối (lý do)
    PENDING --> CANCELLED : SV hủy
    IN_PROGRESS --> IN_PROGRESS : Cập nhật tiến độ / đổi người
    IN_PROGRESS --> RESOLVED : Hoàn tất
```

### 6.5. Đề xuất – duyệt

```mermaid
sequenceDiagram
    participant NV as Nhân viên
    participant AS as ApprovalService
    participant CS as ContractService
    participant QT as Quản trị viên
    NV->>AS: Đề xuất kết thúc HĐ (lý do, ngày)
    AS-->>QT: Thông báo "Đề xuất mới"
    QT->>AS: Duyệt
    AS->>AS: Khóa đề xuất (FOR UPDATE)
    AS->>CS: terminate() trong cùng giao dịch
    alt Sinh viên còn nợ
        CS-->>AS: BusinessException
        AS-->>QT: Báo lỗi, hoàn tác toàn bộ, đề xuất vẫn PENDING
    else Hợp lệ
        CS-->>AS: OK (ghi lịch sử, thông báo SV)
        AS-->>NV: Thông báo "Đã duyệt"
    end
```

### 6.6. Diện ưu tiên và quên mật khẩu

```mermaid
sequenceDiagram
    participant SV as Sinh viên
    participant API as Backend
    participant FS as uploads/
    participant NV as Nhân viên
    participant QT as Quản trị viên
    Note over SV,NV: Diện ưu tiên
    SV->>API: POST /api/priority-requests (diện + file)
    API->>API: Kiểm tra magic bytes, ≤ 5 MB
    API->>FS: Lưu với tên ngẫu nhiên
    API-->>NV: Vào hộp việc
    NV->>API: Xem file, xác nhận
    API->>API: Cập nhật diện ưu tiên của SV
    Note over API: Kỳ hóa đơn sau tự giảm tiền phòng
    Note over SV,QT: Quên mật khẩu
    SV->>API: POST /api/auth/forgot-password (mã SV)
    API->>API: Giới hạn theo IP, tạo đề xuất PASSWORD_RESET
    API-->>QT: Thông báo
    QT->>API: Duyệt
    API->>API: Đặt mật khẩu mặc định, hủy phiên cũ, mở khóa đăng nhập
    API-->>SV: Thông báo đổi mật khẩu ngay
```

---

## Chương 7. Bảo mật

### 7.1. Xác thực

- Đăng nhập bằng **session + cookie** `JSESSIONID` (HttpOnly, SameSite=Lax, hết hạn 4 giờ).
- Mật khẩu băm bằng **BCrypt** (có salt, cố ý chậm để chống dò offline). Quản trị viên chỉ đặt lại được, không xem được mật khẩu.

### 7.2. Phân quyền 5 lớp

Mỗi quy tắc nằm ở **một** nơi để các chức năng không xung đột:

| Lớp | Thành phần | Kiểm tra |
|---|---|---|
| 1 | `SecurityConfig` | Vai trò theo URL (ví dụ `/api/accounts/**` chỉ ADMIN) |
| 2 | `AdminSupervisionGuard` | Quản trị viên chỉ xem nghiệp vụ, trừ vài thao tác được phép (giao việc, điều chỉnh tiền phòng, sửa chỉ số, xóa phí) |
| 3 | `@PreAuthorize` | Vai trò theo từng thao tác |
| 4 | `StaffScope` | Nhân viên chỉ thao tác trong tòa được giao |
| 5 | Service | Sinh viên chỉ đọc/ghi dữ liệu có `studentId` của mình |

Giao diện (`permissions.js`) chỉ ẩn/hiện; **backend luôn kiểm tra lại**, nên gọi API trực tiếp cũng bị chặn.

### 7.3. Chống tấn công

| Mối đe dọa | Biện pháp |
|---|---|
| Dò mật khẩu | Khóa 5 phút sau 5 lần sai (theo tên) hoặc 30 lần (theo IP) |
| Lạm dụng quên mật khẩu | Tối đa 20 yêu cầu/10 phút/IP; phản hồi không tiết lộ mã SV có tồn tại hay không |
| Tải file độc hại | Kiểm tra chữ ký nhị phân, chỉ nhận JPG/PNG/WEBP/PDF, tối đa 5 MB, đổi tên ngẫu nhiên |
| SQL Injection | Mọi truy vấn qua JPA/JPQL có tham số hoặc `JdbcTemplate` với `?` |
| XSS | Giao diện thoát ký tự HTML (`UI.esc`) trước khi chèn dữ liệu người dùng |
| Dữ liệu vào không hợp lệ | Bean Validation ở controller + CHECK ở CSDL |
| Lẫn tài khoản giữa các tab | Header `X-Account-Id`; nếu phiên đã đổi sang tài khoản khác thì từ chối |
| Tài khoản bị khóa vẫn còn phiên | Thu hồi phiên tức thì |

---

## Chương 8. Hiệu năng và khả năng chịu tải

### 8.1. Kết quả đo

Đo bằng `node tools/load-test.mjs <số người dùng>`. Backend, MySQL và công cụ đo chạy **trên cùng một máy Windows 12 nhân** (tranh CPU với nhau, nên máy chủ riêng sẽ cho kết quả tốt hơn). Chi tiết: [docs/CHIU-TAI.md](docs/CHIU-TAI.md).

| Kịch bản | Request | Lỗi | p50 | p99 | Thông lượng |
|---|---:|---:|---:|---:|---:|
| 1.000 phiên đăng nhập (200 song song) | 1.000 | **0** | 3,1 s | 4,4 s | 62 req/s |
| 1.000 request Tổng quan **cùng một lúc** | 1.000 | **0** | 3,4 s | 3,9 s | 248 req/s |
| 1.000 người × 5 trang song song | 5.000 | **0** | 1,4 s | 3,2 s | 557 req/s |
| 2.000 phiên đăng nhập (200 song song) | 2.000 | **0** | 3,3 s | 5,0 s | 58 req/s |
| 2.000 người × 5 trang song song | 10.000 | **0** | 2,7 s | 4,5 s | 637 req/s |

**Không có request nào lỗi hay bị từ chối** ở cả 1.000 và 2.000 người dùng đồng thời. Khi quá tải, request xếp hàng chờ thay vì lỗi.

**Ý nghĩa thực tế:** 2.000 sinh viên đang dùng, mỗi người thao tác khoảng 10 giây một lần ≈ 200 req/s, thấp hơn nhiều mức ~600 req/s đo được. Khi không tranh chấp, mỗi request chỉ mất 1–9 ms. Độ trễ vài giây trong bảng là kịch bản xấu nhất: hàng nghìn kết nối mở cùng một khoảnh khắc trên một máy.

### 8.2. Tối ưu phía máy chủ

| Điểm nghẽn | Cách xử lý |
|---|---|
| Tomcat mặc định từ chối khi hết luồng | 200 luồng xử lý, **hàng đợi 1.000 kết nối**, tối đa 10.000 kết nối |
| Pool CSDL mặc định 10 kết nối, lỗi ngay khi hết | **30 kết nối**, chờ tối đa 10 giây |
| Truy vấn N+1 khi danh sách lớn | `hibernate.default_batch_fetch_size: 100` + `join fetch` trong JPQL |
| Lập hóa đơn cho hàng trăm hợp đồng | Tải trước toàn bộ chỉ số và lượt ở của kỳ một lần, khóa tất cả hợp đồng bằng một câu |
| Phạm vi tòa bị truy vấn lặp lại trong một request | Lưu tạm theo request (`StaffScope`) |
| Hàng trăm người mở Tổng quan cùng lúc | **Bộ đệm 15 giây** theo (vai trò, tòa phụ trách); phần riêng của từng người vẫn tính mới |
| Bảng giá được đọc liên tục | Bộ đệm trong bộ nhớ, xóa khi quản trị viên sửa giá |
| Phản hồi JSON/HTML lớn | Nén **gzip**; file tĩnh dùng **ETag / 304** |
| Đăng nhập tốn CPU (BCrypt) | Phiên giữ 4 giờ; khóa tạm khi dò mật khẩu để không làm cạn CPU |

### 8.3. Danh sách lớn vẫn mượt ở giao diện

Ví dụ trang Sinh viên có hàng nghìn bản ghi nhưng **không tải hết một lần**:

| Kỹ thuật | Tác dụng |
|---|---|
| **API phân đoạn** (`/page?offset=&limit=`), tối đa 200 dòng mỗi lần, kèm số đếm theo trạng thái | Mỗi request nhỏ; vẽ được nút lọc "Tất cả 1.200 · Đang ở 100…" mà không cần gọi thêm |
| **PagedList**: mỗi trang 100 dòng, thanh chuyển trang `‹ 1 … 4 5 6 … 12 ›` | Không bao giờ có hàng nghìn dòng trong trang |
| **InfiniteList + IntersectionObserver**: lần đầu chỉ tải vừa màn hình, cuộn gần cuối mới tải tiếp | Trang hiện gần như tức thì |
| **Skeleton loading** | Cảm giác nhanh, bố cục không giật |
| **Chèn HTML một lần cho cả lô** | Trình duyệt chỉ vẽ lại một lần |
| **Debounce ô tìm kiếm** (350 ms) | Gõ "Nguyễn Văn" chỉ gửi một request |
| **Bỏ kết quả cũ** (bộ đếm thế hệ) | Kết quả về muộn của bộ lọc cũ không đè kết quả mới |
| **Cập nhật một dòng tại chỗ** sau khi sửa | Không tải lại cả bảng, giữ vị trí cuộn |
| **Ô chọn gợi ý từ máy chủ** (gõ ≥ 2 ký tự, tối đa 15 kết quả) | Thay cho ô chọn chứa hàng nghìn sinh viên |

### 8.4. Đúng dữ liệu khi đồng thời

Chịu tải không chỉ là "không sập" mà còn là **không sai dữ liệu**. Xem [4.9](#49-giao-dịch-và-xử-lý-đồng-thời) và kết quả `ConcurrencyTest` ở [Chương 10](#chương-10-kiểm-thử).

---

## Chương 9. Giao diện người dùng

> Ảnh chụp màn hình đặt trong thư mục `docs/images/`.

| Trang | Vai trò | Ảnh |
|---|---|---|
| Đăng nhập / Đăng ký / Quên mật khẩu | Tất cả | ![Đăng nhập](docs/images/login.png) |
| Tổng quan sinh viên | Sinh viên | ![Tổng quan SV](docs/images/dashboard-student.png) |
| Tổng quan nhân viên | Nhân viên | ![Tổng quan NV](docs/images/dashboard-staff.png) |
| Quản lý sinh viên | Nhân viên | ![Sinh viên](docs/images/students.png) |
| Quản lý phòng | Nhân viên | ![Phòng](docs/images/rooms.png) |
| Đăng ký & phân phòng | Sinh viên / Nhân viên | ![Đăng ký](docs/images/registrations.png) |
| Hợp đồng | Nhân viên | ![Hợp đồng](docs/images/contracts.png) |
| Hóa đơn & thanh toán VietQR | Sinh viên / Nhân viên | ![Thanh toán](docs/images/payments.png) |
| Sự cố | Sinh viên / Nhân viên | ![Sự cố](docs/images/requests.png) |
| Đề xuất & hộp việc | Nhân viên / Quản trị viên | ![Đề xuất](docs/images/approvals.png) |
| Báo cáo | Nhân viên / Quản trị viên | ![Báo cáo](docs/images/reports.png) |
| Quản lý tài khoản | Quản trị viên | ![Tài khoản](docs/images/accounts.png) |

---

## Chương 10. Kiểm thử

### 10.1. Kiểm thử tự động

10 lớp kiểm thử tích hợp, tổng **65 ca**, chạy trên H2 ở chế độ tương thích MySQL nên không cần cài MySQL:

| Lớp test | Nội dung kiểm tra |
|---|---|
| `BusinessFlowTest` | Luồng đầy đủ: đăng ký → duyệt → hợp đồng → điện nước → hóa đơn → thanh toán; chặn kết thúc HĐ khi còn nợ |
| `FirstFourFeaturesTest` | Tài khoản, sinh viên, phòng, đăng ký ở |
| `NewFeaturesTest` | Vi phạm, thiết bị, bảng giá, yêu cầu hợp đồng |
| `NotificationTest` | Thông báo tới đúng người, đúng liên kết |
| `PagedEndpointsTest` | API phân đoạn: offset, limit, tổng số, số đếm |
| `ReportAlignmentTest` | Số liệu báo cáo khớp dữ liệu gốc |
| `StudentSelfServiceTest` | Sinh viên chỉ thấy/sửa dữ liệu của mình, quên mật khẩu |
| `AccountAdminTest` | Quản trị tài khoản, thao tác hàng loạt, thu hồi phiên |
| `PriorityTest` | Nộp/duyệt minh chứng, kiểm tra loại file, giảm tiền phòng |
| `ConcurrencyTest` | 12 request xếp phòng đồng thời vào phòng còn 2 chỗ → đúng 2 thành công, 10 bị từ chối; 5 request lập hóa đơn đồng thời → mỗi hợp đồng đúng 1 hóa đơn |

Chạy:

```powershell
cd backend; .\mvnw.cmd test
```

### 10.2. Kiểm thử tải

```powershell
node tools/load-test.mjs 2000
```

Kịch bản gồm 3 giai đoạn: (1) đăng nhập N phiên, (2) N request Tổng quan bắn cùng lúc, (3) N người dùng mỗi người mở 5 trang song song. Kết quả ở [8.1](#81-kết-quả-đo).

---

## Chương 11. Cài đặt và triển khai

### 11.1. Yêu cầu môi trường

- **JDK 17** trở lên.
- **MySQL 8** hoặc **MariaDB 10.4+** (ví dụ XAMPP) chạy ở `localhost:3306`, user `root`.
- (Tùy chọn) **Node.js 18+** để chạy công cụ đo tải.

### 11.2. Chạy lần đầu

Chỉ dữ liệu khởi tạo:

```powershell
cd backend
$env:DB_INIT="always"; .\mvnw.cmd spring-boot:run
```

Kèm dữ liệu mẫu quy mô lớn (6 tòa, 200 sinh viên, nghiệp vụ 3 tháng):

```powershell
cd backend
$m="file:../database/mock"; $env:DB_DATA="file:../database/data.sql,$m/mo-rong-6-toa.sql,$m/sinh-vien-mau-200.sql,$m/nghiep-vu-100-sv.sql"; $env:DB_INIT="always"; .\mvnw.cmd spring-boot:run
```

Mở http://localhost:8080.

### 11.3. Các lần chạy sau

Mở cửa sổ PowerShell mới (không đặt `DB_INIT`):

```powershell
cd backend; .\mvnw.cmd spring-boot:run
```

### 11.4. Xử lý lỗi thường gặp

| Lỗi | Nguyên nhân | Cách xử lý |
|---|---|---|
| `Table 'accounts' already exists` | Đặt `DB_INIT=always` khi CSDL đã có bảng | Bỏ `DB_INIT`, hoặc xóa CSDL để nạp lại: `mysql -u root -p -e "DROP DATABASE IF EXISTS dormitory_db;"` |
| `Access denied for user 'root'` | MySQL có mật khẩu | Thêm `$env:DB_PASSWORD="matkhau";` trước lệnh chạy |
| `Schema-validation: missing table` | CSDL cũ chưa có bảng mới | Chạy các script trong `database/migrations/` theo thứ tự ngày |
| `Port 8080 already in use` | Cổng bị chiếm | Đặt `$env:PORT="8081";` |

### 11.5. Biến môi trường

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/dormitory_db?...` | Chuỗi kết nối |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / *(rỗng)* | Tài khoản MySQL |
| `DB_INIT` | `never` | `always` = chạy schema + data khi khởi động |
| `DB_SCHEMA` / `DB_DATA` | `schema.sql` / `data.sql` | File SQL nạp khi `DB_INIT=always` |
| `DB_POOL_SIZE` | `30` | Số kết nối CSDL tối đa |
| `TOMCAT_MAX_THREADS` / `TOMCAT_ACCEPT_COUNT` | `200` / `1000` | Luồng xử lý / hàng đợi |
| `PORT` | `8080` | Cổng HTTP |
| `UPLOAD_DIR` | `../uploads` | Thư mục lưu file minh chứng |
| `BANK_BIN`, `BANK_NAME`, `BANK_ACCOUNT_NO`, `BANK_ACCOUNT_NAME` | Tài khoản mẫu | Tài khoản nhận tiền VietQR, **phải đổi** trước khi dùng thật |

### 11.6. Tài khoản mẫu

Mật khẩu mọi tài khoản: `123456`.

| Tài khoản | Vai trò | Ghi chú |
|---|---|---|
| `admin` | Quản trị viên | Toàn quyền giám sát, duyệt đề xuất |
| `staff` | Nhân viên | Phụ trách tòa A, B |
| `kythuat` | Nhân viên | Chưa giao tòa = phụ trách tất cả |
| `sv001`, `sv002`, `sv003`, `sv005` | Sinh viên | Dữ liệu khởi tạo |
| `sv1001` … `sv1100` | Sinh viên | (dữ liệu mock) đã có phòng, hợp đồng, hóa đơn |
| `sv1101` … `sv1200` | Sinh viên | (dữ liệu mock) chưa đăng ký, để tự thao tác |

### 11.7. Đóng gói triển khai

```powershell
cd backend; .\mvnw.cmd -DskipTests package
java -jar target\dormitory-management-0.1.0.jar
```

Khi chạy bằng `java -jar`, đặt `FRONTEND_DIR` trỏ tới thư mục `frontend/` nếu thư mục làm việc khác `backend/`.

---

## Chương 12. Hạn chế và hướng phát triển

| Hạn chế | Ảnh hưởng | Hướng cải tiến |
|---|---|---|
| Phân trang cắt danh sách **trong bộ nhớ**: service tải toàn bộ bản ghi trong phạm vi rồi mới lọc/cắt | Vài nghìn bản ghi vẫn nhanh; hàng trăm nghìn bản ghi sẽ tốn RAM | Đẩy lọc và `LIMIT/OFFSET` xuống SQL (Spring `Pageable`, Specification) |
| Phiên, bộ đệm, bộ đếm đăng nhập sai lưu **trong bộ nhớ một máy** | Chưa chạy được nhiều bản backend; khởi động lại thì phải đăng nhập lại | Spring Session (JDBC/Redis) + bộ cân bằng tải |
| Bài đo tải dùng 6 tài khoản lặp lại, chạy chung máy với server | Chưa phản ánh hoàn toàn môi trường thật | Đo trên máy chủ riêng với 2.000 tài khoản khác nhau |
| CSRF đang tắt | Giảm thiểu nhờ cookie SameSite=Lax và API chỉ nhận JSON | Bật CSRF token khi triển khai công khai |
| Lược đồ quản lý bằng SQL tay + migration thủ công | Dễ quên chạy migration | Flyway / Liquibase |
| VietQR **xác nhận thủ công** | Nhân viên phải đối soát | Webhook ngân hàng / cổng thanh toán |
| Chưa có sao lưu tự động | Rủi ro mất dữ liệu | `mysqldump` theo lịch, sao lưu thư mục `uploads/` |
| Chưa có ứng dụng di động, email/SMS | Sinh viên phải mở web để xem thông báo | Gửi email/SMS, PWA |

---

## Chương 13. Phân công công việc

> *(Nhóm điền họ tên, MSSV và xác nhận phân công.)*

| STT | Họ và tên | MSSV | GitHub | Vai trò | Công việc chính |
|---|---|---|---|---|---|
| 1 | Hoàng Lê Tuấn | 22001653 | tuan-hoang-le | Nhóm trưởng | Phân tích và thiết kế hệ thống |
| 2 | Phạm Đức Mạnh | 22001615 | manh15102004 | Thành viên | Backend |
| 3 | Đồng Quốc Đại | 23001513 | qdaii2005 | Thành viên | Backend |
| 4 | Ngô Khánh Trượng | 22001650 | khanhtruong04 | Thành viên | Frontend |

**Quy trình làm việc nhóm:** mỗi nhóm chức năng phát triển trên nhánh riêng rồi gộp vào `main` qua Pull Request:

| Nhánh | Nội dung |
|---|---|
| `feature/accounts-students-rooms-registrations` | Tài khoản, sinh viên, phòng, đăng ký ở |
| `feature/contracts-billing-requests-reports` | Hợp đồng, thu phí, sự cố, báo cáo, diện ưu tiên |
| `frontend` | Giao diện |
| `fix/all-audit-issues` | Sửa 29 lỗi rà soát logic, phân quyền, giao diện |

---

## Chương 14. Kết luận

Nhóm đã xây dựng hoàn chỉnh một hệ thống quản lý ký túc xá trên nền web, đáp ứng đầy đủ các nhóm chức năng của đề bài và bổ sung thêm diện ưu tiên, thanh toán VietQR, đề xuất – duyệt, thông báo, quên mật khẩu.

Về **cơ sở dữ liệu**, lược đồ 19 bảng đạt 3NF, sử dụng đầy đủ khóa chính, khóa ngoại, UNIQUE, CHECK và chỉ mục; tính nhất quán khi nhiều người thao tác đồng thời được đảm bảo bằng giao dịch và khóa bi quan, đã được kiểm chứng bằng kiểm thử tự động.

Về **hiệu năng**, hệ thống phục vụ 2.000 người dùng đồng thời không lỗi nhờ cấu hình hàng đợi, pool kết nối, bộ đệm và các kỹ thuật tải dần ở giao diện.

Qua dự án, nhóm nắm được quy trình phân tích – thiết kế CSDL, xây dựng ứng dụng nhiều tầng với Spring Boot, xử lý giao dịch đồng thời, phân quyền và làm việc nhóm với Git.

---

## Tài liệu tham khảo

1. Spring Boot Reference Documentation, https://docs.spring.io/spring-boot/
2. Spring Security Reference, https://docs.spring.io/spring-security/reference/
3. Spring Data JPA Reference, https://docs.spring.io/spring-data/jpa/reference/
4. Hibernate ORM User Guide, https://hibernate.org/orm/documentation/
5. MySQL 8.0 Reference Manual: InnoDB Locking and Transaction Model, https://dev.mysql.com/doc/refman/8.0/en/innodb-locking-transaction-model.html
6. HikariCP, https://github.com/brettwooldridge/HikariCP
7. Bootstrap 5 Documentation, https://getbootstrap.com/docs/5.3/
8. VietQR Quick Link API, https://www.vietqr.io/danh-sach-api/link-tao-ma-nhanh
9. Elmasri R., Navathe S. B., *Fundamentals of Database Systems*, Pearson.

---

## Phụ lục

### Phụ lục A. Danh sách API

Mọi API (trừ đăng nhập, đăng ký, quên mật khẩu) yêu cầu đã đăng nhập. Cột "Vai trò" để trống = mọi vai trò, dữ liệu trả về tự lọc theo phạm vi người dùng.

<details>
<summary><b>Xác thực và tài khoản</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| POST | `/api/auth/login` | Công khai | Đăng nhập |
| POST | `/api/auth/register` | Công khai | Sinh viên tự đăng ký |
| POST | `/api/auth/forgot-password` | Công khai | Yêu cầu đặt lại mật khẩu |
| POST | `/api/auth/logout` | | Đăng xuất |
| GET | `/api/auth/me` | | Thông tin người đang đăng nhập |
| POST | `/api/auth/change-password` | | Đổi mật khẩu |
| GET | `/api/accounts`, `/api/accounts/page`, `/api/accounts/{id}` | ADMIN | Danh sách / chi tiết tài khoản |
| POST, PUT, DELETE | `/api/accounts`, `/api/accounts/{id}` | ADMIN | Tạo / sửa / xóa |
| POST | `/api/accounts/{id}/status`, `/role`, `/reset-password` | ADMIN | Khóa, đổi vai trò, đặt lại mật khẩu |
| POST | `/api/accounts/bulk` | ADMIN | Thao tác hàng loạt |
| GET | `/api/accounts/export` | ADMIN | Xuất CSV |
| GET, PUT | `/api/accounts/buildings`, `/staff-buildings`, `/{id}/buildings` | ADMIN | Phân tòa nhân viên |
| GET | `/api/staff-members` | ADMIN | Nhân viên và khối lượng việc |
</details>

<details>
<summary><b>Sinh viên, phòng, đăng ký</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| GET | `/api/students`, `/page`, `/residents` | STAFF, ADMIN | Danh sách sinh viên |
| GET, PUT | `/api/students/me` | STUDENT | Hồ sơ của tôi |
| GET | `/api/students/{id}` | | Chi tiết |
| POST, PUT, DELETE | `/api/students`, `/api/students/{id}` | STAFF | Thêm / sửa / ngừng |
| GET | `/api/rooms`, `/page`, `/available`, `/{id}`, `/{id}/availability` | | Phòng |
| POST, PUT, DELETE | `/api/rooms`, `/api/rooms/{id}`, `/{id}/status` | STAFF | Quản lý phòng |
| GET, PUT, DELETE | `/api/room-types` | ADMIN ghi | Bảng giá loại phòng |
| GET | `/api/registrations` | | Đơn đăng ký |
| POST | `/api/registrations`, `/{id}/cancel` | STUDENT | Gửi / hủy đăng ký |
| POST | `/api/registrations/{id}/approve`, `/reject` | STAFF | Duyệt / từ chối |
| GET | `/api/assignments` | | Lượt cư trú |
| POST | `/api/assignments`, `/transfer`, `/checkout` | STAFF | Xếp / chuyển / trả phòng |
</details>

<details>
<summary><b>Hợp đồng</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| GET | `/api/contracts`, `/page`, `/{id}` | | Danh sách / chi tiết |
| POST | `/api/contracts` | STAFF | Lập hợp đồng |
| PUT | `/api/contracts/{id}` | STAFF, ADMIN | Sửa nháp / điều chỉnh tiền phòng (ADMIN) |
| POST | `/api/contracts/{id}/sign`, `/extend` | STAFF | Ký / gia hạn |
| POST | `/api/contracts/{id}/terminate`, `/cancel` | ADMIN | Kết thúc / hủy (qua duyệt) |
| GET | `/api/contract-requests` | | Yêu cầu hợp đồng |
| POST | `/api/contract-requests/contract/{contractId}` | STUDENT | Xin gia hạn / chấm dứt |
| POST | `/api/contract-requests/{id}/approve`, `/reject` | STAFF | Xử lý |
| POST | `/api/contract-requests/{id}/withdraw` | STUDENT | Rút yêu cầu |
</details>

<details>
<summary><b>Điện nước, hóa đơn, thanh toán</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| GET | `/api/utility-readings`, `/previous` | STAFF, ADMIN | Chỉ số theo kỳ / chỉ số kỳ trước |
| POST | `/api/utility-readings` | STAFF, ADMIN | Ghi / điều chỉnh chỉ số |
| GET | `/api/invoices`, `/page`, `/{id}` | | Hóa đơn |
| GET | `/api/invoices/{id}/payment-qr` | | Mã VietQR |
| POST | `/api/invoices/generate` | STAFF | Lập hóa đơn kỳ |
| POST, DELETE | `/api/invoices/{id}/items`, `/items/{itemId}` | STAFF / ADMIN | Thêm / xóa khoản phí |
| POST | `/api/invoices/{id}/payments` | STAFF | Ghi nhận thanh toán |
| POST | `/api/invoices/{id}/claim-transfer` | STUDENT | Báo đã chuyển khoản |
| POST | `/api/invoices/{id}/confirm-transfer`, `/reject-transfer` | STAFF | Xác nhận / từ chối chuyển khoản |
| POST | `/api/invoices/{id}/cancel` | ADMIN | Hủy (qua duyệt) |
| GET, POST | `/api/fees/candidates`, `/api/fees/other` | STAFF | Phí khác |
| GET | `/api/payments`, `/api/payments/page` | | Lịch sử thanh toán |
</details>

<details>
<summary><b>Diện ưu tiên, sự cố, thiết bị, vi phạm</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| GET, PUT | `/api/priority-discounts`, `/{group}` | ADMIN ghi | Mức giảm theo diện |
| GET | `/api/priority-requests`, `/{id}/file` | | Minh chứng / tải file |
| POST, DELETE | `/api/priority-requests`, `/{id}` | STUDENT | Nộp (multipart) / rút |
| POST | `/api/priority-requests/{id}/approve`, `/reject` | STAFF | Xác nhận / từ chối |
| GET | `/api/maintenance-requests`, `/page`, `/{id}` | | Sự cố |
| POST | `/api/maintenance-requests`, `/{id}/cancel` | STUDENT | Báo / hủy sự cố |
| POST | `/api/maintenance-requests/{id}/accept`, `/reject`, `/progress`, `/resolve` | STAFF | Xử lý |
| POST | `/api/maintenance-requests/{id}/reassign` | ADMIN | Giao việc |
| GET | `/api/equipment`, `/page` | | Thiết bị |
| POST, PUT, DELETE | `/api/equipment`, `/{id}`, `/{id}/status` | STAFF | Quản lý thiết bị |
| GET | `/api/violations`, `/page` | | Vi phạm |
| POST, PUT, DELETE | `/api/violations`, `/{id}`, `/{id}/resolve` | STAFF | Quản lý vi phạm |
</details>

<details>
<summary><b>Đề xuất, thông báo, tổng quan, báo cáo, tra cứu</b></summary>

| Method | URL | Vai trò | Chức năng |
|---|---|---|---|
| GET | `/api/approvals` | STAFF, ADMIN | Danh sách đề xuất |
| GET | `/api/approvals/student-requests` | STAFF, ADMIN | Hộp việc cần xử lý |
| POST | `/api/approvals` | STAFF | Gửi đề xuất |
| POST | `/api/approvals/{id}/approve`, `/reject` | ADMIN | Duyệt / từ chối |
| DELETE | `/api/approvals/{id}` | STAFF | Rút đề xuất |
| GET | `/api/notifications`, `/unread-count` | | Thông báo |
| POST | `/api/notifications/{id}/read`, `/read-all` | | Đánh dấu đã đọc |
| GET | `/api/dashboard` | | Tổng quan theo vai trò |
| GET | `/api/reports/students`, `/rooms`, `/available-rooms` | STAFF, ADMIN | Báo cáo |
| GET | `/api/reports/finance` | ADMIN | Doanh thu và công nợ |
| GET | `/api/lookups/students`, `/rooms`, `/staff` | STAFF, ADMIN | Tra cứu nhanh |
| GET | `/api/lookups/my-residence` | STUDENT | Nơi ở của tôi |
</details>

### Phụ lục B. Tài liệu chi tiết

- [docs/README.md](docs/README.md): đặc tả yêu cầu ban đầu
- [docs/PHAN-QUYEN.md](docs/PHAN-QUYEN.md): bảng phân quyền chi tiết và thông báo theo sự kiện
- [docs/CHIU-TAI.md](docs/CHIU-TAI.md): kết quả đo tải
- [backend/README.md](backend/README.md): hướng dẫn kỹ thuật backend
- [database/README.md](database/README.md): hướng dẫn cơ sở dữ liệu

### Phụ lục C. Lịch sử phiên bản

| Pull Request | Nội dung |
|---|---|
| #1–#5 | Khung dự án, giao diện, tài khoản, sinh viên, phòng, đăng ký ở |
| #6 | Hợp đồng, thu phí, sự cố, báo cáo |
| #7 | Sửa 29 lỗi rà soát logic, phân quyền, giao diện |
| #8–#9 | Vi phạm, thiết bị, bảng giá, phân khu, đề xuất duyệt, thông báo, chịu tải |
| #10 | Diện ưu tiên, quên mật khẩu, hộp việc, kiểm thử đồng thời |