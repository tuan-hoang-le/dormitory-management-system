# Hệ thống quản lý ký túc xá

Cây thư mục dự án (theo `tailieu.docx`: Bootstrap + Spring Boot + MySQL + REST API).

```
.
├── frontend/                 # (Front-end) HTML, CSS, JS, Bootstrap
│   ├── index.html            # Chuyển hướng sang đăng nhập
│   ├── login.html            # Đăng nhập (4.1)
│   ├── dashboard.html        # Tổng quan theo vai trò
│   ├── students.html         # Quản lý sinh viên (4.2)
│   ├── rooms.html            # Quản lý phòng (4.3)
│   ├── registrations.html    # Đăng ký & phân phòng (4.4)
│   ├── contracts.html        # Hợp đồng (4.5)
│   ├── payments.html         # Thu phí (4.6)
│   ├── requests.html         # Sự cố & yêu cầu (4.7)
│   ├── reports.html          # Thống kê & báo cáo (4.8)
│   ├── accounts.html         # Tài khoản & phân quyền (admin)
│   └── assets/
│       ├── css/style.css
│       └── js/
│           ├── api.js        # Lớp dữ liệu (mock localStorage -> thay bằng fetch REST)
│           ├── layout.js     # Auth + sidebar/topbar theo vai trò
│           ├── crud.js       # Bảng CRUD dùng chung
│           └── pages/*.js    # Logic từng trang
├── backend/                  # (Backend) Java Spring Boot - controller/service/repository/entity
├── database/                 # (DB) schema.sql, data.sql cho MySQL
├── docs/                     # Tài liệu, ERD
├── tailieu.docx
└── README.md
```

## Chạy frontend
Mở `frontend/login.html` (hoặc `npx serve frontend`).
Tài khoản demo (mật khẩu `123456`): `admin`, `staff`, `sv001`.

## Nối backend
Chỉ cần thay thân các hàm trong `API` ([api.js](frontend/assets/js/api.js)) bằng `fetch('/api/<entity>')`.
