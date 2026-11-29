-- Active names stay unique, including case-only differences. An inactive row stores NULL
-- in the generated column so its name can be used by a new active row. MySQL allows
-- multiple NULLs in a unique index. The name columns keep utf8mb4_0900_ai_ci.

ALTER TABLE category DROP INDEX uk_category_name;
ALTER TABLE category
    ADD COLUMN active_name VARCHAR(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
        GENERATED ALWAYS AS (IF(active, name, NULL)) STORED,
    ADD UNIQUE KEY uk_category_active_name (active_name);

ALTER TABLE vendor DROP INDEX uk_vendor_name;
ALTER TABLE vendor
    ADD COLUMN active_name VARCHAR(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
        GENERATED ALWAYS AS (IF(active, name, NULL)) STORED,
    ADD UNIQUE KEY uk_vendor_active_name (active_name);

ALTER TABLE branch_office DROP INDEX uk_branch_office_name;
ALTER TABLE branch_office
    ADD COLUMN active_name VARCHAR(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
        GENERATED ALWAYS AS (IF(active, name, NULL)) STORED,
    ADD UNIQUE KEY uk_branch_office_active_name (active_name);

ALTER TABLE unit DROP INDEX uk_unit_name;
ALTER TABLE unit
    ADD COLUMN active_name VARCHAR(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
        GENERATED ALWAYS AS (IF(active, name, NULL)) STORED,
    ADD UNIQUE KEY uk_unit_active_name (active_name);
