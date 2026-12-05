-- ============================================================================
-- CampusPrint - MySQL 8 Relational Database Schema
-- Normalized 11-table schema supporting multi-shop scalability
-- ============================================================================

CREATE DATABASE IF NOT EXISTS campusprint
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE campusprint;

-- 1. Print Shops (supports starting with 1 campus shop and expanding later)
CREATE TABLE IF NOT EXISTS print_shops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    shop_code VARCHAR(32) NOT NULL UNIQUE,
    shop_name VARCHAR(120) NOT NULL,
    location VARCHAR(200) NOT NULL,
    contact_email VARCHAR(150) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    upi_id VARCHAR(120) NULL,
    merchant_name VARCHAR(120) NULL,
    upi_aid VARCHAR(120) NULL,
    custom_qr_filename VARCHAR(255) NULL,
    use_custom_qr BOOLEAN NOT NULL DEFAULT FALSE,
    sandbox_mode BOOLEAN NOT NULL DEFAULT FALSE,
    payment_flow_version INT NOT NULL DEFAULT 2,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Students
CREATE TABLE IF NOT EXISTS students (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    usn VARCHAR(40) NOT NULL UNIQUE,
    department VARCHAR(80) NOT NULL,
    semester INT NOT NULL,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_students_usn (usn),
    INDEX idx_students_dept (department)
) ENGINE=InnoDB;

-- 3. Admins
CREATE TABLE IF NOT EXISTS admins (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    staff_id VARCHAR(40) NOT NULL UNIQUE,
    print_shop_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_admins_shop FOREIGN KEY (print_shop_id) REFERENCES print_shops(id)
) ENGINE=InnoDB;

-- 4. Email OTP Verifications
CREATE TABLE IF NOT EXISTS email_otp_verifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(150) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    pending_payload_json TEXT NULL,
    expires_at TIMESTAMP NOT NULL,
    last_sent_at TIMESTAMP NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_otp_email_purpose (email, purpose)
) ENGINE=InnoDB;

-- 5. Printing Price Configuration
CREATE TABLE IF NOT EXISTS printing_price_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    print_shop_id BIGINT NOT NULL UNIQUE,
    bw_single_side_rate DECIMAL(10, 2) NOT NULL,
    bw_double_side_rate DECIMAL(10, 2) NOT NULL,
    color_single_side_rate DECIMAL(10, 2) NOT NULL,
    color_double_side_rate DECIMAL(10, 2) NOT NULL,
    a3_multiplier DECIMAL(5, 2) NOT NULL DEFAULT 2.00,
    spiral_binding_fee DECIMAL(10, 2) NOT NULL,
    stapling_fee DECIMAL(10, 2) NOT NULL,
    updated_by VARCHAR(150) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_price_config_shop FOREIGN KEY (print_shop_id) REFERENCES print_shops(id)
) ENGINE=InnoDB;

-- 6. Print Orders
CREATE TABLE IF NOT EXISTS print_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_code VARCHAR(32) NOT NULL UNIQUE,
    student_id BIGINT NOT NULL,
    print_shop_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    payment_status VARCHAR(32) NOT NULL,
    total_pages INT NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    pickup_code VARCHAR(16) NULL,
    rejection_reason VARCHAR(500) NULL,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estimated_ready_at TIMESTAMP NULL,
    collected_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_orders_shop FOREIGN KEY (print_shop_id) REFERENCES print_shops(id),
    INDEX idx_orders_status_submitted (status, submitted_at),
    INDEX idx_orders_student (student_id, submitted_at),
    INDEX idx_orders_code (order_code)
) ENGINE=InnoDB;

-- 7. Order Documents
CREATE TABLE IF NOT EXISTS order_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL UNIQUE,
    content_type VARCHAR(120) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    detected_page_count INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_documents_order FOREIGN KEY (order_id) REFERENCES print_orders(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 8. Printing Requirements
CREATE TABLE IF NOT EXISTS printing_requirements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL UNIQUE,
    document_title VARCHAR(200) NOT NULL,
    copies INT NOT NULL,
    page_range VARCHAR(80) NOT NULL DEFAULT 'ALL',
    billable_pages INT NOT NULL,
    print_type VARCHAR(24) NOT NULL,
    paper_size VARCHAR(16) NOT NULL,
    print_side VARCHAR(24) NOT NULL,
    orientation VARCHAR(24) NOT NULL,
    binding_type VARCHAR(24) NOT NULL,
    additional_instructions VARCHAR(500) NULL,
    line_total DECIMAL(10, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_req_document FOREIGN KEY (document_id) REFERENCES order_documents(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 9. Payments
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    transaction_ref VARCHAR(64) NOT NULL UNIQUE,
    payment_method VARCHAR(32) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    gateway_reference VARCHAR(120) NULL,
    failure_reason VARCHAR(255) NULL,
    paid_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES print_orders(id),
    CONSTRAINT fk_payments_student FOREIGN KEY (student_id) REFERENCES students(id),
    INDEX idx_payments_order (order_id),
    INDEX idx_payments_student (student_id)
) ENGINE=InnoDB;

-- 10. Order Status History
CREATE TABLE IF NOT EXISTS order_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    remarks VARCHAR(500) NULL,
    changed_by_role VARCHAR(32) NOT NULL,
    changed_by_email VARCHAR(150) NOT NULL,
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_history_order FOREIGN KEY (order_id) REFERENCES print_orders(id) ON DELETE CASCADE,
    INDEX idx_history_order (order_id, changed_at)
) ENGINE=InnoDB;

-- 11. Notifications
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_role VARCHAR(32) NOT NULL,
    recipient_id BIGINT NOT NULL,
    order_id BIGINT NULL,
    title VARCHAR(160) NOT NULL,
    message VARCHAR(600) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_order FOREIGN KEY (order_id) REFERENCES print_orders(id) ON DELETE SET NULL,
    INDEX idx_notifications_recipient (recipient_role, recipient_id, is_read)
) ENGINE=InnoDB;
