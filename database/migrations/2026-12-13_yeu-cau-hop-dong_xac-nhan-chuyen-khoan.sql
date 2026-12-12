-- Nâng cấp database đã có: xác nhận chuyển khoản VietQR + yêu cầu gia hạn / hủy hợp đồng của sinh viên.
-- Chạy một lần: mysql -u root dormitory_db < 2026-12-13_yeu-cau-hop-dong_xac-nhan-chuyen-khoan.sql

ALTER TABLE invoices ADD COLUMN transfer_claimed_at DATETIME NULL;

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
