INSERT INTO accounts (username, password_hash, full_name, role, status, created_at) VALUES
('admin',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Quản trị viên',   'ADMIN',   'ACTIVE', '2026-08-01 08:00:00'),
('staff',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Nguyễn Thị Lan',  'STAFF',   'ACTIVE', '2026-08-01 08:00:00'),
('kythuat', '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Trần Văn Kỹ',     'STAFF',   'ACTIVE', '2026-08-01 08:00:00'),
('sv001',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Nguyễn Văn An',   'STUDENT', 'ACTIVE', '2026-08-15 08:00:00'),
('sv002',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Trần Thị Bình',   'STUDENT', 'ACTIVE', '2026-08-15 08:00:00'),
('sv003',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Lê Hoàng Cường',  'STUDENT', 'ACTIVE', '2026-08-15 08:00:00'),
('sv005',   '$2a$10$MHvzjaUSzjLveakj6RUjHeDolA6jfedg5Vwb.cxZtdkDLsdjMjKYC', 'Võ Thu Hà',       'STUDENT', 'ACTIVE', '2026-11-20 08:00:00');

INSERT INTO students (student_code, full_name, date_of_birth, gender, phone_number, email, class_name, faculty, address, status, account_id, created_at, updated_at) VALUES
('SV001', 'Nguyễn Văn An',  '2004-03-12', 'Nam', '0901234567', 'an@student.edu.vn',    'CNTT01', 'CNTT',      'Hà Nội',     'ACTIVE', 4,    '2026-08-15 08:00:00', '2026-08-15 08:00:00'),
('SV002', 'Trần Thị Bình',  '2004-07-21', 'Nữ',  '0912345678', 'binh@student.edu.vn',  'KT02',   'Kinh tế',   'Nam Định',   'ACTIVE', 5,    '2026-08-15 08:00:00', '2026-08-15 08:00:00'),
('SV003', 'Lê Hoàng Cường', '2003-11-02', 'Nam', '0923456789', 'cuong@student.edu.vn', 'CK01',   'Cơ khí',    'Thanh Hóa',  'ACTIVE', 6,    '2025-12-20 08:00:00', '2025-12-20 08:00:00'),
('SV004', 'Phạm Minh Dũng', '2005-01-30', 'Nam', '0934567890', 'dung@student.edu.vn',  'CNTT02', 'CNTT',      'Hải Phòng',  'ACTIVE', NULL, '2026-10-01 08:00:00', '2026-10-01 08:00:00'),
('SV005', 'Võ Thu Hà',      '2004-09-09', 'Nữ',  '0945678901', 'ha@student.edu.vn',    'NN01',   'Ngoại ngữ', 'Nghệ An',    'ACTIVE', 7,    '2026-11-20 08:00:00', '2026-11-20 08:00:00'),
('SV006', 'Đỗ Minh Khôi',   '2003-05-17', 'Nam', '0956789012', 'khoi@student.edu.vn',  'CNTT01', 'CNTT',      'Bắc Ninh',   'ACTIVE', NULL, '2025-08-20 08:00:00', '2026-07-01 08:00:00');

INSERT INTO rooms (room_code, room_name, building, room_type, floor_number, capacity, status, description, created_at, updated_at) VALUES
('A101', 'Phòng A101', 'A', 'Tiêu chuẩn 4 người', 1, 4, 'OCCUPIED',    'Tòa A, có điều hòa',           '2025-08-01 08:00:00', '2026-09-01 08:00:00'),
('A102', 'Phòng A102', 'A', 'Tiêu chuẩn 4 người', 1, 4, 'EMPTY',       'Tòa A, có điều hòa',           '2025-08-01 08:00:00', '2026-07-01 08:00:00'),
('B201', 'Phòng B201', 'B', 'Tiêu chuẩn 6 người', 2, 6, 'OCCUPIED',    'Tòa B, quạt trần',             '2025-08-01 08:00:00', '2026-09-01 08:00:00'),
('B202', 'Phòng B202', 'B', 'Tiêu chuẩn 6 người', 2, 6, 'MAINTENANCE', 'Tòa B, đang sửa hệ thống nước', '2025-08-01 08:00:00', '2026-11-10 08:00:00'),
('C301', 'Phòng C301', 'C', 'Phòng đôi',          3, 2, 'EMPTY',       'Tòa C, phòng đôi có ban công', '2025-08-01 08:00:00', '2025-08-01 08:00:00');

INSERT INTO contracts (contract_code, student_id, start_date, end_date, signed_at, monthly_fee, status, terminated_at, terminated_reason, created_by, created_at, updated_at) VALUES
('HD2026-0001', 1, '2026-09-01', '2027-06-30', '2026-08-25 09:00:00', 600000, 'ACTIVE',  NULL, NULL, 2, '2026-08-20 09:00:00', '2026-09-01 00:05:00'),
('HD2026-0002', 2, '2026-09-01', '2027-06-30', '2026-08-26 10:00:00', 450000, 'ACTIVE',  NULL, NULL, 2, '2026-08-20 09:30:00', '2026-09-01 00:05:00'),
('HD2026-0003', 3, '2026-01-01', '2026-12-31', '2025-12-28 14:00:00', 600000, 'ACTIVE',  NULL, NULL, 2, '2025-12-22 09:00:00', '2026-01-01 00:05:00'),
('HD2025-0004', 6, '2025-09-01', '2026-06-30', '2025-08-28 09:00:00', 600000, 'EXPIRED', NULL, NULL, 1, '2025-08-25 09:00:00', '2026-07-01 00:05:00'),
('HD2026-0005', 5, '2026-12-15', '2027-06-30', NULL,                  450000, 'DRAFT',   NULL, NULL, 2, '2026-12-01 10:00:00', '2026-12-01 10:00:00');

INSERT INTO contract_history (contract_id, action, old_value, new_value, note, changed_by, created_at) VALUES
(1, 'CREATE',   NULL,      'Mã HD2026-0001; 2026-09-01 → 2027-06-30; tiền phòng 600000', 'Tạo hợp đồng bản nháp', 2,    '2026-08-20 09:00:00'),
(1, 'SIGN',     NULL,      NULL,                                                        'Hai bên xác nhận ký kết', 2,  '2026-08-25 09:00:00'),
(1, 'ACTIVATE', 'DRAFT',   'ACTIVE',                                                    'Đến ngày hiệu lực',       NULL, '2026-09-01 00:05:00'),
(2, 'CREATE',   NULL,      'Mã HD2026-0002; 2026-09-01 → 2027-06-30; tiền phòng 450000', 'Tạo hợp đồng bản nháp', 2,    '2026-08-20 09:30:00'),
(2, 'SIGN',     NULL,      NULL,                                                        'Hai bên xác nhận ký kết', 2,  '2026-08-26 10:00:00'),
(2, 'ACTIVATE', 'DRAFT',   'ACTIVE',                                                    'Đến ngày hiệu lực',       NULL, '2026-09-01 00:05:00'),
(3, 'CREATE',   NULL,      'Mã HD2026-0003; 2026-01-01 → 2026-06-30; tiền phòng 600000', 'Tạo hợp đồng bản nháp', 2,    '2025-12-22 09:00:00'),
(3, 'SIGN',     NULL,      NULL,                                                        'Hai bên xác nhận ký kết', 2,  '2025-12-28 14:00:00'),
(3, 'ACTIVATE', 'DRAFT',   'ACTIVE',                                                    'Đến ngày hiệu lực',       NULL, '2026-01-01 00:05:00'),
(3, 'EXTEND',   '2026-06-30', '2026-12-31',                                             'Sinh viên đề nghị gia hạn học kỳ 1', 2, '2026-06-20 15:00:00'),
(4, 'CREATE',   NULL,      'Mã HD2025-0004; 2025-09-01 → 2026-06-30; tiền phòng 600000', 'Tạo hợp đồng bản nháp', 1,    '2025-08-25 09:00:00'),
(4, 'SIGN',     NULL,      NULL,                                                        'Hai bên xác nhận ký kết', 1,  '2025-08-28 09:00:00'),
(4, 'ACTIVATE', 'DRAFT',   'ACTIVE',                                                    'Đến ngày hiệu lực',       NULL, '2025-09-01 00:05:00'),
(4, 'EXPIRE',   'ACTIVE',  'EXPIRED',                                                   'Hết thời hạn hợp đồng',   NULL, '2026-07-01 00:05:00'),
(5, 'CREATE',   NULL,      'Mã HD2026-0005; 2026-12-15 → 2027-06-30; tiền phòng 450000', 'Tạo hợp đồng bản nháp', 2,    '2026-12-01 10:00:00');

INSERT INTO room_registrations (student_id, preferred_room_id, status, registered_at, reviewed_by, reviewed_at, rejection_reason) VALUES
(5, 3, 'APPROVED', '2026-11-28 09:00:00', 2, '2026-12-01 09:30:00', NULL),
(6, 2, 'APPROVED', '2025-08-22 10:00:00', 1, '2025-08-25 08:30:00', NULL);

INSERT INTO room_assignments (contract_id, student_id, room_id, registration_id, assigned_by, start_date, end_date, status, reason, created_at) VALUES
(1, 1, 1, NULL, 2, '2026-09-01', NULL,         'ACTIVE', 'Phân phòng đầu năm học',           '2026-08-20 08:30:00'),
(3, 3, 1, NULL, 2, '2026-01-01', NULL,         'ACTIVE', 'Phân phòng học kỳ 2',              '2025-12-22 08:30:00'),
(2, 2, 3, NULL, 2, '2026-09-01', NULL,         'ACTIVE', 'Phân phòng đầu năm học',           '2026-08-20 08:45:00'),
(5, 5, 3, 1,    2, '2026-12-01', NULL,         'ACTIVE', 'Phân phòng theo đăng ký',          '2026-12-01 09:30:00'),
(4, 6, 2, 2,    1, '2025-09-01', '2026-06-30', 'ENDED',  'Trả phòng do hết hạn hợp đồng',    '2025-08-25 08:30:00');

INSERT INTO utility_readings (room_id, utility_type, billing_period, previous_index, current_index, unit_price, recorded_by, created_at) VALUES
(1, 'ELECTRICITY', '2026-10', 1100, 1200, 2000,  2, '2026-10-31 17:00:00'),
(1, 'WATER',       '2026-10', 288,  300,  10000, 2, '2026-10-31 17:05:00'),
(3, 'ELECTRICITY', '2026-10', 1930, 2000, 2000,  2, '2026-10-31 17:10:00'),
(3, 'WATER',       '2026-10', 492,  500,  10000, 2, '2026-10-31 17:15:00'),
(1, 'ELECTRICITY', '2026-11', 1200, 1300, 2000,  2, '2026-11-30 17:00:00'),
(1, 'WATER',       '2026-11', 300,  312,  10000, 2, '2026-11-30 17:05:00'),
(3, 'ELECTRICITY', '2026-11', 2000, 2080, 2000,  2, '2026-11-30 17:10:00'),
(3, 'WATER',       '2026-11', 500,  510,  10000, 2, '2026-11-30 17:15:00');

INSERT INTO invoices (invoice_code, student_id, contract_id, billing_period, total_amount, due_date, status, created_by, created_at, updated_at) VALUES
('INV202610-0001', 1, 1, '2026-10', 760000, '2026-11-10', 'PAID',           2, '2026-11-01 08:00:00', '2026-11-05 10:00:00'),
('INV202610-0002', 2, 2, '2026-10', 670000, '2026-11-10', 'PAID',           2, '2026-11-01 08:00:00', '2026-11-06 10:00:00'),
('INV202610-0003', 3, 3, '2026-10', 760000, '2026-11-10', 'PAID',           2, '2026-11-01 08:00:00', '2026-11-09 10:00:00'),
('INV202611-0001', 1, 1, '2026-11', 780000, '2026-12-10', 'PARTIALLY_PAID', 2, '2026-12-01 08:00:00', '2026-12-02 10:00:00'),
('INV202611-0002', 2, 2, '2026-11', 730000, '2026-12-10', 'PAID',           2, '2026-12-01 08:00:00', '2026-12-03 10:00:00'),
('INV202611-0003', 3, 3, '2026-11', 780000, '2026-12-05', 'UNPAID',         2, '2026-12-01 08:00:00', '2026-12-01 08:00:00');

INSERT INTO invoice_items (invoice_id, fee_type, description, quantity, unit_price, amount) VALUES
(1, 'ROOM',        'Tiền phòng tháng 10/2026',                                       1,   600000, 600000),
(1, 'ELECTRICITY', 'Tiền điện phòng A101 tháng 10/2026 (100 kWh, chia đều 2 người)', 50,  2000,   100000),
(1, 'WATER',       'Tiền nước phòng A101 tháng 10/2026 (12 m³, chia đều 2 người)',   6,   10000,  60000),
(2, 'ROOM',        'Tiền phòng tháng 10/2026',                                       1,   450000, 450000),
(2, 'ELECTRICITY', 'Tiền điện phòng B201 tháng 10/2026 (70 kWh, chia đều 1 người)',  70,  2000,   140000),
(2, 'WATER',       'Tiền nước phòng B201 tháng 10/2026 (8 m³, chia đều 1 người)',    8,   10000,  80000),
(3, 'ROOM',        'Tiền phòng tháng 10/2026',                                       1,   600000, 600000),
(3, 'ELECTRICITY', 'Tiền điện phòng A101 tháng 10/2026 (100 kWh, chia đều 2 người)', 50,  2000,   100000),
(3, 'WATER',       'Tiền nước phòng A101 tháng 10/2026 (12 m³, chia đều 2 người)',   6,   10000,  60000),
(4, 'ROOM',        'Tiền phòng tháng 11/2026',                                       1,   600000, 600000),
(4, 'ELECTRICITY', 'Tiền điện phòng A101 tháng 11/2026 (100 kWh, chia đều 2 người)', 50,  2000,   100000),
(4, 'WATER',       'Tiền nước phòng A101 tháng 11/2026 (12 m³, chia đều 2 người)',   6,   10000,  60000),
(4, 'OTHER',       'Phí vệ sinh',                                                    1,   20000,  20000),
(5, 'ROOM',        'Tiền phòng tháng 11/2026',                                       1,   450000, 450000),
(5, 'ELECTRICITY', 'Tiền điện phòng B201 tháng 11/2026 (80 kWh, chia đều 1 người)',  80,  2000,   160000),
(5, 'WATER',       'Tiền nước phòng B201 tháng 11/2026 (10 m³, chia đều 1 người)',   10,  10000,  100000),
(5, 'OTHER',       'Phí vệ sinh',                                                    1,   20000,  20000),
(6, 'ROOM',        'Tiền phòng tháng 11/2026',                                       1,   600000, 600000),
(6, 'ELECTRICITY', 'Tiền điện phòng A101 tháng 11/2026 (100 kWh, chia đều 2 người)', 50,  2000,   100000),
(6, 'WATER',       'Tiền nước phòng A101 tháng 11/2026 (12 m³, chia đều 2 người)',   6,   10000,  60000),
(6, 'OTHER',       'Phí vệ sinh',                                                    1,   20000,  20000);

INSERT INTO payments (invoice_id, amount, payment_method, paid_at, recorded_by, transaction_code, created_at) VALUES
(1, 760000, 'CASH',          '2026-11-05 10:00:00', 2, NULL,            '2026-11-05 10:00:00'),
(2, 670000, 'BANK_TRANSFER', '2026-11-06 10:00:00', 2, 'FT26110600123', '2026-11-06 10:00:00'),
(3, 760000, 'CASH',          '2026-11-09 10:00:00', 2, NULL,            '2026-11-09 10:00:00'),
(4, 400000, 'CASH',          '2026-12-02 10:00:00', 2, NULL,            '2026-12-02 10:00:00'),
(5, 730000, 'BANK_TRANSFER', '2026-12-03 10:00:00', 2, 'FT26120300456', '2026-12-03 10:00:00');

INSERT INTO maintenance_requests (request_code, student_id, room_id, title, category, description, image_url, priority, status, assigned_to, resolution_note, rejection_reason, resolved_at, created_at, updated_at) VALUES
('YC261115-0001', 3, 1, 'Quạt trần kêu to',       'EQUIPMENT',  'Quạt trần phòng A101 kêu to khi bật số 3',       NULL, 'MEDIUM', 'RESOLVED',    3,    'Đã thay bạc đạn quạt, chạy êm', NULL, '2026-11-18 16:00:00', '2026-11-15 20:00:00', '2026-11-18 16:00:00'),
('YC261128-0002', 2, 3, 'Rò rỉ nước nhà vệ sinh', 'PLUMBING',   'Vòi nước bồn rửa nhà vệ sinh bị rò liên tục',    NULL, 'HIGH',   'IN_PROGRESS', 3,    NULL,                            NULL, NULL,                  '2026-11-28 07:30:00', '2026-11-29 09:00:00'),
('YC261204-0003', 1, 1, 'Hỏng bóng đèn',          'ELECTRICAL', 'Đèn trần phòng không sáng từ tối qua',           NULL, NULL,     'PENDING',     NULL, NULL,                            NULL, NULL,                  '2026-12-04 21:15:00', '2026-12-04 21:15:00');

INSERT INTO maintenance_request_history (request_id, updated_by, old_status, new_status, note, created_at) VALUES
(1, 6, NULL,          'PENDING',     'Sinh viên gửi yêu cầu',                                       '2026-11-15 20:00:00'),
(1, 2, 'PENDING',     'IN_PROGRESS', 'Tiếp nhận, ưu tiên MEDIUM, phân công Trần Văn Kỹ',            '2026-11-16 08:30:00'),
(1, 3, 'IN_PROGRESS', 'IN_PROGRESS', 'Đã kiểm tra, cần thay bạc đạn, chờ vật tư',                   '2026-11-16 15:00:00'),
(1, 3, 'IN_PROGRESS', 'RESOLVED',    'Đã thay bạc đạn quạt, chạy êm',                               '2026-11-18 16:00:00'),
(2, 5, NULL,          'PENDING',     'Sinh viên gửi yêu cầu',                                       '2026-11-28 07:30:00'),
(2, 2, 'PENDING',     'IN_PROGRESS', 'Tiếp nhận, ưu tiên HIGH, phân công Trần Văn Kỹ',              '2026-11-28 09:00:00'),
(2, 3, 'IN_PROGRESS', 'IN_PROGRESS', 'Đã khóa van tạm thời, đặt mua vòi mới',                       '2026-11-29 09:00:00'),
(3, 4, NULL,          'PENDING',     'Sinh viên gửi yêu cầu',                                       '2026-12-04 21:15:00');

-- Nhân viên "staff" phụ trách tòa A và B; "kythuat" không giới hạn (phụ trách tất cả các tòa).
INSERT INTO staff_buildings (account_id, building) VALUES
(2, 'A'),
(2, 'B');

-- Dữ liệu lịch sử mẫu cho đề xuất duyệt, yêu cầu hợp đồng và thông báo (đã xử lý / đã đọc để không làm lệch bộ đếm kiểm thử).
INSERT INTO approval_requests (action_type, target_id, target_label, payload, reason, status, requested_by, reviewed_by, review_note, created_at, reviewed_at) VALUES
('CONTRACT_CANCEL', 4, 'HD2025-0004 (SV006)', NULL, 'Kiểm tra đề xuất hủy bản nháp trước khi kích hoạt', 'REJECTED', 3, 1, 'Sinh viên xác nhận tiếp tục ký hợp đồng', '2025-08-27 09:00:00', '2025-08-27 11:00:00');

INSERT INTO contract_requests (contract_id, request_type, requested_date, reason, status, requested_by, handled_by, handle_note, approval_id, created_at, handled_at) VALUES
(3, 'EXTEND', '2026-12-31', 'Sinh viên đề nghị gia hạn học kỳ 1', 'APPROVED', 6, 2, 'Đã duyệt gia hạn đến 31/12/2026', NULL, '2026-06-18 10:00:00', '2026-06-20 15:00:00');

INSERT INTO notifications (account_id, type, title, message, link, is_read, created_at) VALUES
(1, 'SYSTEM_READY',       'Khởi tạo dữ liệu mẫu KTX',  'Hệ thống đã sẵn sàng với 5 phòng và 6 hồ sơ sinh viên', 'dashboard.html', TRUE, '2026-09-01 08:00:00'),
(4, 'CONTRACT_SIGNED',    'Hợp đồng HD2026-0001 đã có hiệu lực', 'Thời hạn 01/09/2026 – 30/06/2027 tại phòng A101', 'contracts.html?id=1', TRUE, '2026-09-01 08:05:00'),
(7, 'REGISTRATION_APPROVED', 'Đăng ký ở đã được duyệt', 'Bạn được xếp vào phòng B201 từ ngày 01/12/2026', 'registrations.html?tab=assignments', TRUE, '2026-12-01 09:30:00');
