CREATE TABLE accounts (
    account_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(50)  NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at  DATETIME     NULL,
    phone_number   VARCHAR(20)  NULL,
    position       VARCHAR(100) NULL,
    CONSTRAINT uk_accounts_username UNIQUE (username),
    CONSTRAINT ck_accounts_role CHECK (role IN ('STUDENT', 'STAFF', 'ADMIN')),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE', 'LOCKED'))
);

CREATE TABLE students (
    student_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_code   VARCHAR(20)  NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    date_of_birth  DATE         NULL,
    gender         VARCHAR(10)  NULL,
    phone_number   VARCHAR(20)  NULL,
    email          VARCHAR(100) NULL,
    class_name     VARCHAR(50)  NULL,
    faculty        VARCHAR(100) NULL,
    address        VARCHAR(255) NULL,
    hometown       VARCHAR(255) NULL,
    ethnicity      VARCHAR(50)  NULL,
    id_number      VARCHAR(20)  NULL,
    priority_group VARCHAR(30)  NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    account_id     BIGINT       NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_students_code UNIQUE (student_code),
    CONSTRAINT uk_students_account UNIQUE (account_id),
    CONSTRAINT ck_students_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT fk_students_account FOREIGN KEY (account_id) REFERENCES accounts (account_id)
);

CREATE TABLE rooms (
    room_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_code     VARCHAR(20)   NOT NULL,
    room_name     VARCHAR(100)  NULL,
    building      VARCHAR(20)   NOT NULL,
    room_type     VARCHAR(50)   NULL,
    floor_number  INT           NULL,
    capacity      INT           NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'EMPTY',
    description   VARCHAR(1000) NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rooms_code UNIQUE (room_code),
    CONSTRAINT ck_rooms_capacity CHECK (capacity > 0),
    CONSTRAINT ck_rooms_status CHECK (status IN ('EMPTY', 'OCCUPIED', 'MAINTENANCE', 'INACTIVE'))
);

CREATE TABLE room_registrations (
    registration_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id         BIGINT       NOT NULL,
    preferred_room_id  BIGINT       NULL,
    status             VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    registered_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by        BIGINT       NULL,
    reviewed_at        DATETIME     NULL,
    rejection_reason   VARCHAR(500) NULL,
    CONSTRAINT ck_registrations_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT fk_registrations_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_registrations_room FOREIGN KEY (preferred_room_id) REFERENCES rooms (room_id),
    CONSTRAINT fk_registrations_reviewer FOREIGN KEY (reviewed_by) REFERENCES accounts (account_id)
);

CREATE TABLE contracts (
    contract_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_code      VARCHAR(30)   NOT NULL,
    student_id         BIGINT        NOT NULL,
    start_date         DATE          NOT NULL,
    end_date           DATE          NOT NULL,
    signed_at          DATETIME      NULL,
    monthly_fee        DECIMAL(15,2) NOT NULL,
    status             VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    terminated_at      DATETIME      NULL,
    terminated_reason  VARCHAR(500)  NULL,
    created_by         BIGINT        NOT NULL,
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_contracts_code UNIQUE (contract_code),
    CONSTRAINT ck_contracts_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_contracts_fee CHECK (monthly_fee >= 0),
    CONSTRAINT ck_contracts_status CHECK (status IN ('DRAFT', 'ACTIVE', 'EXPIRED', 'TERMINATED', 'CANCELLED')),
    CONSTRAINT fk_contracts_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_contracts_creator FOREIGN KEY (created_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_contracts_student_status ON contracts (student_id, status);
CREATE INDEX idx_contracts_end_date ON contracts (end_date);

CREATE TABLE contract_history (
    history_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id  BIGINT       NOT NULL,
    action       VARCHAR(20)  NOT NULL,
    old_value    VARCHAR(500) NULL,
    new_value    VARCHAR(500) NULL,
    note         VARCHAR(500) NULL,
    changed_by   BIGINT       NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_contract_history_action CHECK (action IN ('CREATE', 'UPDATE', 'SIGN', 'ACTIVATE', 'EXTEND', 'TERMINATE', 'CANCEL', 'EXPIRE')),
    CONSTRAINT fk_contract_history_contract FOREIGN KEY (contract_id) REFERENCES contracts (contract_id),
    CONSTRAINT fk_contract_history_account FOREIGN KEY (changed_by) REFERENCES accounts (account_id)
);

CREATE TABLE room_assignments (
    assignment_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id      BIGINT       NULL,
    student_id       BIGINT       NOT NULL,
    room_id          BIGINT       NOT NULL,
    registration_id  BIGINT       NULL,
    assigned_by      BIGINT       NULL,
    start_date       DATE         NOT NULL,
    end_date         DATE         NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    reason           VARCHAR(500) NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_assignments_status CHECK (status IN ('ACTIVE', 'ENDED')),
    CONSTRAINT fk_assignments_contract FOREIGN KEY (contract_id) REFERENCES contracts (contract_id),
    CONSTRAINT fk_assignments_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_assignments_room FOREIGN KEY (room_id) REFERENCES rooms (room_id),
    CONSTRAINT fk_assignments_registration FOREIGN KEY (registration_id) REFERENCES room_registrations (registration_id),
    CONSTRAINT fk_assignments_assigner FOREIGN KEY (assigned_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_assignments_student_status ON room_assignments (student_id, status);
CREATE INDEX idx_assignments_room_status ON room_assignments (room_id, status);

CREATE TABLE utility_readings (
    reading_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id         BIGINT        NOT NULL,
    utility_type    VARCHAR(20)   NOT NULL,
    billing_period  VARCHAR(7)    NOT NULL,
    previous_index  DECIMAL(12,2) NOT NULL,
    current_index   DECIMAL(12,2) NOT NULL,
    unit_price      DECIMAL(15,2) NOT NULL,
    recorded_by     BIGINT        NOT NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_utility_readings UNIQUE (room_id, utility_type, billing_period),
    CONSTRAINT ck_utility_readings_type CHECK (utility_type IN ('ELECTRICITY', 'WATER')),
    CONSTRAINT ck_utility_readings_index CHECK (current_index >= previous_index AND previous_index >= 0),
    CONSTRAINT ck_utility_readings_price CHECK (unit_price >= 0),
    CONSTRAINT fk_utility_readings_room FOREIGN KEY (room_id) REFERENCES rooms (room_id),
    CONSTRAINT fk_utility_readings_account FOREIGN KEY (recorded_by) REFERENCES accounts (account_id)
);

CREATE TABLE invoices (
    invoice_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_code    VARCHAR(30)   NOT NULL,
    student_id      BIGINT        NOT NULL,
    contract_id     BIGINT        NOT NULL,
    billing_period  VARCHAR(7)    NOT NULL,
    total_amount    DECIMAL(15,2) NOT NULL DEFAULT 0,
    due_date        DATE          NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'UNPAID',
    created_by      BIGINT        NOT NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    transfer_claimed_at DATETIME   NULL,
    CONSTRAINT uk_invoices_code UNIQUE (invoice_code),
    CONSTRAINT ck_invoices_total CHECK (total_amount >= 0),
    CONSTRAINT ck_invoices_status CHECK (status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'CANCELLED')),
    CONSTRAINT fk_invoices_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_invoices_contract FOREIGN KEY (contract_id) REFERENCES contracts (contract_id),
    CONSTRAINT fk_invoices_creator FOREIGN KEY (created_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_invoices_contract_period ON invoices (contract_id, billing_period);
CREATE INDEX idx_invoices_student ON invoices (student_id);
CREATE INDEX idx_invoices_status_due ON invoices (status, due_date);

CREATE TABLE invoice_items (
    item_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id   BIGINT        NOT NULL,
    fee_type     VARCHAR(20)   NOT NULL,
    description  VARCHAR(255)  NOT NULL,
    quantity     DECIMAL(12,2) NOT NULL DEFAULT 1,
    unit_price   DECIMAL(15,2) NOT NULL,
    amount       DECIMAL(15,2) NOT NULL,
    CONSTRAINT ck_invoice_items_type CHECK (fee_type IN ('ROOM', 'ELECTRICITY', 'WATER', 'OTHER')),
    CONSTRAINT ck_invoice_items_values CHECK (quantity >= 0 AND unit_price >= 0 AND amount >= 0),
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (invoice_id)
);

CREATE TABLE payments (
    payment_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id        BIGINT        NOT NULL,
    amount            DECIMAL(15,2) NOT NULL,
    payment_method    VARCHAR(20)   NOT NULL,
    paid_at           DATETIME      NOT NULL,
    recorded_by       BIGINT        NOT NULL,
    transaction_code  VARCHAR(100)  NULL,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payments_transaction UNIQUE (transaction_code),
    CONSTRAINT ck_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_payments_method CHECK (payment_method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (invoice_id),
    CONSTRAINT fk_payments_account FOREIGN KEY (recorded_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_payments_paid_at ON payments (paid_at);

CREATE TABLE maintenance_requests (
    request_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_code      VARCHAR(30)   NOT NULL,
    student_id        BIGINT        NOT NULL,
    room_id           BIGINT        NOT NULL,
    title             VARCHAR(200)  NOT NULL,
    category          VARCHAR(20)   NOT NULL,
    description       VARCHAR(2000) NOT NULL,
    image_url         VARCHAR(500)  NULL,
    priority          VARCHAR(10)   NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    assigned_to       BIGINT        NULL,
    resolution_note   VARCHAR(2000) NULL,
    rejection_reason  VARCHAR(500)  NULL,
    resolved_at       DATETIME      NULL,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_maintenance_requests_code UNIQUE (request_code),
    CONSTRAINT ck_maintenance_requests_category CHECK (category IN ('ELECTRICAL', 'PLUMBING', 'EQUIPMENT', 'FACILITY', 'OTHER')),
    CONSTRAINT ck_maintenance_requests_priority CHECK (priority IS NULL OR priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_maintenance_requests_status CHECK (status IN ('PENDING', 'IN_PROGRESS', 'RESOLVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT fk_maintenance_requests_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_maintenance_requests_room FOREIGN KEY (room_id) REFERENCES rooms (room_id),
    CONSTRAINT fk_maintenance_requests_assignee FOREIGN KEY (assigned_to) REFERENCES accounts (account_id)
);

CREATE INDEX idx_maintenance_requests_status ON maintenance_requests (status, created_at);

CREATE TABLE maintenance_request_history (
    history_id  BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id  BIGINT        NOT NULL,
    updated_by  BIGINT        NOT NULL,
    old_status  VARCHAR(20)   NULL,
    new_status  VARCHAR(20)   NOT NULL,
    note        VARCHAR(2000) NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mr_history_request FOREIGN KEY (request_id) REFERENCES maintenance_requests (request_id),
    CONSTRAINT fk_mr_history_account FOREIGN KEY (updated_by) REFERENCES accounts (account_id)
);

-- Phân khu: tòa nhà mỗi nhân viên phụ trách. Nhân viên không có dòng nào = phụ trách tất cả các tòa.
CREATE TABLE staff_buildings (
    account_id  BIGINT      NOT NULL,
    building    VARCHAR(20) NOT NULL,
    PRIMARY KEY (account_id, building),
    CONSTRAINT fk_staff_buildings_account FOREIGN KEY (account_id) REFERENCES accounts (account_id)
);

-- Đề xuất của nhân viên cho thao tác nhạy cảm, chờ quản trị viên duyệt.
CREATE TABLE approval_requests (
    approval_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    action_type   VARCHAR(30)   NOT NULL,
    target_id     BIGINT        NOT NULL,
    target_label  VARCHAR(100)  NOT NULL,
    payload       VARCHAR(2000) NULL,
    reason        VARCHAR(1000) NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    requested_by  BIGINT        NOT NULL,
    reviewed_by   BIGINT        NULL,
    review_note   VARCHAR(1000) NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at   DATETIME      NULL,
    CONSTRAINT ck_approval_action CHECK (action_type IN ('CONTRACT_TERMINATE', 'CONTRACT_CANCEL', 'INVOICE_CANCEL', 'PASSWORD_RESET')),
    CONSTRAINT ck_approval_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'FAILED')),
    CONSTRAINT fk_approval_requested_by FOREIGN KEY (requested_by) REFERENCES accounts (account_id),
    CONSTRAINT fk_approval_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES accounts (account_id)
);

CREATE INDEX idx_approval_requests_status ON approval_requests (status, created_at);

-- Thông báo gửi tới từng tài khoản khi có sự kiện (duyệt, phân công, hóa đơn...). link = trang mở khi bấm vào.
CREATE TABLE notifications (
    notification_id  BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id       BIGINT       NOT NULL,
    type             VARCHAR(40)  NOT NULL,
    title            VARCHAR(200) NOT NULL,
    message          VARCHAR(500) NULL,
    link             VARCHAR(255) NULL,
    is_read          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_account FOREIGN KEY (account_id) REFERENCES accounts (account_id)
);

CREATE INDEX idx_notifications_account ON notifications (account_id, is_read, created_at);

-- Yêu cầu của sinh viên về hợp đồng: gia hạn (EXTEND) hoặc chấm dứt / hủy (TERMINATE).
-- Nhân viên phụ trách tòa xử lý; chấm dứt do nhân viên chấp nhận được chuyển thành đề xuất cho quản trị viên (FORWARDED).
CREATE TABLE contract_requests (
    request_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id     BIGINT        NOT NULL,
    request_type    VARCHAR(20)   NOT NULL,
    requested_date  DATE          NULL,
    reason          VARCHAR(1000) NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    requested_by    BIGINT        NOT NULL,
    handled_by      BIGINT        NULL,
    handle_note     VARCHAR(1000) NULL,
    approval_id     BIGINT        NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at      DATETIME      NULL,
    CONSTRAINT ck_contract_requests_type CHECK (request_type IN ('EXTEND', 'TERMINATE')),
    CONSTRAINT ck_contract_requests_status CHECK (status IN ('PENDING', 'FORWARDED', 'APPROVED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT fk_contract_requests_contract FOREIGN KEY (contract_id) REFERENCES contracts (contract_id),
    CONSTRAINT fk_contract_requests_requested_by FOREIGN KEY (requested_by) REFERENCES accounts (account_id),
    CONSTRAINT fk_contract_requests_handled_by FOREIGN KEY (handled_by) REFERENCES accounts (account_id),
    CONSTRAINT fk_contract_requests_approval FOREIGN KEY (approval_id) REFERENCES approval_requests (approval_id)
);

CREATE INDEX idx_contract_requests_contract ON contract_requests (contract_id, status);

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

CREATE TABLE priority_requests (
    request_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id      BIGINT        NOT NULL,
    priority_group  VARCHAR(30)   NOT NULL,
    note            VARCHAR(500)  NULL,
    file_name       VARCHAR(150)  NOT NULL,
    stored_name     VARCHAR(50)   NOT NULL,
    content_type    VARCHAR(50)   NOT NULL,
    file_size       BIGINT        NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    handled_by      BIGINT        NULL,
    handle_note     VARCHAR(500)  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at      DATETIME      NULL,
    CONSTRAINT uk_priority_requests_file UNIQUE (stored_name),
    CONSTRAINT ck_priority_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT fk_priority_requests_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_priority_requests_handled_by FOREIGN KEY (handled_by) REFERENCES accounts (account_id)
);

CREATE TABLE priority_discounts (
    priority_group    VARCHAR(30) NOT NULL PRIMARY KEY,
    discount_percent  INT         NOT NULL DEFAULT 0,
    updated_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_priority_discounts_percent CHECK (discount_percent BETWEEN 0 AND 100)
);
