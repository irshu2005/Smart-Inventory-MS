package com.smartinventory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.smartinventory.inventory.service.StockLotService;
import com.smartinventory.inventory.web.AttributeValueRequest;
import com.smartinventory.inventory.web.StockLotRequest;
import com.smartinventory.support.GeneratedIds;
import com.smartinventory.support.MasterMySql;
import com.smartinventory.support.TestSecrets;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static com.smartinventory.Step2AuthenticationRedTest.PASSWORD;
import static com.smartinventory.Step2AuthenticationRedTest.PASSWORD_HASH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = {
        "app.rate-limit.login-per-ip=1000",
        "app.rate-limit.login-per-username=1000",
        "app.rate-limit.refresh-per-ip=1000"
})
class StockLotIntegrationTest {

    private static final String INVALID = "The request is invalid";
    private static final String CONFLICT = "The request conflicts with existing data";
    private static final String FORBIDDEN = "You do not have access to this resource";
    private static final String UNAUTHORIZED = "Authentication is required";
    private static final String CLIENT_IP = "203.0.113.9";
    private static final String SPOOFED_IP = "198.51.100.20";

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MasterMySql.MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MasterMySql.MYSQL::getUsername);
        registry.add("spring.datasource.password", MasterMySql.MYSQL::getPassword);
        registry.add("app.jwt-secret", TestSecrets::jwt);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private StockLotService stockLots;

    private String adminToken;
    private String storeToken;
    private String auditToken;
    private String csrfToken;
    private long adminUserId;
    private long storeUserId;

    @BeforeAll
    void signIn() throws Exception {
        String admin = insertUser(unique("admin"), "ADMIN");
        String store = insertUser(unique("store"), "STOREKEEPER");
        adminUserId = userId(admin);
        storeUserId = userId(store);
        adminToken = accessToken(login(admin));
        storeToken = accessToken(login(store));
        auditToken = accessToken(login(insertUser(unique("audit"), "AUDITOR")));
        csrfToken = issueCsrf();
    }

    @Test
    void schemaRemainsAtVersion3() {
        String version = jdbc.queryForObject(
                "SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1",
                String.class);
        assertThat(version).isEqualTo("3");
    }

    @Test
    void createPersistsLotReceiptAttributesAndAudit() throws Exception {
        Masters masters = masters("create", "Size", "Color");
        String name = unique("Paper-Lot");
        String serial = "SN-" + unique("serial");
        String order = unique("PO");
        MvcResult result = exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, name, order, "2024-06-15", 10, "12.50", " rack-a ", "PN-1", serial,
                attributes("A4", "White")));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        DocumentContext json = JsonPath.parse(result.getResponse().getContentAsString());
        long id = json.read("$.id", Number.class).longValue();
        assertThat(json.read("$.name", String.class)).isEqualTo(name);
        assertThat(json.read("$.rackNo", String.class)).isEqualTo("RACK-A");
        assertThat(json.read("$.originalQuantity", Integer.class)).isEqualTo(10);
        assertThat(json.read("$.onHandQuantity", Integer.class)).isEqualTo(10);
        assertThat(json.read("$.repairQuantity", Integer.class)).isZero();
        assertThat(json.read("$.writtenOffQuantity", Integer.class)).isZero();
        assertThat(json.read("$.exemptQuantity", Integer.class)).isZero();
        assertThat(json.read("$.active", Boolean.class)).isTrue();
        assertThat(new BigDecimal(json.read("$.rate").toString())).isEqualByComparingTo("12.50");
        assertThat(json.read("$.attributes[0].position", Integer.class)).isEqualTo(1);
        assertThat(json.read("$.attributes[0].label", String.class)).isEqualTo("Size");
        assertThat(json.read("$.attributes[0].value", String.class)).isEqualTo("A4");
        assertThat(json.read("$.attributes[1].label", String.class)).isEqualTo("Color");
        assertThat(count("SELECT original_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(10);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(10);
        assertThat(storedAttributes(id)).containsExactly("1:A4", "2:White");
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:10");
        String detail = auditDetail("STOCK_LOT_CREATED", id);
        assertThat(detail).contains("name", "quantity", "rate", "attributes").doesNotContain(name, serial, "12.50");
        assertThat(jdbc.queryForObject(
                "SELECT note FROM stock_movement WHERE stock_lot_id = ? AND movement_type = 'RECEIPT'",
                String.class, id)).isNull();
    }

    @Test
    void blankOptionalTextIsNullAndBlankAttributeIsEmpty() throws Exception {
        Masters masters = masters("blank", "Size");
        MvcResult result = exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, unique("blank-lot"), unique("PO"), "2024-01-02", 1, "0", "   ", " ", null,
                "[{\"position\":1,\"value\":\"   \"}]"));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        long id = idOf(result);
        assertThat(jdbc.queryForObject("SELECT rack_no FROM stock_lot WHERE id = ?", String.class, id)).isNull();
        assertThat(jdbc.queryForObject("SELECT parts_number FROM stock_lot WHERE id = ?", String.class, id)).isNull();
        assertThat(storedAttributes(id)).containsExactly("1:");
    }

    @Test
    void clientBalanceIsIgnored() throws Exception {
        Masters masters = masters("balance", "Size");
        String raw = body(masters, unique("balance-lot"), unique("PO"), "2024-02-02", 4, "1.00", null, null, null,
                attributes("A"))
                .replace("\"quantity\":4", "\"quantity\":4,\"onHandQuantity\":1,\"originalQuantity\":99,\"active\":false");
        MvcResult result = exchange("POST", "/api/v1/stock-lots", adminToken, raw);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        long id = idOf(result);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(4);
        assertThat(count("SELECT original_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT active FROM stock_lot WHERE id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void invalidCreatePersistsNothing() throws Exception {
        Masters masters = masters("invalid", "Size");
        int lots = count("SELECT COUNT(*) FROM stock_lot");
        int movements = count("SELECT COUNT(*) FROM stock_movement");
        int audits = count("SELECT COUNT(*) FROM audit_event WHERE action = 'STOCK_LOT_CREATED'");
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("zero"), unique("PO"), "2024-01-01", 0, "1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("future"), unique("PO"), LocalDate.now().plusDays(1).toString(), 1, "1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, " ", unique("PO"), "2024-01-01", 1, "1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, "x".repeat(201), unique("PO"), "2024-01-01", 1, "1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("long-po"), "P".repeat(65), "2024-01-01", 1, "1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("long-rack"), unique("PO"), "2024-01-01", 1, "1", "R".repeat(65), null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("rate"), unique("PO"), "2024-01-01", 1, "1.999", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("neg"), unique("PO"), "2024-01-01", 1, "-1", null, null, null, attributes("A"))),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken,
                body(masters, unique("attr"), unique("PO"), "2024-01-01", 1, "1", null, null, null,
                        "[{\"position\":1,\"value\":\"" + "V".repeat(256) + "\"}]")),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, "{\"categoryId\":" + masters.categoryId + "}"), 400, INVALID);
        assertThat(count("SELECT COUNT(*) FROM stock_lot")).isEqualTo(lots);
        assertThat(count("SELECT COUNT(*) FROM stock_movement")).isEqualTo(movements);
        assertThat(count("SELECT COUNT(*) FROM audit_event WHERE action = 'STOCK_LOT_CREATED'")).isEqualTo(audits);
    }

    @Test
    void attributePositionsMustMatchTheCategory() throws Exception {
        Masters masters = masters("attrs", "Size", "Color", "Weight");
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, unique("dup"), unique("PO"), "2024-03-01", 1, "1", null, null, null,
                "[{\"position\":1,\"value\":\"A\"},{\"position\":1,\"value\":\"B\"},{\"position\":2,\"value\":\"C\"}]")),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, unique("gap"), unique("PO"), "2024-03-01", 1, "1", null, null, null,
                "[{\"position\":1,\"value\":\"A\"},{\"position\":3,\"value\":\"C\"}]")),
                400, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, unique("extra"), unique("PO"), "2024-03-01", 1, "1", null, null, null,
                "[{\"position\":1,\"value\":\"A\"},{\"position\":2,\"value\":\"B\"},{\"position\":3,\"value\":\"C\"},{\"position\":4,\"value\":\"D\"}]")),
                400, INVALID);
        assertThat(count("SELECT COUNT(*) FROM stock_lot WHERE name LIKE ?", uniquePrefix("attrs") + "%")).isZero();
    }

    @Test
    void masterReferencesMustExistAndBeActive() throws Exception {
        Masters masters = masters("refs", "Size");
        Masters inactive = masters("inactive-ref", false, "Size");
        String valid = body(masters, unique("ok"), unique("PO"), "2024-04-01", 1, "1", null, null, null, attributes("A"));
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, valid.replace(
                "\"categoryId\":" + masters.categoryId, "\"categoryId\":999999999")), 404, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, valid.replace(
                "\"vendorId\":" + masters.vendorId, "\"vendorId\":999999999")), 404, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, valid.replace(
                "\"unitId\":" + masters.unitId, "\"unitId\":999999999")), 404, INVALID);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, body(
                inactive, unique("inactive-cat"), unique("PO"), "2024-04-01", 1, "1", null, null, null, attributes("A"))
                .replace("\"vendorId\":" + inactive.vendorId, "\"vendorId\":" + masters.vendorId)
                .replace("\"unitId\":" + inactive.unitId, "\"unitId\":" + masters.unitId)), 409, CONFLICT);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, valid.replace(
                "\"vendorId\":" + masters.vendorId, "\"vendorId\":" + inactive.vendorId)), 409, CONFLICT);
        assertError(exchange("POST", "/api/v1/stock-lots", adminToken, valid.replace(
                "\"unitId\":" + masters.unitId, "\"unitId\":" + inactive.unitId)), 409, CONFLICT);
        assertThat(count("SELECT active FROM category WHERE id = ?", inactive.categoryId)).isZero();
    }

    @Test
    void authorizationMatrix() throws Exception {
        Masters masters = masters("auth", "Size");
        long id = create(masters, unique("auth-lot"), 5);
        assertThat(exchange("GET", "/api/v1/stock-lots", adminToken, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(exchange("GET", "/api/v1/stock-lots", storeToken, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(exchange("GET", "/api/v1/stock-lots", auditToken, null).getResponse().getStatus()).isEqualTo(200);
        assertError(exchange("GET", "/api/v1/stock-lots", null, null), 401, UNAUTHORIZED);
        assertThat(exchange("GET", "/api/v1/stock-lots/" + id, adminToken, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(exchange("GET", "/api/v1/stock-lots/" + id, storeToken, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(exchange("GET", "/api/v1/stock-lots/" + id, auditToken, null).getResponse().getStatus()).isEqualTo(200);
        assertError(exchange("GET", "/api/v1/stock-lots/" + id, null, null), 401, UNAUTHORIZED);
        assertThat(exchange("POST", "/api/v1/stock-lots", storeToken, body(
                masters, unique("store-lot"), unique("PO"), "2024-05-01", 2, "3", null, null, null, attributes("A")))
                .getResponse().getStatus()).isEqualTo(200);
        assertError(exchange("POST", "/api/v1/stock-lots", auditToken, body(
                masters, unique("audit-lot"), unique("PO"), "2024-05-01", 2, "3", null, null, null, attributes("A"))),
                403, FORBIDDEN);
        assertError(exchange("POST", "/api/v1/stock-lots", null, body(
                masters, unique("anon-lot"), unique("PO"), "2024-05-01", 2, "3", null, null, null, attributes("A"))),
                401, UNAUTHORIZED);
        assertThat(exchange("PUT", "/api/v1/stock-lots/" + id, storeToken, body(
                masters, unique("store-edit"), unique("PO"), "2024-05-02", 5, "3", null, null, null, attributes("A")))
                .getResponse().getStatus()).isEqualTo(200);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, auditToken, body(
                masters, unique("audit-edit"), unique("PO"), "2024-05-02", 5, "3", null, null, null, attributes("A"))),
                403, FORBIDDEN);
    }

    @Test
    void editBeforeTransferAndPreserveReceipt() throws Exception {
        Masters masters = masters("edit", "Size", "Color");
        Masters other = masters("edit-other", "Size", "Color");
        String serial = "SER-" + unique("keep");
        long id = create(masters, unique("edit-lot"), 10, "9.00", "old", serial);
        int audits = count("SELECT COUNT(*) FROM audit_event WHERE entity_type = 'STOCK_LOT' AND entity_id = ?", id);
        MvcResult same = exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, jdbc.queryForObject("SELECT name FROM stock_lot WHERE id = ?", String.class, id),
                jdbc.queryForObject("SELECT purchase_order_no FROM stock_lot WHERE id = ?", String.class, id),
                "2024-07-01", 10, "9.00", "old", null, serial, attributes("A", "B")));
        assertThat(same.getResponse().getStatus()).isEqualTo(200);
        assertThat(count("SELECT COUNT(*) FROM audit_event WHERE entity_type = 'STOCK_LOT' AND entity_id = ?", id)).isEqualTo(audits);
        String renamed = unique("renamed-lot");
        MvcResult updated = exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters.withVendorAndUnit(other.vendorId, other.unitId), renamed, unique("PO2"), "2024-07-02", 7, "8.50",
                "new-rack", "PN-9", serial, "[{\"position\":2,\"value\":\"Blue\"},{\"position\":1,\"value\":\"A4\"}]"));
        assertThat(updated.getResponse().getStatus()).isEqualTo(200);
        assertThat(count("SELECT original_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(10);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(7);
        assertThat(count("SELECT vendor_id FROM stock_lot WHERE id = ?", id)).isEqualTo((int) other.vendorId);
        assertThat(count("SELECT unit_id FROM stock_lot WHERE id = ?", id)).isEqualTo((int) other.unitId);
        assertThat(jdbc.queryForObject("SELECT rack_no FROM stock_lot WHERE id = ?", String.class, id)).isEqualTo("NEW-RACK");
        assertThat(storedAttributes(id)).containsExactly("1:A4", "2:Blue");
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:10", "ADJUSTMENT:-3");
        String detail = auditDetail("STOCK_LOT_UPDATED", id);
        assertThat(detail).contains("quantity", "vendor", "name").doesNotContain(renamed, serial, "8.50");
        MvcResult zeroDelta = exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters.withVendorAndUnit(other.vendorId, other.unitId), renamed, purchaseOrder(id), "2024-07-02", 7, "8.50",
                "new-rack", "PN-9", serial, attributes("A4", "Blue")));
        assertThat(zeroDelta.getResponse().getStatus()).isEqualTo(200);
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:10", "ADJUSTMENT:-3");
        MvcResult cleared = exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters.withVendorAndUnit(other.vendorId, other.unitId), renamed, purchaseOrder(id), "2024-07-02", 0, "8.50",
                "new-rack", "PN-9", serial, attributes("A4", "Blue")));
        assertThat(cleared.getResponse().getStatus()).isEqualTo(200);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isZero();
        assertThat(count("SELECT original_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(10);
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:10", "ADJUSTMENT:-3", "ADJUSTMENT:-7");
        assertThat(exchange("GET", "/api/v1/stock-lots/" + id, auditToken, null).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void categoryChangeAndIllegalQuantityLeaveBalancesUntouched() throws Exception {
        Masters masters = masters("lock", "Size");
        Masters other = masters("lock-other", "Size");
        long id = create(masters, unique("lock-lot"), 6);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                other, unique("nope"), purchaseOrder(id), "2024-08-01", 6, "4.00", null, null, null, attributes("A"))),
                409, CONFLICT);
        assertThat(count("SELECT category_id FROM stock_lot WHERE id = ?", id)).isEqualTo((int) masters.categoryId);
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:6");
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, unique("neg"), purchaseOrder(id), "2024-08-01", -1, "4.00", null, null, null, attributes("A"))),
                400, INVALID);
        jdbc.update("UPDATE stock_lot SET repair_quantity = 1 WHERE id = ?", id);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, unique("repair"), purchaseOrder(id), "2024-08-01", 5, "4.00", null, null, null, attributes("A"))),
                409, CONFLICT);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(6);
        jdbc.update("UPDATE stock_lot SET repair_quantity = 0 WHERE id = ?", id);
        jdbc.update("INSERT INTO stock_movement (stock_lot_id, movement_type, quantity_delta, repair_delta, written_off_delta, exempt_delta, created_at) "
                + "VALUES (?, 'EXEMPTION', 0, 0, 0, 1, UTC_TIMESTAMP(6))", id);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, unique("exempt"), purchaseOrder(id), "2024-08-01", 5, "4.00", null, null, null, attributes("A"))),
                409, CONFLICT);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(6);
        assertError(exchange("PUT", "/api/v1/stock-lots/999999999", adminToken, body(
                masters, unique("missing"), unique("PO"), "2024-08-01", 1, "1", null, null, null, attributes("A"))),
                404, INVALID);
    }

    @Test
    void transferLocksPurchaseHistoryAndAllowsDescriptiveCorrections() throws Exception {
        Masters masters = masters("xfer", "Size");
        Masters other = masters("xfer-other", "Size");
        long id = create(masters, unique("xfer-lot"), 9);
        insertTransfer(id);
        String renamed = unique("xfer-renamed");
        MvcResult ok = exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, purchaseOrder(id), "2024-07-01", 9, "4.00", "bin-2", "PART-2", "SER-2", attributes("A")));
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT name FROM stock_lot WHERE id = ?", String.class, id)).isEqualTo(renamed);
        assertThat(jdbc.queryForObject("SELECT rack_no FROM stock_lot WHERE id = ?", String.class, id)).isEqualTo("BIN-2");
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters.withVendorAndUnit(other.vendorId, masters.unitId), renamed, purchaseOrder(id), "2024-07-01", 9, "4.00",
                "bin-2", "PART-2", "SER-2", attributes("A"))), 409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters.withVendorAndUnit(masters.vendorId, other.unitId), renamed, purchaseOrder(id), "2024-07-01", 9, "4.00",
                "bin-2", "PART-2", "SER-2", attributes("A"))), 409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, unique("NEWPO"), "2024-07-01", 9, "4.00", "bin-2", "PART-2", "SER-2", attributes("A"))),
                409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, purchaseOrder(id), "2024-09-02", 9, "4.00", "bin-2", "PART-2", "SER-2", attributes("A"))),
                409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, purchaseOrder(id), "2024-07-01", 9, "5.00", "bin-2", "PART-2", "SER-2", attributes("A"))),
                409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, purchaseOrder(id), "2024-07-01", 8, "4.00", "bin-2", "PART-2", "SER-2", attributes("A"))),
                409, CONFLICT);
        assertError(exchange("PUT", "/api/v1/stock-lots/" + id, adminToken, body(
                masters, renamed, purchaseOrder(id), "2024-07-01", 9, "4.00", "bin-2", "PART-2", "SER-2", attributes("Changed"))),
                409, CONFLICT);
        assertThat(count("SELECT on_hand_quantity FROM stock_lot WHERE id = ?", id)).isEqualTo(9);
        assertThat(movementDeltas(id)).containsExactly("RECEIPT:9");
        assertThat(jdbc.queryForObject("SELECT quantity FROM transfer_line WHERE stock_lot_id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void searchFiltersPaginationAndZeroQuantityLots() throws Exception {
        String token = unique("search");
        Masters paper = masters(token + "-paper", "Size");
        Masters toner = masters(token + "-toner", "Grade");
        long older = createNamed(paper, token + "-alpha", "2019-05-05", 3, "shelf-1");
        long newer = createNamed(toner, token + "-beta", "2020-01-15", 2, "shelf-2");
        exchange("PUT", "/api/v1/stock-lots/" + older, adminToken, body(
                paper, token + "-alpha", purchaseOrder(older), "2019-05-05", 0, "4.00", "shelf-1", null, null, attributes("A")));
        MvcResult page = exchange("GET", "/api/v1/stock-lots?name=" + token + "&page=0&size=1", adminToken, null);
        assertThat(page.getResponse().getStatus()).isEqualTo(200);
        DocumentContext json = JsonPath.parse(page.getResponse().getContentAsString());
        assertThat(json.read("$.page", Integer.class)).isZero();
        assertThat(json.read("$.size", Integer.class)).isEqualTo(1);
        assertThat(json.read("$.totalElements", Integer.class)).isEqualTo(2);
        assertThat(json.read("$.content[0].id", Number.class).longValue()).isEqualTo(newer);
        MvcResult defaults = exchange("GET", "/api/v1/stock-lots?name=" + token, adminToken, null);
        DocumentContext defaultJson = JsonPath.parse(defaults.getResponse().getContentAsString());
        assertThat(defaultJson.read("$.page", Integer.class)).isZero();
        assertThat(defaultJson.read("$.size", Integer.class)).isEqualTo(20);
        assertThat(defaultJson.read("$.content[0].id", Number.class).longValue()).isEqualTo(newer);
        MvcResult byName = exchange("GET", "/api/v1/stock-lots?name=" + (token + "-ALPHA").toLowerCase(), adminToken, null);
        assertThat(JsonPath.parse(byName.getResponse().getContentAsString()).read("$.totalElements", Integer.class)).isEqualTo(1);
        assertThat(exchange("GET", "/api/v1/stock-lots?name=" + token + "&categoryId=" + paper.categoryId, adminToken, null)
                .getResponse().getContentAsString()).contains(token + "-alpha");
        assertThat(JsonPath.parse(exchange("GET", "/api/v1/stock-lots?name=" + token + "&vendorId=" + toner.vendorId, adminToken, null)
                .getResponse().getContentAsString()).read("$.totalElements", Integer.class)).isEqualTo(1);
        assertThat(JsonPath.parse(exchange("GET", "/api/v1/stock-lots?name=" + token + "&year=2019", adminToken, null)
                .getResponse().getContentAsString()).read("$.content[0].id", Number.class).longValue()).isEqualTo(older);
        assertThat(JsonPath.parse(exchange("GET",
                "/api/v1/stock-lots?name=" + token + "&purchaseFrom=2019-05-05&purchaseTo=2019-05-05", adminToken, null)
                .getResponse().getContentAsString()).read("$.totalElements", Integer.class)).isEqualTo(1);
        assertError(exchange("GET", "/api/v1/stock-lots?purchaseFrom=2020-02-02&purchaseTo=2020-01-01", adminToken, null), 400, INVALID);
        assertError(exchange("GET", "/api/v1/stock-lots?year=0", adminToken, null), 400, INVALID);
        assertError(exchange("GET", "/api/v1/stock-lots?purchaseFrom=2020-13-40", adminToken, null), 400, INVALID);
        assertThat(JsonPath.parse(exchange("GET", "/api/v1/stock-lots?name=" + token + "&rackNo=shelf-2", adminToken, null)
                .getResponse().getContentAsString()).read("$.content[0].id", Number.class).longValue()).isEqualTo(newer);
        assertThat(JsonPath.parse(exchange("GET", "/api/v1/stock-lots?name=" + token + "&available=true", adminToken, null)
                .getResponse().getContentAsString()).read("$.totalElements", Integer.class)).isEqualTo(1);
        assertThat(JsonPath.parse(exchange("GET", "/api/v1/stock-lots?name=" + token + "&available=false", adminToken, null)
                .getResponse().getContentAsString()).read("$.totalElements", Integer.class)).isEqualTo(2);
        MvcResult sorted = exchange("GET", "/api/v1/stock-lots?name=" + token + "&sort=name,asc", adminToken, null);
        assertThat(JsonPath.parse(sorted.getResponse().getContentAsString()).read("$.content[0].name", String.class))
                .isEqualTo(token + "-alpha");
        assertError(exchange("GET", "/api/v1/stock-lots?sort=rate,asc", adminToken, null), 400, INVALID);
        assertError(exchange("GET", "/api/v1/stock-lots?size=101", adminToken, null), 400, INVALID);
        assertError(exchange("GET", "/api/v1/stock-lots?page=-1", adminToken, null), 400, INVALID);
    }

    @Test
    void createDoesNotLogSensitiveValues() throws Exception {
        Masters masters = masters("private", "Size");
        String name = "Lot-" + unique("PRIVATE-NAME");
        String serial = "SER-" + unique("PRIVATE-SERIAL");
        String order = "PO-" + unique("PRIVATE-ORDER");
        Logger application = (Logger) LoggerFactory.getLogger("com.smartinventory");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        application.addAppender(appender);
        MvcResult result;
        try {
            result = exchange("POST", "/api/v1/stock-lots", adminToken, body(
                    masters, name, order, "2023-12-12", 4, "418.25", null, null, serial, attributes("SECRET-VALUE")));
        } finally {
            application.detachAppender(appender);
        }
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        long id = idOf(result);
        String detail = auditDetail("STOCK_LOT_CREATED", id);
        assertThat(detail).doesNotContain(name, serial, order, "418.25", "SECRET-VALUE");
        String logs = appender.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", (left, right) -> left + "\n" + right);
        assertThat(logs).doesNotContain(name, serial, order, "418.25", "SECRET-VALUE");
        assertThat(jdbc.queryForObject(
                "SELECT actor_user_id FROM audit_event WHERE entity_type = 'STOCK_LOT' AND entity_id = ? AND action = 'STOCK_LOT_CREATED'",
                Long.class, id)).isEqualTo(adminUserId);
        assertThat(jdbc.queryForObject(
                "SELECT ip_address FROM audit_event WHERE entity_type = 'STOCK_LOT' AND entity_id = ? AND action = 'STOCK_LOT_CREATED'",
                String.class, id)).isEqualTo(CLIENT_IP);
        assertThat(storeUserId).isPositive();
    }

    @Test
    void failedCreateRollsBackLotMovementAndAudit() {
        Masters masters = masters("rollback", "Size");
        String name = unique("rollback-lot");
        int lots = count("SELECT COUNT(*) FROM stock_lot");
        int movements = count("SELECT COUNT(*) FROM stock_movement");
        int audits = count("SELECT COUNT(*) FROM audit_event WHERE action = 'STOCK_LOT_CREATED'");
        Jwt jwt = Jwt.withTokenValue("rollback")
                .header("alg", "none")
                .subject("999999999")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2026-01-01T00:15:00Z"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        try {
            assertThatThrownBy(() -> stockLots.create(new StockLotRequest(
                    name, masters.categoryId, masters.vendorId, masters.unitId, unique("PO"),
                    LocalDate.of(2024, 7, 1), 3, new BigDecimal("1.00"),
                    List.of(new AttributeValueRequest(1, "A")), null, null, null),
                    new MockHttpServletRequest()))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
        assertThat(count("SELECT COUNT(*) FROM stock_lot")).isEqualTo(lots);
        assertThat(count("SELECT COUNT(*) FROM stock_movement")).isEqualTo(movements);
        assertThat(count("SELECT COUNT(*) FROM audit_event WHERE action = 'STOCK_LOT_CREATED'")).isEqualTo(audits);
        assertThat(count("SELECT COUNT(*) FROM stock_lot WHERE name = ?", name)).isZero();
    }

    private long create(Masters masters, String name, int quantity) throws Exception {
        return create(masters, name, quantity, "4.00", null, null);
    }

    private long create(Masters masters, String name, int quantity, String rate, String rack, String serial) throws Exception {
        MvcResult result = exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, name, unique("PO"), "2024-07-01", quantity, rate, rack, null, serial, attributes("A", "B").replace(
                        ",{\"position\":2,\"value\":\"B\"}", masters.labels.length == 1 ? "" : ",{\"position\":2,\"value\":\"B\"}")));
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return idOf(result);
    }

    private long createNamed(Masters masters, String name, String date, int quantity, String rack) throws Exception {
        MvcResult result = exchange("POST", "/api/v1/stock-lots", adminToken, body(
                masters, name, unique("PO"), date, quantity, "4.00", rack, null, null, attributes("A")));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return idOf(result);
    }

    private void insertTransfer(long lotId) {
        long branchId = GeneratedIds.insert(jdbc,
                "INSERT INTO branch_office (name, active, created_at, updated_at) VALUES (?, 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique("branch"));
        long transferId = GeneratedIds.insert(jdbc,
                "INSERT INTO transfer (request_number, branch_office_id, transfer_date, created_by_id, created_at, updated_at) "
                        + "VALUES (?, ?, '2024-09-01', ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique("TR"), branchId, adminUserId);
        GeneratedIds.insert(jdbc,
                "INSERT INTO transfer_line (transfer_id, stock_lot_id, quantity, rate, outstanding_quantity, status) "
                        + "VALUES (?, ?, 1, 4.00, 1, 'OPEN')",
                transferId, lotId);
    }

    private Masters masters(String prefix, String... labels) {
        return masters(prefix, true, labels);
    }

    private Masters masters(String prefix, boolean active, String... labels) {
        long categoryId = GeneratedIds.insert(jdbc,
                "INSERT INTO category (name, returnable, low_stock_threshold, active, created_at, updated_at) "
                        + "VALUES (?, 1, 0, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique(prefix + "-cat"), active);
        for (int index = 0; index < labels.length; index++) {
            jdbc.update("INSERT INTO category_attribute (category_id, position, label) VALUES (?, ?, ?)",
                    categoryId, index + 1, labels[index]);
        }
        long vendorId = GeneratedIds.insert(jdbc,
                "INSERT INTO vendor (name, active, created_at, updated_at) VALUES (?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique(prefix + "-ven"), active);
        long unitId = GeneratedIds.insert(jdbc,
                "INSERT INTO unit (name, active, created_at, updated_at) VALUES (?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique(prefix + "-unit"), active);
        return new Masters(categoryId, vendorId, unitId, labels);
    }

    private String body(Masters masters, String name, String order, String date, int quantity, String rate,
                        String rack, String parts, String serial, String attributes) {
        return "{\"name\":" + js(name)
                + ",\"categoryId\":" + masters.categoryId
                + ",\"vendorId\":" + masters.vendorId
                + ",\"unitId\":" + masters.unitId
                + ",\"purchaseOrderNo\":" + js(order)
                + ",\"purchaseDate\":" + js(date)
                + ",\"quantity\":" + quantity
                + ",\"rate\":" + rate
                + ",\"attributes\":" + attributes
                + ",\"rackNo\":" + js(rack)
                + ",\"partsNumber\":" + js(parts)
                + ",\"serialNumber\":" + js(serial)
                + "}";
    }

    private static String attributes(String... values) {
        StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < values.length; index++) {
            if (index > 0) {
                json.append(',');
            }
            json.append("{\"position\":").append(index + 1).append(",\"value\":").append(js(values[index])).append('}');
        }
        return json.append(']').toString();
    }

    private String purchaseOrder(long id) {
        return jdbc.queryForObject("SELECT purchase_order_no FROM stock_lot WHERE id = ?", String.class, id);
    }

    private String auditDetail(String action, long id) {
        List<String> details = jdbc.query(
                "SELECT detail FROM audit_event WHERE action = ? AND entity_type = 'STOCK_LOT' AND entity_id = ? ORDER BY id DESC",
                (rs, row) -> rs.getString(1), action, id);
        assertThat(details).isNotEmpty();
        return details.get(0);
    }

    private List<String> movementDeltas(long id) {
        return jdbc.query(
                "SELECT movement_type, quantity_delta FROM stock_movement WHERE stock_lot_id = ? ORDER BY id",
                (rs, row) -> rs.getString(1) + ":" + rs.getInt(2), id);
    }

    private List<String> storedAttributes(long id) {
        return jdbc.query(
                "SELECT position, attribute_value FROM stock_lot_attribute WHERE stock_lot_id = ? ORDER BY position",
                (rs, row) -> rs.getInt(1) + ":" + rs.getString(2), id);
    }

    private long idOf(MvcResult result) throws Exception {
        return JsonPath.parse(result.getResponse().getContentAsString()).read("$.id", Number.class).longValue();
    }

    private MvcResult exchange(String method, String path, String token, String body) throws Exception {
        MockHttpServletRequestBuilder request = switch (method) {
            case "GET" -> get(path);
            case "POST" -> post(path);
            case "PUT" -> put(path);
            default -> throw new IllegalArgumentException(method);
        };
        request.with(servletRequest -> {
            servletRequest.setRemoteAddr(CLIENT_IP);
            return servletRequest;
        });
        request.header("X-Forwarded-For", SPOOFED_IP);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        } else if (!"GET".equals(method)) {
            request.cookie(new Cookie("XSRF-TOKEN", csrfToken)).header("X-XSRF-TOKEN", csrfToken);
        }
        return mockMvc.perform(request).andReturn();
    }

    private void assertError(MvcResult result, int status, String message) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(status);
        assertThat(JsonPath.parse(result.getResponse().getContentAsString()).read("$.message", String.class)).isEqualTo(message);
    }

    private String insertUser(String username, String role) {
        jdbc.update(
                "INSERT INTO app_user (username, password_hash, role, failed_attempt_count, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, 0, 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                username, PASSWORD_HASH, role);
        return username;
    }

    private long userId(String username) {
        Long id = jdbc.queryForObject("SELECT id FROM app_user WHERE username = ?", Long.class, username);
        return id == null ? 0 : id;
    }

    private MvcResult login(String username) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":" + js(username) + ",\"password\":" + js(PASSWORD) + "}"))
                .andReturn();
    }

    private String accessToken(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return JsonPath.parse(result.getResponse().getContentAsString()).read("$.accessToken", String.class);
    }

    private String issueCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        for (Cookie cookie : result.getResponse().getCookies()) {
            if ("XSRF-TOKEN".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        throw new AssertionError("csrf setup did not return XSRF-TOKEN");
    }

    private int count(String sql, Object... args) {
        Integer count = jdbc.queryForObject(sql, Integer.class, args);
        return count == null ? 0 : count;
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String uniquePrefix(String prefix) {
        return prefix;
    }

    private static String js(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private record Masters(long categoryId, long vendorId, long unitId, String[] labels) {
        private Masters withVendorAndUnit(long vendor, long unit) {
            return new Masters(categoryId, vendor, unit, labels);
        }
    }
}
