-- Nâng cấp database đã có: theo báo cáo phân tích thiết kế (vi phạm, thiết bị, hồ sơ sinh viên + diện ưu tiên,
-- giá theo loại phòng, hồ sơ nhân viên). Chạy một lần: mysql -u root dormitory_db < 2026-12-13_vi-pham_thiet-bi_uu-tien_gia-phong.sql

ALTER TABLE students ADD COLUMN hometown VARCHAR(255) NULL, ADD COLUMN ethnicity VARCHAR(50) NULL,
    ADD COLUMN id_number VARCHAR(20) NULL, ADD COLUMN priority_group VARCHAR(30) NULL;
ALTER TABLE accounts ADD COLUMN phone_number VARCHAR(20) NULL, ADD COLUMN position VARCHAR(100) NULL;

-- Giá thuê theo loại phòng (quản trị viên cấu hình); hợp đồng mới mặc định lấy giá của loại phòng sinh viên đang ở.
CREATE TABLE room_type_prices (
    room_type      VARCHAR(50)   NOT NULL PRIMARY KEY,
    monthly_price  DECIMAL(15,2) NOT NULL,
    description    VARCHAR(255)  NULL,
    updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_room_type_prices_price CHECK (monthly_price >= 0)
);

-- Vi phạm nội quy của sinh viên (nhân viên ghi nhận, sinh viên tra cứu của mình).
CREATE TABLE violations (
    violation_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    violation_code  VARCHAR(30)   NOT NULL,
    student_id      BIGINT        NOT NULL,
    violation_date  DATE          NOT NULL,
    rule_violated   VARCHAR(200)  NOT NULL,
    description     VARCHAR(1000) NULL,
    penalty         VARCHAR(255)  NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    recorded_by     BIGINT        NOT NULL,
    resolved_by     BIGINT        NULL,
    resolution_note VARCHAR(1000) NULL,
    resolved_at     DATETIME      NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_violations_code UNIQUE (violation_code),
    CONSTRAINT ck_violations_status CHECK (status IN ('PENDING', 'RESOLVED')),
    CONSTRAINT fk_violations_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_violations_recorded_by FOREIGN KEY (recorded_by) REFERENCES accounts (account_id),
    CONSTRAINT fk_violations_resolved_by FOREIGN KEY (resolved_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_violations_student ON violations (student_id, violation_date);

-- Thiết bị, vật tư: phân bổ về phòng (room_id) hoặc còn trong kho (room_id NULL).
CREATE TABLE equipment (
    equipment_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_code  VARCHAR(30)   NOT NULL,
    name            VARCHAR(100)  NOT NULL,
    room_id         BIGINT        NULL,
    quantity        INT           NOT NULL DEFAULT 1,
    unit_value      DECIMAL(15,2) NOT NULL DEFAULT 0,
    status          VARCHAR(20)   NOT NULL DEFAULT 'GOOD',
    note            VARCHAR(500)  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_equipment_code UNIQUE (equipment_code),
    CONSTRAINT ck_equipment_quantity CHECK (quantity >= 0 AND unit_value >= 0),
    CONSTRAINT ck_equipment_status CHECK (status IN ('GOOD', 'BROKEN', 'REPAIRING', 'LIQUIDATED')),
    CONSTRAINT fk_equipment_room FOREIGN KEY (room_id) REFERENCES rooms (room_id)
);

CREATE INDEX idx_equipment_room ON equipment (room_id);

-- Dữ liệu mẫu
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

-- (Thiết bị và vi phạm mẫu chỉ có trong data.sql cho database mới.)
