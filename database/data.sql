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

INSERT INTO room_assignments (contract_id, student_id, room_id, registration_id, assigned_by, start_date, end_date, status, reason, created_at) VALUES
(1, 1, 1, NULL, 2, '2026-09-01', NULL,         'ACTIVE', 'Phân phòng đầu năm học',           '2026-08-20 08:30:00'),
(3, 3, 1, NULL, 2, '2026-01-01', NULL,         'ACTIVE', 'Phân phòng học kỳ 2',              '2025-12-22 08:30:00'),
(2, 2, 3, NULL, 2, '2026-09-01', NULL,         'ACTIVE', 'Phân phòng đầu năm học',           '2026-08-20 08:45:00'),
(5, 5, 3, NULL, 2, '2026-12-01', NULL,         'ACTIVE', 'Phân phòng theo đăng ký',          '2026-12-01 09:30:00'),
(4, 6, 2, NULL, 1, '2025-09-01', '2026-06-30', 'ENDED',  'Trả phòng do hết hạn hợp đồng',    '2025-08-25 08:30:00');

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

-- Hồ sơ nhân viên
UPDATE accounts SET phone_number = '0988000001', position = 'Trưởng ban quản lý' WHERE username = 'admin';
UPDATE accounts SET phone_number = '0988000002', position = 'Cán bộ quản lý tòa A, B' WHERE username = 'staff';
UPDATE accounts SET phone_number = '0988000003', position = 'Kỹ thuật viên điện nước' WHERE username = 'kythuat';

-- Hồ sơ sinh viên bổ sung (quê quán, dân tộc, CCCD, diện ưu tiên)
UPDATE students SET hometown = 'Hà Nội',    ethnicity = 'Kinh', id_number = '001204001234' WHERE student_code = 'SV001';
UPDATE students SET hometown = 'Nam Định',  ethnicity = 'Kinh', id_number = '036304005678', priority_group = 'HO_NGHEO' WHERE student_code = 'SV002';
UPDATE students SET hometown = 'Thanh Hóa', ethnicity = 'Mường', id_number = '038203009012', priority_group = 'DAN_TOC_THIEU_SO' WHERE student_code = 'SV003';
UPDATE students SET hometown = 'Hải Phòng', ethnicity = 'Kinh' WHERE student_code = 'SV004';

-- Giá thuê theo loại phòng
INSERT INTO room_type_prices (room_type, monthly_price, description, updated_at) VALUES
('Tiêu chuẩn 4 người', 600000, 'Có điều hòa, vệ sinh khép kín', '2026-08-01 08:00:00'),
('Tiêu chuẩn 6 người', 450000, 'Quạt trần, vệ sinh khép kín',   '2026-08-01 08:00:00'),
('Phòng đôi',          900000, 'Phòng 2 người, có ban công',    '2026-08-01 08:00:00');

-- Thiết bị theo phòng
INSERT INTO equipment (equipment_code, name, room_id, quantity, unit_value, status, note, created_at, updated_at) VALUES
('TB-A101-01', 'Giường tầng',      1, 2, 2500000, 'GOOD',   NULL,                         '2026-08-01 08:00:00', '2026-08-01 08:00:00'),
('TB-A101-02', 'Điều hòa',         1, 1, 8000000, 'GOOD',   NULL,                         '2026-08-01 08:00:00', '2026-08-01 08:00:00'),
('TB-A101-03', 'Quạt trần',        1, 2, 600000,  'GOOD',   'Đã thay bạc đạn 18/11/2026', '2026-08-01 08:00:00', '2026-11-18 16:00:00'),
('TB-B201-01', 'Giường tầng',      3, 3, 2500000, 'GOOD',   NULL,                         '2026-08-01 08:00:00', '2026-08-01 08:00:00'),
('TB-B201-02', 'Vòi nước bồn rửa', 3, 1, 350000,  'BROKEN', 'Rò rỉ, đang chờ sửa',         '2026-08-01 08:00:00', '2026-11-28 09:00:00'),
('TB-KHO-01',  'Bóng đèn LED',     NULL, 20, 80000, 'GOOD', 'Tồn kho',                    '2026-08-01 08:00:00', '2026-08-01 08:00:00');

-- Vi phạm nội quy
INSERT INTO violations (violation_code, student_id, violation_date, rule_violated, description, penalty, status, recorded_by, resolved_by, resolution_note, resolved_at, created_at) VALUES
('VP261020-0001', 3, '2026-10-20', 'Về ký túc xá sau giờ quy định', 'Về lúc 23h45, quá giờ đóng cửa', 'Nhắc nhở lần 1', 'RESOLVED', 2, 2, 'Sinh viên đã ký cam kết', '2026-10-21 08:00:00', '2026-10-20 23:50:00'),
('VP261205-0002', 2, '2026-12-05', 'Sử dụng thiết bị điện công suất lớn', 'Dùng bếp điện trong phòng', 'Thu giữ thiết bị, cảnh cáo', 'PENDING', 2, NULL, NULL, NULL, '2026-12-05 20:00:00');

INSERT INTO priority_discounts (priority_group, discount_percent) VALUES
('CHINH_SACH', 50),
('CON_NGUOI_CO_CONG', 50),
('VUNG_KHO_KHAN', 30),
('DAN_TOC_THIEU_SO', 30),
('MO_COI', 50),
('HO_NGHEO', 30),
('DOI_XUNG_KICH', 10);
