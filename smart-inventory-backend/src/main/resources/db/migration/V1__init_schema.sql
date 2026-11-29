CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL,
    failed_attempt_count INT NOT NULL,
    locked_until DATETIME(6) NULL,
    active BIT(1) NOT NULL,
    last_login_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_user_username UNIQUE (username),
    CONSTRAINT chk_app_user_role CHECK (role IN ('ADMIN', 'STOREKEEPER', 'AUDITOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refresh_token (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    replaced_by_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_refresh_token_replaced_by FOREIGN KEY (replaced_by_id) REFERENCES refresh_token (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    returnable BIT(1) NOT NULL,
    low_stock_threshold INT NOT NULL,
    active BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_category_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE category_attribute (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    position INT NOT NULL,
    label VARCHAR(120) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_category_attribute_position UNIQUE (category_id, position),
    CONSTRAINT fk_category_attribute_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE vendor (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(500) NULL,
    phone VARCHAR(32) NULL,
    active BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_vendor_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE branch_office (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(500) NULL,
    district VARCHAR(120) NULL,
    phone VARCHAR(32) NULL,
    active BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_branch_office_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE unit (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    active BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_unit_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_lot (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    vendor_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    purchase_order_no VARCHAR(64) NOT NULL,
    purchase_date DATE NOT NULL,
    rack_no VARCHAR(64) NULL,
    parts_number VARCHAR(64) NULL,
    serial_number VARCHAR(64) NULL,
    rate DECIMAL(14, 2) NOT NULL,
    original_quantity INT NOT NULL,
    on_hand_quantity INT NOT NULL,
    repair_quantity INT NOT NULL,
    written_off_quantity INT NOT NULL,
    exempt_quantity INT NOT NULL,
    reorder_level INT NULL,
    active BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_stock_lot_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_stock_lot_vendor FOREIGN KEY (vendor_id) REFERENCES vendor (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_stock_lot_unit FOREIGN KEY (unit_id) REFERENCES unit (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_stock_lot_purchase_date (purchase_date),
    INDEX idx_stock_lot_on_hand (on_hand_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_lot_attribute (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stock_lot_id BIGINT NOT NULL,
    position INT NOT NULL,
    attribute_value VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_stock_lot_attribute_position UNIQUE (stock_lot_id, position),
    CONSTRAINT fk_stock_lot_attribute_lot FOREIGN KEY (stock_lot_id) REFERENCES stock_lot (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE transfer (
    id BIGINT NOT NULL AUTO_INCREMENT,
    request_number VARCHAR(64) NOT NULL,
    branch_office_id BIGINT NOT NULL,
    transfer_date DATE NOT NULL,
    created_by_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_transfer_request_number UNIQUE (request_number),
    CONSTRAINT fk_transfer_branch_office FOREIGN KEY (branch_office_id) REFERENCES branch_office (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transfer_created_by FOREIGN KEY (created_by_id) REFERENCES app_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE transfer_line (
    id BIGINT NOT NULL AUTO_INCREMENT,
    transfer_id BIGINT NOT NULL,
    stock_lot_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    rate DECIMAL(14, 2) NOT NULL,
    outstanding_quantity INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_transfer_line_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT fk_transfer_line_transfer FOREIGN KEY (transfer_id) REFERENCES transfer (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transfer_line_stock_lot FOREIGN KEY (stock_lot_id) REFERENCES stock_lot (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE item_return (
    id BIGINT NOT NULL AUTO_INCREMENT,
    return_number VARCHAR(64) NOT NULL,
    return_date DATE NOT NULL,
    created_by_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_item_return_number UNIQUE (return_number),
    CONSTRAINT fk_item_return_created_by FOREIGN KEY (created_by_id) REFERENCES app_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE item_return_line (
    id BIGINT NOT NULL AUTO_INCREMENT,
    item_return_id BIGINT NOT NULL,
    transfer_line_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    condition_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_item_return_line_condition CHECK (condition_code IN ('GOOD', 'NEEDS_REPAIR', 'UNREPAIRABLE', 'EXEMPTION')),
    CONSTRAINT fk_item_return_line_return FOREIGN KEY (item_return_id) REFERENCES item_return (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_item_return_line_transfer_line FOREIGN KEY (transfer_line_id) REFERENCES transfer_line (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_movement (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stock_lot_id BIGINT NOT NULL,
    movement_type VARCHAR(32) NOT NULL,
    quantity_delta INT NOT NULL,
    repair_delta INT NOT NULL,
    written_off_delta INT NOT NULL,
    exempt_delta INT NOT NULL,
    document_type VARCHAR(32) NULL,
    document_id BIGINT NULL,
    created_by_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    note VARCHAR(500) NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_stock_movement_type CHECK (movement_type IN (
        'RECEIPT', 'TRANSFER_OUT', 'RETURN_GOOD', 'RETURN_REPAIR', 'WRITE_OFF', 'EXEMPTION', 'ADJUSTMENT'
    )),
    CONSTRAINT fk_stock_movement_lot FOREIGN KEY (stock_lot_id) REFERENCES stock_lot (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_stock_movement_created_by FOREIGN KEY (created_by_id) REFERENCES app_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_stock_movement_lot_created (stock_lot_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_user_id BIGINT NULL,
    action VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    ip_address VARCHAR(64) NULL,
    detail JSON NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_event_actor FOREIGN KEY (actor_user_id) REFERENCES app_user (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_audit_event_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
