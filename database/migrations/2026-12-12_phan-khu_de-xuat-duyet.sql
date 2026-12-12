-- Nâng cấp database đã có (không cần nếu tạo mới từ schema.sql + data.sql).
-- Chạy một lần: mysql -u root dormitory_db < 2026-12-12_phan-khu_de-xuat-duyet.sql

ALTER TABLE rooms ADD COLUMN building VARCHAR(20) NULL AFTER room_name;
UPDATE rooms SET building = UPPER(LEFT(room_code, 1)) WHERE building IS NULL;
ALTER TABLE rooms MODIFY building VARCHAR(20) NOT NULL;

CREATE TABLE staff_buildings (
    account_id  BIGINT      NOT NULL,
    building    VARCHAR(20) NOT NULL,
    PRIMARY KEY (account_id, building),
    CONSTRAINT fk_staff_buildings_account FOREIGN KEY (account_id) REFERENCES accounts (account_id)
);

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
    CONSTRAINT ck_approval_action CHECK (action_type IN ('CONTRACT_TERMINATE', 'CONTRACT_CANCEL', 'INVOICE_CANCEL')),
    CONSTRAINT ck_approval_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'FAILED')),
    CONSTRAINT fk_approval_requested_by FOREIGN KEY (requested_by) REFERENCES accounts (account_id),
    CONSTRAINT fk_approval_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES accounts (account_id)
);
CREATE INDEX idx_approval_requests_status ON approval_requests (status, created_at);

INSERT INTO staff_buildings (account_id, building)
SELECT account_id, b.building FROM accounts
JOIN (SELECT 'A' AS building UNION SELECT 'B') b
WHERE username = 'staff';
