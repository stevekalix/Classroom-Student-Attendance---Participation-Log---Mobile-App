ALTER TABLE teachers ADD COLUMN session_version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE password_reset_tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id BIGINT,
    otp_hash VARCHAR(64),
    reset_token_hash VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    otp_expires_at DATETIME(6),
    reset_token_expires_at DATETIME(6),
    verified_at DATETIME(6),
    consumed_at DATETIME(6),
    failed_attempts INT NOT NULL DEFAULT 0,
    last_sent_at DATETIME(6),
    send_window_start DATETIME(6),
    send_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_reset_email UNIQUE (email_key),
    CONSTRAINT uq_reset_token UNIQUE (reset_token_hash),
    CONSTRAINT fk_reset_teacher FOREIGN KEY (user_id) REFERENCES teachers(id),
    INDEX ix_reset_last_sent (last_sent_at)
) ENGINE=InnoDB;
