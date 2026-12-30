package com.smartinventory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.smartinventory.support.GeneratedIds;
import com.smartinventory.support.MasterMySql;
import com.smartinventory.support.TestSecrets;
import jakarta.servlet.http.Cookie;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import static com.smartinventory.Step2AuthenticationRedTest.PASSWORD;
import static com.smartinventory.Step2AuthenticationRedTest.PASSWORD_HASH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Master-data HTTP contract. These tests exercise the real security filter chain.
 * Authenticated calls assert the approved status, so a missing controller fails them with 404.
 *
 * <p>Stage A capped page size at 100 and did not choose the default. The default under test is
 * Spring Data's page 0, size 20. Category attribute responses are JSON arrays of labels in
 * position order. Successful writes return 200.
 *
 * <p>Name, address, phone, district, and label limits are the V1 column lengths:
 * name VARCHAR(150), address VARCHAR(500), phone VARCHAR(32), district VARCHAR(120),
 * category_attribute.label VARCHAR(120).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = {
        "app.rate-limit.login-per-ip=1000",
        "app.rate-limit.login-per-username=1000",
        "app.rate-limit.refresh-per-ip=1000"
})
class MasterDataRedTest {

    private static final String INVALID = "The request is invalid";
    private static final String CONFLICT = "The request conflicts with existing data";
    private static final String FORBIDDEN = "You do not have access to this resource";
    private static final String UNAUTHORIZED = "Authentication is required";
    private static final String CLIENT_IP = "203.0.113.9";
    private static final String SPOOFED_IP = "198.51.100.20";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int NAME_MAX = 150;
    private static final int ADDRESS_MAX = 500;
    private static final int PHONE_MAX = 32;
    private static final int DISTRICT_MAX = 120;
    private static final int LABEL_MAX = 120;
    private static final String SEED_ADDRESS = "Road 1";
    private static final String SEED_PHONE = "5550100";
    private static final String SEED_DISTRICT = "Hill";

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

    private String adminToken;
    private String storeToken;
    private String auditToken;
    private String csrfToken;
    private long adminUserId;

    @BeforeAll
    void signIn() throws Exception {
        String admin = insertUser(unique("admin"), "ADMIN");
        adminUserId = userId(admin);
        adminToken = accessToken(login(admin));
        storeToken = accessToken(login(insertUser(unique("store"), "STOREKEEPER")));
        auditToken = accessToken(login(insertUser(unique("audit"), "AUDITOR")));
        csrfToken = issueCsrf();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void listAuthorization(MasterType type) throws Exception {
        seed(type, unique("listed"), true);
        SoftAssertions softly = new SoftAssertions();
        expect(softly, "ADMIN", exchange("GET", type.collection(), adminToken, null), 200);
        expect(softly, "STOREKEEPER", exchange("GET", type.collection(), storeToken, null), 200);
        expect(softly, "AUDITOR", exchange("GET", type.collection(), auditToken, null), 200);
        expect(softly, "no token", exchange("GET", type.collection(), null, null), 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void getByIdAuthorization(MasterType type) throws Exception {
        String name = unique("shown");
        long id = seed(type, name, true);
        SoftAssertions softly = new SoftAssertions();
        expect(softly, "ADMIN", exchange("GET", type.item(id), adminToken, null), 200);
        expect(softly, "STOREKEEPER", exchange("GET", type.item(id), storeToken, null), 200);
        expect(softly, "AUDITOR", exchange("GET", type.item(id), auditToken, null), 200);
        expect(softly, "no token", exchange("GET", type.item(id), null, null), 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void createAuthorization(MasterType type) throws Exception {
        SoftAssertions softly = new SoftAssertions();
        assertWrite(softly, "ADMIN", type, adminToken, 200);
        assertWrite(softly, "STOREKEEPER", type, storeToken, 403);
        assertWrite(softly, "AUDITOR", type, auditToken, 403);
        assertWrite(softly, "no token", type, null, 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void updateAuthorization(MasterType type) throws Exception {
        SoftAssertions softly = new SoftAssertions();
        assertUpdate(softly, "ADMIN", type, adminToken, 200);
        assertUpdate(softly, "STOREKEEPER", type, storeToken, 403);
        assertUpdate(softly, "AUDITOR", type, auditToken, 403);
        assertUpdate(softly, "no token", type, null, 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void deactivateAuthorization(MasterType type) throws Exception {
        SoftAssertions softly = new SoftAssertions();
        assertActivation(softly, "ADMIN", type, adminToken, "deactivate", true, 200);
        assertActivation(softly, "STOREKEEPER", type, storeToken, "deactivate", true, 403);
        assertActivation(softly, "AUDITOR", type, auditToken, "deactivate", true, 403);
        assertActivation(softly, "no token", type, null, "deactivate", true, 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void activateAuthorization(MasterType type) throws Exception {
        SoftAssertions softly = new SoftAssertions();
        assertActivation(softly, "ADMIN", type, adminToken, "activate", false, 200);
        assertActivation(softly, "STOREKEEPER", type, storeToken, "activate", false, 403);
        assertActivation(softly, "AUDITOR", type, auditToken, "activate", false, 403);
        assertActivation(softly, "no token", type, null, "activate", false, 401);
        softly.assertAll();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void getByIdReturnsTheStoredRecord(MasterType type) throws Exception {
        String name = unique("detail");
        long id = seed(type, name, true);
        MvcResult result = exchange("GET", type.item(id), adminToken, null);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String body = result.getResponse().getContentAsString();
        DocumentContext json = JsonPath.parse(body);
        assertThat(readLong(json, "$.id")).isEqualTo(id);
        assertThat(json.read("$.name", String.class)).isEqualTo(name);
        assertThat(json.read("$.active", Boolean.class)).isTrue();
        switch (type) {
            case CATEGORY -> {
                assertThat(json.read("$.returnable", Boolean.class)).isTrue();
                assertThat(readStrings(json, "$.attributes")).containsExactly("Size");
                assertThat(json.read("$.lowStockThreshold", Integer.class)).isZero();
                assertThat(body).doesNotContain("low_stock_threshold");
                assertThat(jdbc.queryForObject("SELECT low_stock_threshold FROM category WHERE id = ?", Integer.class, id)).isZero();
            }
            case VENDOR -> {
                assertThat(json.read("$.address", String.class)).isEqualTo(SEED_ADDRESS);
                assertThat(json.read("$.phone", String.class)).isEqualTo(SEED_PHONE);
            }
            case BRANCH_OFFICE -> {
                assertThat(json.read("$.address", String.class)).isEqualTo(SEED_ADDRESS);
                assertThat(json.read("$.district", String.class)).isEqualTo(SEED_DISTRICT);
                assertThat(json.read("$.phone", String.class)).isEqualTo(SEED_PHONE);
            }
            case UNIT -> assertThat(body).contains(name);
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void getByIdReturnsAnInactiveRecord(MasterType type) throws Exception {
        String name = unique("asleep-detail");
        long id = seed(type, name, false);
        MvcResult result = exchange("GET", type.item(id), storeToken, null);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        DocumentContext json = JsonPath.parse(result.getResponse().getContentAsString());
        assertThat(readLong(json, "$.id")).isEqualTo(id);
        assertThat(json.read("$.name", String.class)).isEqualTo(name);
        assertThat(json.read("$.active", Boolean.class)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void leadingAndTrailingWhitespaceIsTrimmed(MasterType type) throws Exception {
        String name = unique("trimmed");
        MvcResult result = exchange("POST", type.collection(), adminToken, createBody(type, " \t" + name + "\n "));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(JsonPath.parse(result.getResponse().getContentAsString()).read("$.name", String.class)).isEqualTo(name);
        assertThat(storedName(type, jsonId(result))).isEqualTo(name);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void blankNameIsRejected(MasterType type) throws Exception {
        assertError(exchange("POST", type.collection(), adminToken, createBody(type, "")), 400, INVALID);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void whitespaceOnlyNameIsRejected(MasterType type) throws Exception {
        assertError(exchange("POST", type.collection(), adminToken, createBody(type, " \t\n ")), 400, INVALID);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void nameAtTheV1MaximumIsAccepted(MasterType type) throws Exception {
        String name = nameOfLength(NAME_MAX);
        MvcResult result = exchange("POST", type.collection(), adminToken, createBody(type, name));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(JsonPath.parse(result.getResponse().getContentAsString()).read("$.name", String.class)).isEqualTo(name);
        assertThat(storedName(type, jsonId(result))).hasSize(NAME_MAX);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void nameLongerThanTheV1MaximumIsRejected(MasterType type) throws Exception {
        String name = nameOfLength(NAME_MAX + 1);
        assertError(exchange("POST", type.collection(), adminToken, createBody(type, name)), 400, INVALID);
        assertThat(countNamed(type, name)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void activeNameUniquenessIsCaseInsensitive(MasterType type) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String name = "Alpha-" + suffix;
        String lower = "alpha-" + suffix;
        MvcResult first = exchange("POST", type.collection(), adminToken, createBody(type, name));
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        MvcResult second = exchange("POST", type.collection(), adminToken, createBody(type, lower));
        assertError(second, 409, CONFLICT);
        assertThat(countNamed(type, name)).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void deactivatedNameCanBeReusedByAnotherActiveRecord(MasterType type) throws Exception {
        String name = unique("reuse");
        MvcResult created = exchange("POST", type.collection(), adminToken, createBody(type, name));
        assertThat(created.getResponse().getStatus()).isEqualTo(200);
        long id = jsonId(created);
        MvcResult deactivated = exchange("POST", type.command(id, "deactivate"), adminToken, null);
        assertThat(deactivated.getResponse().getStatus()).isEqualTo(200);
        MvcResult reused = exchange("POST", type.collection(), adminToken, createBody(type, name));
        assertThat(reused.getResponse().getStatus()).isEqualTo(200);
        assertThat(countNamed(type, name)).isEqualTo(2);
        assertThat(countActiveNamed(type, name)).isEqualTo(1);
        assertThat(isActive(type, id)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void inactiveRecordCanBeReactivatedWhenNoActiveRecordHasTheSameName(MasterType type) throws Exception {
        String name = unique("wake");
        long id = seed(type, name, false);
        MvcResult result = exchange("POST", type.command(id, "activate"), adminToken, null);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(isActive(type, id)).isTrue();
        assertThat(storedName(type, id)).isEqualTo(name);
        String detail = assertAudit("MASTER_ACTIVATED", type.entityType(), id, "active");
        assertThat(detail).doesNotContain(name);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void inactiveRecordCannotBeReactivatedWhenAnotherActiveRecordHasTheSameName(MasterType type) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String inactiveName = "Shared-" + suffix;
        String activeName = "shared-" + suffix;
        long inactiveId;
        try {
            inactiveId = seed(type, inactiveName, false);
            seed(type, activeName, true);
        } catch (DataAccessException ex) {
            fail("Cannot seed an inactive row and an active row with the same name until V3 active-only uniqueness exists: "
                    + root(ex));
            return;
        }
        MvcResult result = exchange("POST", type.command(inactiveId, "activate"), adminToken, null);
        assertError(result, 409, CONFLICT);
        assertThat(isActive(type, inactiveId)).isFalse();
        assertThat(auditCount("MASTER_ACTIVATED", type.entityType(), inactiveId)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void updatingAnInactiveRecordIsRejectedAndDoesNotReactivateIt(MasterType type) throws Exception {
        String name = unique("frozen");
        long id = seed(type, name, false);
        MvcResult result = exchange("PUT", type.item(id), adminToken, updateBody(type, unique("changed")));
        assertError(result, 409, CONFLICT);
        assertThat(isActive(type, id)).isFalse();
        assertThat(storedName(type, id)).isEqualTo(name);
        assertThat(auditCount("MASTER_UPDATED", type.entityType(), id)).isZero();
        assertThat(auditCount("MASTER_ACTIVATED", type.entityType(), id)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void activatingAnAlreadyActiveRecordIsRejected(MasterType type) throws Exception {
        String name = unique("already-on");
        long id = seed(type, name, true);
        MvcResult result = exchange("POST", type.command(id, "activate"), adminToken, null);
        assertError(result, 409, CONFLICT);
        assertThat(isActive(type, id)).isTrue();
        assertThat(auditCount("MASTER_ACTIVATED", type.entityType(), id)).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void deactivatingAnAlreadyInactiveRecordIsRejected(MasterType type) throws Exception {
        long id = seed(type, unique("already-off"), false);
        MvcResult result = exchange("POST", type.command(id, "deactivate"), adminToken, null);
        assertError(result, 409, CONFLICT);
        assertThat(exists(type, id)).isTrue();
        assertThat(isActive(type, id)).isFalse();
        assertThat(auditCount("MASTER_DEACTIVATED", type.entityType(), id)).isZero();
    }

    @Test
    void categoryRequiresReturnableAndAtLeastOneAttribute() throws Exception {
        String name = unique("spec");
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                "{\"name\":" + js(name) + ",\"attributes\":[\"Size\"]}"), 400, INVALID);
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("none"), true)), 400, INVALID);
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                "{\"name\":" + js(unique("null-spec")) + ",\"returnable\":true,\"attributes\":null}"), 400, INVALID);
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("blanks"), true, "", "   ")), 400, INVALID);
    }

    @Test
    void elevenAttributesAreRejectedAndTenAreAccepted() throws Exception {
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("eleven"), true, labels(11))), 400, INVALID);
        String name = unique("ten");
        MvcResult accepted = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(name, true, labels(10)));
        assertThat(accepted.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(accepted), labels(10));
        MvcResult withTrailingBlanks = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("ten-blanks"), true, concat(labels(10), "", "  ")));
        assertThat(withTrailingBlanks.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(withTrailingBlanks), labels(10));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("attributeGaps")
    void gapInAttributeLabelsIsRejected(String gap, String[] labels) throws Exception {
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("gap"), true, labels)), 400, INVALID);
    }

    @Test
    void trailingBlankLabelsAreIgnoredAndLabelsAreTrimmed() throws Exception {
        MvcResult trailing = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("trail"), true, "Size", "Color", "", "  "));
        assertThat(trailing.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(trailing), "Size", "Color");
        assertThat(readStrings(JsonPath.parse(trailing.getResponse().getContentAsString()), "$.attributes"))
                .containsExactly("Size", "Color");

        MvcResult trimmed = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("label-trim"), true, " \tSize ", " Color\n"));
        assertThat(trimmed.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(trimmed), "Size", "Color");
    }

    @Test
    void duplicateAttributeLabelsAreAllowed() throws Exception {
        MvcResult result = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("dup-label"), true, "Color", "Color"));
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(result), "Color", "Color");
    }

    @Test
    void attributeLabelUsesTheV1ColumnLength() throws Exception {
        String accepted = "L".repeat(LABEL_MAX);
        MvcResult ok = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("label-max"), true, accepted));
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(jsonId(ok), accepted);
        assertError(exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                categoryBody(unique("label-over"), true, "L".repeat(LABEL_MAX + 1))), 400, INVALID);
    }

    @Test
    void createdCategoryStoresAndReturnsLowStockThresholdWithZeroDefault() throws Exception {
        MvcResult result = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                "{\"name\":" + js(unique("threshold")) + ",\"returnable\":false,\"attributes\":[\"Size\"],\"lowStockThreshold\":99}");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String body = result.getResponse().getContentAsString();
        assertThat(JsonPath.parse(body).read("$.lowStockThreshold", Integer.class)).isEqualTo(99);
        assertThat(body).doesNotContain("low_stock_threshold");
        assertThat(JsonPath.parse(body).read("$.returnable", Boolean.class)).isFalse();
        Integer threshold = jdbc.queryForObject(
                "SELECT low_stock_threshold FROM category WHERE id = ?", Integer.class, jsonId(result));
        assertThat(threshold).isEqualTo(99);

        MvcResult defaultResult = exchange("POST", MasterType.CATEGORY.collection(), adminToken,
                "{\"name\":" + js(unique("threshold")) + ",\"returnable\":false,\"attributes\":[\"Size\"]}");
        assertThat(defaultResult.getResponse().getStatus()).isEqualTo(200);
        String defaultBody = defaultResult.getResponse().getContentAsString();
        assertThat(JsonPath.parse(defaultBody).read("$.lowStockThreshold", Integer.class)).isZero();
        assertThat(defaultBody).doesNotContain("low_stock_threshold");
        Integer defaultThreshold = jdbc.queryForObject(
                "SELECT low_stock_threshold FROM category WHERE id = ?", Integer.class, jsonId(defaultResult));
        assertThat(defaultThreshold).isZero();
    }

    @Test
    void changingAttributesOfAReferencedCategoryIsRejected() throws Exception {
        Referenced ref = seedReferenced(unique("change"));
        assertAttributeChangeRejected(ref, "Size", "Weight");
    }

    @Test
    void reorderingAttributesOfAReferencedCategoryIsRejected() throws Exception {
        Referenced ref = seedReferenced(unique("order"));
        assertAttributeChangeRejected(ref, "Color", "Size");
    }

    @Test
    void addingAnAttributeToAReferencedCategoryIsRejected() throws Exception {
        Referenced ref = seedReferenced(unique("add"));
        assertAttributeChangeRejected(ref, "Size", "Color", "Weight");
    }

    @Test
    void removingAnAttributeFromAReferencedCategoryIsRejected() throws Exception {
        Referenced ref = seedReferenced(unique("remove"));
        assertAttributeChangeRejected(ref, "Size");
    }

    @Test
    void changingOnlyTheCategoryNameIsAllowedWhenAStockLotReferencesIt() throws Exception {
        Referenced ref = seedReferenced(unique("rename"));
        String renamed = unique("renamed-cat");
        MvcResult result = putCategory(ref.categoryId(), renamed, true, "Size", "Color");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(storedName(MasterType.CATEGORY, ref.categoryId())).isEqualTo(renamed);
        assertThat(returnable(ref.categoryId())).isTrue();
        assertAttributes(ref.categoryId(), "Size", "Color");
        String detail = assertAudit("MASTER_UPDATED", "CATEGORY", ref.categoryId(), "name");
        assertThat(detail).doesNotContain("attributes").doesNotContain("Size").doesNotContain("Color").doesNotContain(renamed);
    }

    @Test
    void changingOnlyReturnableIsAllowedWhenAStockLotReferencesTheCategory() throws Exception {
        Referenced ref = seedReferenced(unique("flag"));
        String name = storedName(MasterType.CATEGORY, ref.categoryId());
        MvcResult result = putCategory(ref.categoryId(), name, false, "Size", "Color");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(returnable(ref.categoryId())).isFalse();
        assertThat(storedName(MasterType.CATEGORY, ref.categoryId())).isEqualTo(name);
        assertAttributes(ref.categoryId(), "Size", "Color");
        String detail = assertAudit("MASTER_UPDATED", "CATEGORY", ref.categoryId(), "returnable");
        assertThat(detail).doesNotContain("\"name\"").doesNotContain("attributes").doesNotContain(name)
                .doesNotContain("Size").doesNotContain("Color");
    }

    @Test
    void submittingAnUnchangedNormalizedAttributeListIsAllowed() throws Exception {
        Referenced exact = seedReferenced(unique("same"));
        String exactName = storedName(MasterType.CATEGORY, exact.categoryId());
        MvcResult same = putCategory(exact.categoryId(), exactName, true, "Size", "Color");
        assertThat(same.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(exact.categoryId(), "Size", "Color");

        Referenced padded = seedReferenced(unique("padded"));
        String paddedName = storedName(MasterType.CATEGORY, padded.categoryId());
        MvcResult trailing = putCategory(padded.categoryId(), paddedName, true, "Size", "Color", "", "  ");
        assertThat(trailing.getResponse().getStatus()).isEqualTo(200);
        assertAttributes(padded.categoryId(), "Size", "Color");
        assertThat(auditDetails("CATEGORY", padded.categoryId())).noneMatch(detail ->
                detail != null && (detail.contains("Size") || detail.contains("Color")));
    }

    @Test
    void deactivatingAReferencedCategoryKeepsTheRowAndTheForeignKey() throws Exception {
        Referenced ref = seedReferenced(unique("cat-ref"));
        assertReferencedDeactivation(MasterType.CATEGORY, ref.categoryId(),
                "SELECT category_id FROM stock_lot WHERE id = ?", ref.lotId());
    }

    @Test
    void deactivatingAReferencedVendorKeepsTheRowAndTheForeignKey() throws Exception {
        Referenced ref = seedReferenced(unique("ven-ref"));
        assertReferencedDeactivation(MasterType.VENDOR, ref.vendorId(),
                "SELECT vendor_id FROM stock_lot WHERE id = ?", ref.lotId());
    }

    @Test
    void deactivatingAReferencedUnitKeepsTheRowAndTheForeignKey() throws Exception {
        Referenced ref = seedReferenced(unique("unit-ref"));
        assertReferencedDeactivation(MasterType.UNIT, ref.unitId(),
                "SELECT unit_id FROM stock_lot WHERE id = ?", ref.lotId());
    }

    @Test
    void deactivatingAReferencedBranchOfficeKeepsTheRowAndTheForeignKey() throws Exception {
        long branchId = seed(MasterType.BRANCH_OFFICE, unique("branch-ref"), true);
        long transferId = GeneratedIds.insert(jdbc,
                "INSERT INTO transfer (request_number, branch_office_id, transfer_date, created_by_id, created_at, updated_at) "
                        + "VALUES (?, ?, '2026-03-01', ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                unique("TR"), branchId, adminUserId);
        assertReferencedDeactivation(MasterType.BRANCH_OFFICE, branchId,
                "SELECT branch_office_id FROM transfer WHERE id = ?", transferId);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void defaultPageAndSortExcludeInactiveRecords(MasterType type) throws Exception {
        for (int index = 0; index < DEFAULT_PAGE_SIZE + 1; index++) {
            seed(type, String.format("paged-%s-%02d", type.name(), index), true);
        }
        String hidden = "000-hidden-" + type.name();
        seed(type, hidden, false);
        MvcResult result = exchange("GET", type.collection(), auditToken, null);
        int total = countActive(type, true);
        DocumentContext json = assertPage(result, 0, DEFAULT_PAGE_SIZE, total);
        assertThat(readStrings(json, "$.content[*].name")).containsExactlyElementsOf(activeNames(type, "name", true, DEFAULT_PAGE_SIZE));
        assertThat(readBooleans(json, "$.content[*].active")).containsOnly(true);
        assertThat(readStrings(json, "$.content[*].name")).doesNotContain(hidden);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void explicitNameAndIdSortAreSupported(MasterType type) throws Exception {
        seed(type, unique("sort-b"), true);
        seed(type, unique("sort-a"), true);
        MvcResult byName = exchange("GET", type.collection() + "?sort=name,desc&size=" + DEFAULT_PAGE_SIZE, adminToken, null);
        DocumentContext nameJson = assertPage(byName, 0, DEFAULT_PAGE_SIZE, countActive(type, true));
        assertThat(readStrings(nameJson, "$.content[*].name"))
                .containsExactlyElementsOf(activeNames(type, "name", false, DEFAULT_PAGE_SIZE));

        MvcResult byId = exchange("GET", type.collection() + "?sort=id,asc&size=" + DEFAULT_PAGE_SIZE, adminToken, null);
        DocumentContext idJson = assertPage(byId, 0, DEFAULT_PAGE_SIZE, countActive(type, true));
        assertThat(readLongs(idJson, "$.content[*].id"))
                .containsExactlyElementsOf(activeIds(type, DEFAULT_PAGE_SIZE));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void unknownSortFieldIsRejected(MasterType type) throws Exception {
        assertThat(exchange("GET", type.collection() + "?sort=notAField,asc", adminToken, null).getResponse().getStatus())
                .isEqualTo(400);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void pageSizeCannotExceed100(MasterType type) throws Exception {
        assertThat(exchange("GET", type.collection() + "?size=101", adminToken, null).getResponse().getStatus())
                .isEqualTo(400);
        MvcResult accepted = exchange("GET", type.collection() + "?size=100", adminToken, null);
        int total = countActive(type, true);
        DocumentContext json = assertPage(accepted, 0, MAX_PAGE_SIZE, total);
        assertThat(readStrings(json, "$.content[*].name")).hasSize(Math.min(MAX_PAGE_SIZE, total));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void pageBeyondTheLastPageIsEmpty(MasterType type) throws Exception {
        seed(type, unique("tail"), true);
        MvcResult first = exchange("GET", type.collection() + "?size=" + DEFAULT_PAGE_SIZE, adminToken, null);
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        int total = countActive(type, true);
        int pages = readInt(JsonPath.parse(first.getResponse().getContentAsString()), "$.totalPages");
        int beyond = Math.max(pages, 1);
        MvcResult result = exchange("GET", type.collection() + "?page=" + beyond + "&size=" + DEFAULT_PAGE_SIZE, adminToken, null);
        DocumentContext json = assertPage(result, beyond, DEFAULT_PAGE_SIZE, total);
        assertThat(readStrings(json, "$.content[*].name")).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void activeFalseIncludesInactiveRecords(MasterType type) throws Exception {
        String hidden = "000-hidden-filter-" + type.name() + "-" + UUID.randomUUID().toString().substring(0, 8);
        seed(type, hidden, false);
        MvcResult result = exchange("GET", type.collection() + "?active=false&size=100&sort=name,asc", auditor(), null);
        int total = countActive(type, false);
        assertThat(total).isLessThanOrEqualTo(MAX_PAGE_SIZE);
        DocumentContext json = assertPage(result, 0, MAX_PAGE_SIZE, total);
        assertThat(readStrings(json, "$.content[*].name")).containsExactlyElementsOf(inactiveNames(type, MAX_PAGE_SIZE));
        assertThat(readBooleans(json, "$.content[*].active")).containsOnly(false);
        assertThat(readStrings(json, "$.content[*].name")).contains(hidden);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MasterType.class)
    void createUpdateDeactivateAndActivateAreAudited(MasterType type) throws Exception {
        String createdName = "Distinctive-" + unique("audit");
        MvcResult created = exchange("POST", type.collection(), adminToken, createBody(type, createdName));
        assertThat(created.getResponse().getStatus()).as("create must succeed before audit checks").isEqualTo(200);
        long id = jsonId(created);
        assertThat(assertAudit("MASTER_CREATED", type.entityType(), id, "name")).doesNotContain(createdName);

        String renamed = "Distinctive-" + unique("audit-new");
        MvcResult updated = exchange("PUT", type.item(id), adminToken, updateBody(type, renamed));
        assertThat(updated.getResponse().getStatus()).isEqualTo(200);
        assertThat(assertAudit("MASTER_UPDATED", type.entityType(), id, "name"))
                .doesNotContain(createdName).doesNotContain(renamed);

        MvcResult deactivated = exchange("POST", type.command(id, "deactivate"), adminToken, null);
        assertThat(deactivated.getResponse().getStatus()).isEqualTo(200);
        assertThat(assertAudit("MASTER_DEACTIVATED", type.entityType(), id, "active")).doesNotContain(renamed);

        MvcResult activated = exchange("POST", type.command(id, "activate"), adminToken, null);
        assertThat(activated.getResponse().getStatus()).isEqualTo(200);
        assertThat(assertAudit("MASTER_ACTIVATED", type.entityType(), id, "active")).doesNotContain(renamed);
        assertThat(isActive(type, id)).isTrue();
    }

    @Test
    void vendorCreateDoesNotWriteAddressOrPhoneIntoAuditOrLogs() throws Exception {
        String name = unique("HarbourVendor");
        String address = "Dock-41-UNIQUE-ADDR";
        String phone = "55501998841";
        Captured captured = capture(() -> exchange("POST", MasterType.VENDOR.collection(), adminToken,
                vendorBody(name, address, phone)));
        assertThat(captured.result().getResponse().getStatus()).as("create must succeed before privacy checks").isEqualTo(200);
        assertAbsent(captured.logs(), address, phone, name);
        long id = jsonId(captured.result());
        assertAbsent(assertAudit("MASTER_CREATED", "VENDOR", id, "name", "address", "phone"), address, phone, name);
    }

    @Test
    void vendorUpdateDoesNotWriteAddressOrPhoneIntoAuditOrLogs() throws Exception {
        String name = unique("HarbourUpdate");
        String oldAddress = "Dock-41-UNIQUE-ADDR";
        String oldPhone = "55501998841";
        String newAddress = "Dock-42-UNIQUE-ADDR";
        String newPhone = "55501997770";
        long id = insertVendor(name, oldAddress, oldPhone, true);
        Captured captured = capture(() -> exchange("PUT", MasterType.VENDOR.item(id), adminToken,
                vendorBody(name, newAddress, newPhone)));
        assertThat(captured.result().getResponse().getStatus()).as("update must succeed before privacy checks").isEqualTo(200);
        assertAbsent(captured.logs(), oldAddress, oldPhone, newAddress, newPhone, name);
        assertAbsent(assertAudit("MASTER_UPDATED", "VENDOR", id, "address", "phone"),
                oldAddress, oldPhone, newAddress, newPhone, name);
    }

    @Test
    void vendorDeactivateDoesNotWriteAddressOrPhoneIntoAuditOrLogs() throws Exception {
        String name = unique("HarbourOff");
        String address = "Dock-41-UNIQUE-ADDR";
        String phone = "55501998841";
        long id = insertVendor(name, address, phone, true);
        Captured captured = capture(() -> exchange("POST", MasterType.VENDOR.command(id, "deactivate"), adminToken, null));
        assertThat(captured.result().getResponse().getStatus()).as("deactivate must succeed before privacy checks").isEqualTo(200);
        assertAbsent(captured.logs(), address, phone, name);
        assertAbsent(assertAudit("MASTER_DEACTIVATED", "VENDOR", id, "active"), address, phone, name);
        assertThat(isActive(MasterType.VENDOR, id)).isFalse();
    }

    @Test
    void vendorAddressAndPhoneUseV1ColumnLengths() throws Exception {
        SoftAssertions softly = new SoftAssertions();
        MvcResult longAddress = exchange("POST", MasterType.VENDOR.collection(), adminToken,
                vendorBody(unique("addr-over"), "A".repeat(ADDRESS_MAX + 1), "555"));
        softly.assertThat(longAddress.getResponse().getStatus()).as("address over 500").isEqualTo(400);
        MvcResult longPhone = exchange("POST", MasterType.VENDOR.collection(), adminToken,
                vendorBody(unique("phone-over"), "Road", "5".repeat(PHONE_MAX + 1)));
        softly.assertThat(longPhone.getResponse().getStatus()).as("phone over 32").isEqualTo(400);
        MvcResult optional = exchange("POST", MasterType.VENDOR.collection(), adminToken, unitBody(unique("vendor-name-only")));
        softly.assertThat(optional.getResponse().getStatus()).as("address and phone optional").isEqualTo(200);
        if (optional.getResponse().getStatus() == 200) {
            long id = jsonId(optional);
            softly.assertThat(text("SELECT address FROM vendor WHERE id = ?", id)).isNull();
            softly.assertThat(text("SELECT phone FROM vendor WHERE id = ?", id)).isNull();
        }
        softly.assertAll();
    }

    @Test
    void branchAddressDistrictAndPhoneUseV1ColumnLengths() throws Exception {
        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(exchange("POST", MasterType.BRANCH_OFFICE.collection(), adminToken,
                branchBody(unique("b-addr"), "A".repeat(ADDRESS_MAX + 1), "Hill", "555")).getResponse().getStatus())
                .as("address over 500").isEqualTo(400);
        softly.assertThat(exchange("POST", MasterType.BRANCH_OFFICE.collection(), adminToken,
                branchBody(unique("b-dist"), "Road", "D".repeat(DISTRICT_MAX + 1), "555")).getResponse().getStatus())
                .as("district over 120").isEqualTo(400);
        softly.assertThat(exchange("POST", MasterType.BRANCH_OFFICE.collection(), adminToken,
                branchBody(unique("b-phone"), "Road", "Hill", "5".repeat(PHONE_MAX + 1))).getResponse().getStatus())
                .as("phone over 32").isEqualTo(400);
        softly.assertAll();
    }

    static Stream<Arguments> attributeGaps() {
        return Stream.of(
                Arguments.of("leading empty", (Object) new String[] {"", "Size"}),
                Arguments.of("gap in the second position", (Object) new String[] {"Size", "", "Color"}),
                Arguments.of("gap in the third position", (Object) new String[] {"Size", "Color", "", "Weight"}),
                Arguments.of("internal whitespace", (Object) new String[] {"Size", " \t ", "Color"})
        );
    }

    private void assertWrite(SoftAssertions softly, String actor, MasterType type, String token, int expected) throws Exception {
        String name = unique("create-" + actor);
        MvcResult result = exchange("POST", type.collection(), token, createBody(type, name));
        softly.assertThat(result.getResponse().getStatus()).as(actor).isEqualTo(expected);
        softly.assertThat(countNamed(type, name)).as(actor + " rows").isEqualTo(expected == 200 ? 1 : 0);
        expectMessage(softly, actor, result, expected);
    }

    private void assertUpdate(SoftAssertions softly, String actor, MasterType type, String token, int expected) throws Exception {
        String original = unique("before-" + actor);
        long id = seed(type, original, true);
        String renamed = unique("after-" + actor);
        MvcResult result = exchange("PUT", type.item(id), token, updateBody(type, renamed));
        softly.assertThat(result.getResponse().getStatus()).as(actor).isEqualTo(expected);
        softly.assertThat(storedName(type, id)).as(actor + " name").isEqualTo(expected == 200 ? renamed : original);
        softly.assertThat(isActive(type, id)).as(actor + " stays active").isTrue();
        expectMessage(softly, actor, result, expected);
    }

    private void assertActivation(
            SoftAssertions softly,
            String actor,
            MasterType type,
            String token,
            String command,
            boolean currentlyActive,
            int expected
    ) throws Exception {
        long id = seed(type, unique(command + "-" + actor), currentlyActive);
        MvcResult result = exchange("POST", type.command(id, command), token, null);
        softly.assertThat(result.getResponse().getStatus()).as(actor).isEqualTo(expected);
        softly.assertThat(exists(type, id)).as(actor + " row remains").isTrue();
        if (expected == 200) {
            softly.assertThat(isActive(type, id)).as(actor + " active flag").isEqualTo(!"deactivate".equals(command));
        } else {
            softly.assertThat(isActive(type, id)).as(actor + " active flag").isEqualTo(currentlyActive);
        }
        expectMessage(softly, actor, result, expected);
    }

    private void expect(SoftAssertions softly, String actor, MvcResult result, int expected) throws Exception {
        softly.assertThat(result.getResponse().getStatus()).as(actor).isEqualTo(expected);
        expectMessage(softly, actor, result, expected);
    }

    private void expectMessage(SoftAssertions softly, String actor, MvcResult result, int expected) throws Exception {
        if (result.getResponse().getStatus() != expected) {
            return;
        }
        if (expected == 401) {
            softly.assertThat(message(result)).as(actor + " message").isEqualTo(UNAUTHORIZED);
        }
        if (expected == 403) {
            softly.assertThat(message(result)).as(actor + " message").isEqualTo(FORBIDDEN);
        }
    }

    private void assertAttributeChangeRejected(Referenced ref, String... labels) throws Exception {
        String name = storedName(MasterType.CATEGORY, ref.categoryId());
        MvcResult result = putCategory(ref.categoryId(), name, true, labels);
        assertError(result, 409, CONFLICT);
        assertAttributes(ref.categoryId(), "Size", "Color");
        assertThat(jdbc.queryForObject("SELECT category_id FROM stock_lot WHERE id = ?", Long.class, ref.lotId()))
                .isEqualTo(ref.categoryId());
    }

    private void assertReferencedDeactivation(MasterType type, long id, String foreignKeySql, long foreignRowId) throws Exception {
        String name = storedName(type, id);
        MvcResult result = exchange("POST", type.command(id, "deactivate"), adminToken, null);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(exists(type, id)).isTrue();
        assertThat(isActive(type, id)).isFalse();
        assertThat(jdbc.queryForObject(foreignKeySql, Long.class, foreignRowId)).isEqualTo(id);
        String detail = assertAudit("MASTER_DEACTIVATED", type.entityType(), id, "active");
        assertThat(detail).doesNotContain(name);
        MvcResult again = exchange("POST", type.command(id, "deactivate"), adminToken, null);
        assertError(again, 409, CONFLICT);
        assertThat(auditCount("MASTER_DEACTIVATED", type.entityType(), id)).isEqualTo(1);
        assertThat(isActive(type, id)).isFalse();
        assertThat(exists(type, id)).isTrue();
    }

    private MvcResult putCategory(long id, String name, boolean returnable, String... attributes) throws Exception {
        return exchange("PUT", MasterType.CATEGORY.item(id), adminToken, categoryBody(name, returnable, attributes));
    }

    private DocumentContext assertPage(MvcResult result, int page, int size, int total) throws Exception {
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        DocumentContext json = JsonPath.parse(result.getResponse().getContentAsString());
        assertThat(readInt(json, "$.page")).isEqualTo(page);
        assertThat(readInt(json, "$.size")).isEqualTo(size);
        assertThat(readInt(json, "$.totalElements")).isEqualTo(total);
        int pages = total == 0 ? 0 : (total + size - 1) / size;
        assertThat(readInt(json, "$.totalPages")).isEqualTo(pages);
        return json;
    }

    private String assertAudit(String action, String entityType, long entityId, String... fieldNames) {
        List<AuditRow> rows = jdbc.query(
                "SELECT actor_user_id, ip_address, detail FROM audit_event "
                        + "WHERE action = ? AND entity_type = ? AND entity_id = ?",
                (rs, row) -> new AuditRow(rs.getLong("actor_user_id"), rs.getString("ip_address"), rs.getString("detail")),
                action, entityType, entityId);
        assertThat(rows).as(action + " " + entityType + " " + entityId).hasSize(1);
        AuditRow row = rows.get(0);
        assertThat(row.actorId()).isEqualTo(adminUserId);
        assertThat(row.ipAddress()).isEqualTo(CLIENT_IP).isNotEqualTo(SPOOFED_IP);
        assertThat(row.detail()).isNotBlank().contains(fieldNames);
        for (String value : fieldNames) {
            assertThat(row.detail()).doesNotContain("\"" + value + "\":");
        }
        return row.detail();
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

    private Captured capture(RequestAttempt attempt) throws Exception {
        Logger application = (Logger) LoggerFactory.getLogger("com.smartinventory");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        application.addAppender(appender);
        try {
            return new Captured(attempt.run(), format(appender));
        } finally {
            application.detachAppender(appender);
        }
    }

    private long seed(MasterType type, String name, boolean active) {
        return switch (type) {
            case CATEGORY -> {
                long id = insertCategory(name, true, active);
                insertAttribute(id, 1, "Size");
                yield id;
            }
            case VENDOR -> insertVendor(name, SEED_ADDRESS, SEED_PHONE, active);
            case BRANCH_OFFICE -> insertBranch(name, SEED_ADDRESS, SEED_DISTRICT, SEED_PHONE, active);
            case UNIT -> insertUnit(name, active);
        };
    }

    private Referenced seedReferenced(String name) {
        long categoryId = insertCategory(name + "-cat", true, true);
        insertAttribute(categoryId, 1, "Size");
        insertAttribute(categoryId, 2, "Color");
        long vendorId = insertVendor(name + "-ven", SEED_ADDRESS, SEED_PHONE, true);
        long unitId = insertUnit(name + "-unit", true);
        long lotId = GeneratedIds.insert(jdbc,
                "INSERT INTO stock_lot (category_id, vendor_id, unit_id, name, purchase_order_no, purchase_date, rate, "
                        + "original_quantity, on_hand_quantity, repair_quantity, written_off_quantity, exempt_quantity, active, "
                        + "created_at, updated_at) VALUES (?, ?, ?, ?, ?, '2026-01-15', 10.00, 4, 4, 0, 0, 0, 1, "
                        + "UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                categoryId, vendorId, unitId, name + "-lot", unique("PO"));
        return new Referenced(categoryId, vendorId, unitId, lotId);
    }

    private long insertCategory(String name, boolean returnable, boolean active) {
        return GeneratedIds.insert(jdbc,
                "INSERT INTO category (name, returnable, low_stock_threshold, active, created_at, updated_at) "
                        + "VALUES (?, ?, 0, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, returnable, active);
    }

    private void insertAttribute(long categoryId, int position, String label) {
        jdbc.update("INSERT INTO category_attribute (category_id, position, label) VALUES (?, ?, ?)",
                categoryId, position, label);
    }

    private long insertVendor(String name, String address, String phone, boolean active) {
        return GeneratedIds.insert(jdbc,
                "INSERT INTO vendor (name, address, phone, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, address, phone, active);
    }

    private long insertBranch(String name, String address, String district, String phone, boolean active) {
        return GeneratedIds.insert(jdbc,
                "INSERT INTO branch_office (name, address, district, phone, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, address, district, phone, active);
    }

    private long insertUnit(String name, boolean active) {
        return GeneratedIds.insert(jdbc,
                "INSERT INTO unit (name, active, created_at, updated_at) VALUES (?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                name, active);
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
        assertThat(result.getResponse().getStatus()).as("login setup").isEqualTo(200);
        String token = JsonPath.parse(result.getResponse().getContentAsString()).read("$.accessToken", String.class);
        assertThat(token).as("login setup").isNotBlank();
        return token;
    }

    private String issueCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        assertThat(result.getResponse().getStatus()).as("csrf setup").isEqualTo(200);
        for (Cookie cookie : result.getResponse().getCookies()) {
            if ("XSRF-TOKEN".equals(cookie.getName())) {
                assertThat(cookie.getValue()).as("csrf setup").isNotBlank();
                return cookie.getValue();
            }
        }
        throw new AssertionError("csrf setup did not return XSRF-TOKEN");
    }

    private void assertAttributes(long categoryId, String... labels) {
        List<String> stored = jdbc.query(
                "SELECT position, label FROM category_attribute WHERE category_id = ? ORDER BY position",
                (rs, row) -> rs.getInt("position") + ":" + rs.getString("label"),
                categoryId);
        List<String> expected = new ArrayList<>();
        for (int index = 0; index < labels.length; index++) {
            expected.add((index + 1) + ":" + labels[index]);
        }
        assertThat(stored).containsExactlyElementsOf(expected);
    }

    private void assertError(MvcResult result, int status, String expectedMessage) throws Exception {
        assertThat(result.getResponse().getStatus()).isEqualTo(status);
        assertThat(message(result)).isEqualTo(expectedMessage);
    }

    private int countNamed(MasterType type, String name) {
        return count("SELECT COUNT(*) FROM " + type.table() + " WHERE name = ?", name);
    }

    private int countActiveNamed(MasterType type, String name) {
        return count("SELECT COUNT(*) FROM " + type.table() + " WHERE name = ? AND active = 1", name);
    }

    private int countActive(MasterType type, boolean active) {
        return count("SELECT COUNT(*) FROM " + type.table() + " WHERE active = ?", active);
    }

    private int count(String sql, Object... args) {
        Integer count = jdbc.queryForObject(sql, Integer.class, args);
        return count == null ? 0 : count;
    }

    private boolean isActive(MasterType type, long id) {
        Boolean active = jdbc.query("SELECT active FROM " + type.table() + " WHERE id = ?",
                rs -> rs.next() && rs.getBoolean("active"), id);
        return Boolean.TRUE.equals(active);
    }

    private boolean exists(MasterType type, long id) {
        return count("SELECT COUNT(*) FROM " + type.table() + " WHERE id = ?", id) == 1;
    }

    private String storedName(MasterType type, long id) {
        return jdbc.queryForObject("SELECT name FROM " + type.table() + " WHERE id = ?", String.class, id);
    }

    private boolean returnable(long id) {
        Boolean value = jdbc.query("SELECT returnable FROM category WHERE id = ?",
                rs -> rs.next() && rs.getBoolean("returnable"), id);
        return Boolean.TRUE.equals(value);
    }

    private int auditCount(String action, String entityType, long entityId) {
        return count(
                "SELECT COUNT(*) FROM audit_event WHERE action = ? AND entity_type = ? AND entity_id = ?",
                action, entityType, entityId);
    }

    private List<String> auditDetails(String entityType, long entityId) {
        return jdbc.query(
                "SELECT detail FROM audit_event WHERE entity_type = ? AND entity_id = ?",
                (rs, row) -> rs.getString("detail"),
                entityType, entityId);
    }

    private List<String> activeNames(MasterType type, String column, boolean ascending, int limit) {
        return jdbc.query(
                "SELECT name FROM " + type.table() + " WHERE active = 1 ORDER BY " + column + (ascending ? " ASC" : " DESC")
                        + " LIMIT " + limit,
                (rs, row) -> rs.getString(1));
    }

    private List<String> inactiveNames(MasterType type, int limit) {
        return jdbc.query(
                "SELECT name FROM " + type.table() + " WHERE active = 0 ORDER BY name ASC LIMIT " + limit,
                (rs, row) -> rs.getString(1));
    }

    private List<Long> activeIds(MasterType type, int limit) {
        return jdbc.query(
                "SELECT id FROM " + type.table() + " WHERE active = 1 ORDER BY id ASC LIMIT " + limit,
                (rs, row) -> rs.getLong(1));
    }

    private String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    private String auditor() {
        return auditToken;
    }

    private String createBody(MasterType type, String name) {
        return switch (type) {
            case CATEGORY -> categoryBody(name, true, "Size");
            case VENDOR -> vendorBody(name, SEED_ADDRESS, SEED_PHONE);
            case BRANCH_OFFICE -> branchBody(name, SEED_ADDRESS, SEED_DISTRICT, SEED_PHONE);
            case UNIT -> unitBody(name);
        };
    }

    private String updateBody(MasterType type, String name) {
        return createBody(type, name);
    }

    private static String categoryBody(String name, boolean returnable, String... attributes) {
        StringBuilder json = new StringBuilder();
        json.append("{\"name\":").append(js(name)).append(",\"returnable\":").append(returnable).append(",\"attributes\":[");
        for (int index = 0; index < attributes.length; index++) {
            if (index > 0) {
                json.append(',');
            }
            json.append(js(attributes[index]));
        }
        json.append("]}");
        return json.toString();
    }

    private static String vendorBody(String name, String address, String phone) {
        return "{\"name\":" + js(name) + ",\"address\":" + js(address) + ",\"phone\":" + js(phone) + "}";
    }

    private static String branchBody(String name, String address, String district, String phone) {
        return "{\"name\":" + js(name) + ",\"address\":" + js(address) + ",\"district\":" + js(district)
                + ",\"phone\":" + js(phone) + "}";
    }

    private static String unitBody(String name) {
        return "{\"name\":" + js(name) + "}";
    }

    private static String[] labels(int count) {
        String[] values = new String[count];
        for (int index = 0; index < count; index++) {
            values[index] = String.format("Attr%02d", index + 1);
        }
        return values;
    }

    private static String[] concat(String[] labels, String... extra) {
        String[] values = new String[labels.length + extra.length];
        System.arraycopy(labels, 0, values, 0, labels.length);
        System.arraycopy(extra, 0, values, labels.length, extra.length);
        return values;
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String nameOfLength(int length) {
        String suffix = Long.toString(System.nanoTime(), 36);
        if (suffix.length() >= length) {
            return suffix.substring(suffix.length() - length);
        }
        return "N".repeat(length - suffix.length()) + suffix;
    }

    private static String js(String value) {
        StringBuilder out = new StringBuilder(value.length() + 2);
        out.append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(character);
            }
        }
        out.append('"');
        return out.toString();
    }

    private static long jsonId(MvcResult result) throws Exception {
        return readLong(JsonPath.parse(result.getResponse().getContentAsString()), "$.id");
    }

    private static String message(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            Object value = JsonPath.parse(body).read("$.message");
            return value == null ? null : String.valueOf(value);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static int readInt(DocumentContext json, String path) {
        return ((Number) json.read(path)).intValue();
    }

    private static long readLong(DocumentContext json, String path) {
        return ((Number) json.read(path)).longValue();
    }

    private static List<String> readStrings(DocumentContext json, String path) {
        List<String> values = json.read(path);
        return values == null ? List.of() : values;
    }

    private static List<Boolean> readBooleans(DocumentContext json, String path) {
        List<Boolean> values = json.read(path);
        return values == null ? List.of() : values;
    }

    private static List<Long> readLongs(DocumentContext json, String path) {
        List<Number> values = json.read(path);
        if (values == null) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (Number value : values) {
            ids.add(value.longValue());
        }
        return ids;
    }

    private static void assertAbsent(String text, String... secrets) {
        for (String secret : secrets) {
            assertThat(text).doesNotContain(secret);
        }
    }

    private static String format(ListAppender<ILoggingEvent> appender) {
        StringBuilder logs = new StringBuilder();
        for (ILoggingEvent event : appender.list) {
            logs.append(event.getFormattedMessage()).append('\n');
            if (event.getThrowableProxy() != null && event.getThrowableProxy().getMessage() != null) {
                logs.append(event.getThrowableProxy().getMessage()).append('\n');
            }
        }
        return logs.toString();
    }

    private static String root(Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? current.getClass().getSimpleName() : message;
    }

    private enum MasterType {
        CATEGORY("categories", "category", "CATEGORY"),
        VENDOR("vendors", "vendor", "VENDOR"),
        BRANCH_OFFICE("branch-offices", "branch_office", "BRANCH_OFFICE"),
        UNIT("units", "unit", "UNIT");

        private final String segment;
        private final String table;
        private final String entityType;

        MasterType(String segment, String table, String entityType) {
            this.segment = segment;
            this.table = table;
            this.entityType = entityType;
        }

        String collection() {
            return "/api/v1/" + segment;
        }

        String item(long id) {
            return collection() + "/" + id;
        }

        String command(long id, String command) {
            return item(id) + "/" + command;
        }

        String table() {
            return table;
        }

        String entityType() {
            return entityType;
        }
    }

    private record Referenced(long categoryId, long vendorId, long unitId, long lotId) {
    }

    private record AuditRow(long actorId, String ipAddress, String detail) {
    }

    private record Captured(MvcResult result, String logs) {
    }

    @FunctionalInterface
    private interface RequestAttempt {
        MvcResult run() throws Exception;
    }
}
