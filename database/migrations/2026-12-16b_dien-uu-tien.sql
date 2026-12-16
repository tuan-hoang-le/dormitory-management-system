CREATE TABLE IF NOT EXISTS priority_requests (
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

CREATE TABLE IF NOT EXISTS priority_discounts (
    priority_group    VARCHAR(30) NOT NULL PRIMARY KEY,
    discount_percent  INT         NOT NULL DEFAULT 0,
    updated_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_priority_discounts_percent CHECK (discount_percent BETWEEN 0 AND 100)
);

INSERT IGNORE INTO priority_discounts (priority_group, discount_percent) VALUES
('CHINH_SACH', 50),
('CON_NGUOI_CO_CONG', 50),
('VUNG_KHO_KHAN', 30),
('DAN_TOC_THIEU_SO', 30),
('MO_COI', 50),
('HO_NGHEO', 30),
('DOI_XUNG_KICH', 10);
