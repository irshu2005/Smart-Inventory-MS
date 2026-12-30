package com.smartinventory;

import com.smartinventory.support.GeneratedIds;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.sql.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

/**
 * Seeds a database that has only V1 and V2 applied, then migrates to the latest version.
 * V3 is intentionally not created here. The version assertion fails until that migration exists.
 */
class MasterDataMigrationRedTest {

    private static final String PASSWORD_HASH = Step2AuthenticationRedTest.PASSWORD_HASH;

    private static MySQLContainer mysql;
    private static JdbcTemplate jdbc;
    private static long paperId;
    private static long tonerId;
    private static long inkId;
    private static long acmeId;
    private static long oldMillId;
    private static long pieceId;
    private static long boxId;
    private static long northId;
    private static long southId;
    private static long userId;
    private static long lotId;
    private static long lotAttributeId;
    private static long transferId;

    @BeforeAll
    static void migrateV2SeedThenMigrateLatest() {
        mysql = new MySQLContainer("mysql:8");
        mysql.start();
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        Flyway v2 = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("2")
                .load();
        v2.migrate();
        assertThat(v2.info().current().getVersion().getVersion()).isEqualTo("2");
        seed();
        Flyway latest = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();
        latest.migrate();
    }

    @Test
    void latestMigrationReachesVersion4() {
        Flyway flyway = Flyway.configure()
                .dataSource(jdbc.getDataSource())
                .locations("classpath:db/migration")
                .load();
        assertThat(flyway.info().current().getVersion().getVersion())
                .as("V4 inventory indexes migration")
                .isEqualTo("4");
    }

    @Test
    void existingRecordsRemainIntact() {
        assertThat(text("SELECT name FROM category WHERE id = ?", paperId)).isEqualTo("Paper");
        assertThat(text("SELECT name FROM category WHERE id = ?", tonerId)).isEqualTo("Toner");
        assertThat(text("SELECT name FROM category WHERE id = ?", inkId)).isEqualTo("Ink");
        assertThat(flag("SELECT returnable FROM category WHERE id = ?", paperId)).isTrue();
        assertThat(flag("SELECT returnable FROM category WHERE id = ?", tonerId)).isFalse();
        assertThat(number("SELECT low_stock_threshold FROM category WHERE id = ?", paperId)).isZero();
        assertThat(text("SELECT name FROM vendor WHERE id = ?", acmeId)).isEqualTo("Acme");
        assertThat(text("SELECT address FROM vendor WHERE id = ?", acmeId)).isEqualTo("12 Market");
        assertThat(text("SELECT phone FROM vendor WHERE id = ?", acmeId)).isEqualTo("5550101");
        assertThat(text("SELECT name FROM vendor WHERE id = ?", oldMillId)).isEqualTo("Old Mill");
        assertThat(text("SELECT name FROM unit WHERE id = ?", pieceId)).isEqualTo("Piece");
        assertThat(text("SELECT name FROM unit WHERE id = ?", boxId)).isEqualTo("Box");
        assertThat(text("SELECT name FROM branch_office WHERE id = ?", northId)).isEqualTo("North");
        assertThat(text("SELECT district FROM branch_office WHERE id = ?", northId)).isEqualTo("Bagmati");
        assertThat(text("SELECT name FROM branch_office WHERE id = ?", southId)).isEqualTo("South");
        assertThat(text("SELECT name FROM stock_lot WHERE id = ?", lotId)).isEqualTo("Paper lot");
        assertThat(text("SELECT attribute_value FROM stock_lot_attribute WHERE id = ?", lotAttributeId)).isEqualTo("A4");
        assertThat(text("SELECT request_number FROM transfer WHERE id = ?", transferId)).isEqualTo("TR-100");
    }

    @Test
    void existingActiveRecordsRemainActive() {
        assertThat(flag("SELECT active FROM category WHERE id = ?", paperId)).isTrue();
        assertThat(flag("SELECT active FROM category WHERE id = ?", tonerId)).isTrue();
        assertThat(flag("SELECT active FROM vendor WHERE id = ?", acmeId)).isTrue();
        assertThat(flag("SELECT active FROM unit WHERE id = ?", pieceId)).isTrue();
        assertThat(flag("SELECT active FROM unit WHERE id = ?", boxId)).isTrue();
        assertThat(flag("SELECT active FROM branch_office WHERE id = ?", northId)).isTrue();
    }

    @Test
    void existingInactiveRecordsRemainInactive() {
        assertThat(flag("SELECT active FROM category WHERE id = ?", inkId)).isFalse();
        assertThat(flag("SELECT active FROM vendor WHERE id = ?", oldMillId)).isFalse();
        assertThat(flag("SELECT active FROM branch_office WHERE id = ?", southId)).isFalse();
    }

    @Test
    void existingForeignKeysRemainValid() {
        assertThat(number("SELECT category_id FROM stock_lot WHERE id = ?", lotId)).isEqualTo(paperId);
        assertThat(number("SELECT vendor_id FROM stock_lot WHERE id = ?", lotId)).isEqualTo(acmeId);
        assertThat(number("SELECT unit_id FROM stock_lot WHERE id = ?", lotId)).isEqualTo(pieceId);
        assertThat(number("SELECT stock_lot_id FROM stock_lot_attribute WHERE id = ?", lotAttributeId)).isEqualTo(lotId);
        assertThat(number("SELECT branch_office_id FROM transfer WHERE id = ?", transferId)).isEqualTo(northId);
        assertThat(number("SELECT created_by_id FROM transfer WHERE id = ?", transferId)).isEqualTo(userId);
        assertThat(number("SELECT category_id FROM category_attribute WHERE category_id = ? AND position = 1", paperId))
                .isEqualTo(paperId);
    }

    @Test
    void existingCategoryAttributePositionsRemainIntact() {
        assertThat(text("SELECT label FROM category_attribute WHERE category_id = ? AND position = 1", paperId)).isEqualTo("Size");
        assertThat(text("SELECT label FROM category_attribute WHERE category_id = ? AND position = 2", paperId)).isEqualTo("Color");
        assertThat(number("SELECT COUNT(*) FROM category_attribute WHERE category_id = ?", paperId)).isEqualTo(2);
        assertThat(text("SELECT label FROM category_attribute WHERE category_id = ? AND position = 1", tonerId)).isEqualTo("Grade");
        assertThat(text("SELECT label FROM category_attribute WHERE category_id = ? AND position = 1", inkId)).isEqualTo("Shade");
    }

    @Test
    void duplicateActiveNamesAreStillRejected() {
        assertThatThrownBy(() -> insertCategory("Toner", false, true))
                .isInstanceOf(DataAccessException.class);
        assertThat(number("SELECT COUNT(*) FROM category WHERE name = 'Toner'")).isEqualTo(1);
    }

    @Test
    void inactiveNameCanBeReusedByANewActiveRow() {
        try {
            insertCategory("Ink", true, true);
        } catch (DataAccessException ex) {
            fail("V3 is missing, so a name held by an inactive row cannot be reused: " + root(ex));
        }
        assertThat(number("SELECT COUNT(*) FROM category WHERE name = 'Ink' AND active = 1")).isEqualTo(1);
        assertThat(number("SELECT COUNT(*) FROM category WHERE name = 'Ink' AND active = 0")).isEqualTo(1);
        assertThat(flag("SELECT active FROM category WHERE id = ?", inkId)).isFalse();
    }

    @Test
    void twoActiveRowsCannotShareANameIncludingCaseOnlyDifferences() {
        assertThatThrownBy(() -> insertCategory("PAPER", true, true))
                .isInstanceOf(DataAccessException.class);
        assertThat(number("SELECT COUNT(*) FROM category WHERE name = 'Paper'")).isEqualTo(1);
        assertThatThrownBy(() -> insertVendor("acme", "Other", "5550199", true))
                .isInstanceOf(DataAccessException.class);
        assertThat(number("SELECT COUNT(*) FROM vendor WHERE name = 'Acme'")).isEqualTo(1);
    }

    @Test
    void caseInsensitiveCollationIsPreserved() {
        assertThat(collation("category", "name")).isEqualTo("utf8mb4_0900_ai_ci");
        assertThat(collation("vendor", "name")).isEqualTo("utf8mb4_0900_ai_ci");
        assertThat(collation("branch_office", "name")).isEqualTo("utf8mb4_0900_ai_ci");
        assertThat(collation("unit", "name")).isEqualTo("utf8mb4_0900_ai_ci");
        assertThat(collation("category_attribute", "label")).isEqualTo("utf8mb4_0900_ai_ci");
    }

    private static void seed() {
        paperId = insertCategory("Paper", true, true);
        tonerId = insertCategory("Toner", false, true);
        inkId = insertCategory("Ink", true, false);
        insertAttribute(paperId, 1, "Size");
        insertAttribute(paperId, 2, "Color");
        insertAttribute(tonerId, 1, "Grade");
        insertAttribute(inkId, 1, "Shade");
        acmeId = insertVendor("Acme", "12 Market", "5550101", true);
        oldMillId = insertVendor("Old Mill", "Lane", "5550102", false);
        pieceId = insertUnit("Piece", true);
        boxId = insertUnit("Box", true);
        northId = insertBranch("North", "Hill Road", "Bagmati", "5550103", true);
        southId = insertBranch("South", "Plain", "Terai", "5550104", false);
        userId = insertUser();
        lotId = insertLot();
        lotAttributeId = insert(
                "INSERT INTO stock_lot_attribute (stock_lot_id, position, attribute_value) VALUES (?, 1, 'A4')",
                lotId);
        transferId = insert(
                "INSERT INTO transfer (request_number, branch_office_id, transfer_date, created_by_id, created_at, updated_at) "
                        + "VALUES ('TR-100', ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                northId, Date.valueOf("2026-02-02"), userId);
    }

    private static long insertCategory(String name, boolean returnable, boolean active) {
        return insert(
                "INSERT INTO category (name, returnable, low_stock_threshold, active, created_at, updated_at) "
                        + "VALUES (?, ?, 0, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, returnable, active);
    }

    private static void insertAttribute(long categoryId, int position, String label) {
        jdbc.update(
                "INSERT INTO category_attribute (category_id, position, label) VALUES (?, ?, ?)",
                categoryId, position, label);
    }

    private static long insertVendor(String name, String address, String phone, boolean active) {
        return insert(
                "INSERT INTO vendor (name, address, phone, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, address, phone, active);
    }

    private static long insertUnit(String name, boolean active) {
        return insert(
                "INSERT INTO unit (name, active, created_at, updated_at) VALUES (?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, active);
    }

    private static long insertBranch(String name, String address, String district, String phone, boolean active) {
        return insert(
                "INSERT INTO branch_office (name, address, district, phone, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, address, district, phone, active);
    }

    private static long insertUser() {
        return insert(
                "INSERT INTO app_user (username, password_hash, role, failed_attempt_count, active, created_at, updated_at) "
                        + "VALUES ('migration.clerk', ?, 'STOREKEEPER', 0, 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                PASSWORD_HASH);
    }

    private static long insertLot() {
        return insert(
                "INSERT INTO stock_lot (category_id, vendor_id, unit_id, name, purchase_order_no, purchase_date, rate, "
                        + "original_quantity, on_hand_quantity, repair_quantity, written_off_quantity, exempt_quantity, active, "
                        + "created_at, updated_at) VALUES (?, ?, ?, 'Paper lot', 'PO-100', ?, ?, 10, 8, 1, 1, 0, 1, "
                        + "UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                paperId, acmeId, pieceId, Date.valueOf("2026-01-15"), new BigDecimal("25.50"));
    }

    private static long insert(String sql, Object... args) {
        return GeneratedIds.insert(jdbc, sql, args);
    }

    private static String collation(String table, String column) {
        return jdbc.queryForObject(
                "SELECT COLLATION_NAME FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                String.class, table, column);
    }

    private static String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    private static long number(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private static boolean flag(String sql, Object... args) {
        Boolean value = jdbc.query(sql, rs -> rs.next() && rs.getBoolean(1), args);
        return Boolean.TRUE.equals(value);
    }

    private static String root(Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getMessage();
    }
}
