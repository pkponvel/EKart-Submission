CREATE TABLE notification_templates (
    id CHAR(36) NOT NULL,
    template_type VARCHAR(50) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    subject_template VARCHAR(500),
    body_template TEXT NOT NULL,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_template_type (template_type)
);

CREATE TABLE notification_logs (
    id CHAR(36) NOT NULL,
    template_id CHAR(36),
    recipient VARCHAR(255) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    event_id VARCHAR(100),
    payload JSON,
    sent_at TIMESTAMP NULL,
    failure_reason TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_id (event_id),
    KEY idx_recipient (recipient),
    KEY idx_status (status),
    CONSTRAINT fk_notification_template FOREIGN KEY (template_id) REFERENCES notification_templates(id)
);

CREATE TABLE notification_delivery_attempts (
    id CHAR(36) NOT NULL,
    notification_log_id CHAR(36) NOT NULL,
    attempt_number INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    provider_response TEXT,
    attempted_at TIMESTAMP NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_log_id (notification_log_id),
    CONSTRAINT fk_delivery_notification_log FOREIGN KEY (notification_log_id) REFERENCES notification_logs(id)
);
