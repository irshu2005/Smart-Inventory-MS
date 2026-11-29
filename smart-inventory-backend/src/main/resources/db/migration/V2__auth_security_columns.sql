ALTER TABLE app_user
    ADD COLUMN token_version INT NOT NULL DEFAULT 0,
    ADD COLUMN must_change_password BIT(1) NOT NULL DEFAULT 0;

ALTER TABLE refresh_token
    ADD COLUMN family_id VARCHAR(36) NULL,
    ADD COLUMN used_at DATETIME(6) NULL;

UPDATE refresh_token
SET family_id = UUID()
WHERE family_id IS NULL;

ALTER TABLE refresh_token
    MODIFY COLUMN family_id VARCHAR(36) NOT NULL,
    ADD INDEX idx_refresh_token_family (family_id);
