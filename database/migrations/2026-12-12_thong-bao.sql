-- Nâng cấp database đã có: thêm bảng thông báo (không cần nếu tạo mới từ schema.sql).
-- Chạy một lần: mysql -u root dormitory_db < 2026-12-12_thong-bao.sql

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
