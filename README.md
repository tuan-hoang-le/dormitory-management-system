# Hệ thống quản lý ký túc xá

Bootstrap + Spring Boot 3 (Java 17) + MySQL, REST API. Backend phục vụ luôn giao diện trong `frontend/`.

## Kiến trúc

```
Trình duyệt (frontend/)                      Backend Spring Boot (backend/)                         MySQL
┌──────────────────────────┐   REST + cookie  ┌───────────────────────────────────────────────┐  ┌──────────┐
│ pages/*.js  (mỗi trang)  │ ───────────────► │ 1. SecurityConfig: đăng nhập, vai trò theo URL │  │ schema   │
│ permissions.js (bảng     │  X-Account-Id    │    + chặn tab hiển thị sai tài khoản           │  │ .sql     │
│   phân quyền duy nhất)   │                  │ 2. @PreAuthorize: vai trò theo thao tác        │─►│          │
│ layout.js (menu theo     │ ◄─────────────── │ 3. StaffScope: nhân viên chỉ trong tòa được giao│  │          │
│   quyền) · http.js · ui.js│   JSON           │ 4. Service: sinh viên chỉ dữ liệu của mình,    │  │          │
└──────────────────────────┘                  │    quy tắc nghiệp vụ (mỗi quy tắc ở MỘT chỗ)   │  └──────────┘
                                              │ ApprovalService: đề xuất → duyệt → gọi lại     │
                                              │    đúng nghiệp vụ gốc                          │
                                              └───────────────────────────────────────────────┘
```

- **Một nguồn dữ liệu:** mọi trang đều gọi backend; không còn dữ liệu giả trong trình duyệt.
- **Một bảng phân quyền:** `frontend/assets/js/permissions.js` khớp 1-1 với kiểm tra ở backend; giao diện chỉ ẩn/hiện, backend luôn chặn lại khi gọi sai quyền. Chi tiết: [docs/PHAN-QUYEN.md](docs/PHAN-QUYEN.md).
- **Không trùng quy tắc:** luồng đề xuất – duyệt không viết lại nghiệp vụ mà gọi đúng hàm gốc (kết thúc hợp đồng vẫn kiểm tra công nợ…).

```
.
├── frontend/            HTML + Bootstrap; assets/js: http.js, ui.js, permissions.js, layout.js, pages/*.js
├── backend/             Spring Boot: auth, student, room, registration, contract, billing, maintenance,
│                        report, approval, dashboard, security (StaffScope, LoginAttemptGuard)
├── database/            schema.sql, data.sql, migrations/ (nâng cấp database đã có)
├── tools/load-test.mjs  Đo chịu tải
└── docs/                PHAN-QUYEN.md, CHIU-TAI.md
```

## Chạy dự án

Cần: JDK 17, MySQL/MariaDB (ví dụ XAMPP) chạy ở `localhost:3306`, user `root`.

**Lần đầu (database mới):**

```powershell
cd backend; $env:DB_INIT="always"; .\mvnw.cmd spring-boot:run
```

**Những lần sau:** bỏ `DB_INIT` (nếu để `always`, `schema.sql` sẽ báo bảng đã tồn tại):

```powershell
cd backend; .\mvnw.cmd spring-boot:run
```

**Đã có database từ phiên bản trước** (do backend dùng `ddl-auto: validate`, cần chạy đủ cả 3 file migration theo đúng thứ tự):

```powershell
cmd /c "C:\xampp\mysql\bin\mysql.exe -u root dormitory_db < database\migrations\2026-12-12_phan-khu_de-xuat-duyet.sql"
cmd /c "C:\xampp\mysql\bin\mysql.exe -u root dormitory_db < database\migrations\2026-12-12_thong-bao.sql"
cmd /c "C:\xampp\mysql\bin\mysql.exe -u root dormitory_db < database\migrations\2026-12-13_yeu-cau-hop-dong_xac-nhan-chuyen-khoan.sql"
```

Mở http://localhost:8080 · Tài khoản mẫu (mật khẩu `123456`):

| Tài khoản | Vai trò | Ghi chú |
|---|---|---|
| `admin` | Quản trị viên | Toàn quyền, duyệt đề xuất |
| `staff` | Nhân viên | Phụ trách **tòa A, B** |
| `kythuat` | Nhân viên | Chưa giao tòa = phụ trách tất cả |
| `sv001`, `sv002`, `sv003`, `sv005` | Sinh viên | Sinh viên mới tự đăng ký ở `register.html` |

Biến môi trường hữu ích: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE`, `TOMCAT_MAX_THREADS`,
`BANK_BIN`, `BANK_NAME`, `BANK_ACCOUNT_NO`, `BANK_ACCOUNT_NAME`.

> **Lưu ý VietQR:** `BANK_ACCOUNT_NO` mặc định là `0000000000` (tài khoản mẫu trong `application.yml`). Khi demo hoặc triển khai thật, **bắt buộc** đặt biến môi trường `BANK_ACCOUNT_NO` (và `BANK_BIN`, `BANK_NAME`, `BANK_ACCOUNT_NAME`) bằng số tài khoản nhận tiền thật.

## Kiểm thử

```powershell
cd backend; .\mvnw.cmd test
```

```powershell
node tools/load-test.mjs 2000
```

Kết quả đo tải và giới hạn: [docs/CHIU-TAI.md](docs/CHIU-TAI.md).
