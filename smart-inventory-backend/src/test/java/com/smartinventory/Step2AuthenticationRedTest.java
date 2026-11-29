package com.smartinventory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartinventory.support.AuthMySql;
import com.smartinventory.support.TestSecrets;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import org.assertj.core.api.SoftAssertions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.rate-limit.login-per-ip=1000",
        "app.rate-limit.login-per-username=1000",
        "app.rate-limit.refresh-per-ip=1000"
})
class Step2AuthenticationRedTest {

    static final String PASSWORD = "correct-horse-battery";
    static final String PASSWORD_HASH =
            "$argon2id$v=19$m=131072,t=2,p=1$9exFKkfiMMDuQp5GeRpntA$1TZhBVRNgscbC+BKF6xaMtTjPzvYn4RS+qwCqqyniLc";
    static final String GENERIC_AUTH_ERROR = "Invalid username or password";

    @DynamicPropertySource
    static void datasource(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AuthMySql.MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", AuthMySql.MYSQL::getUsername);
        registry.add("spring.datasource.password", AuthMySql.MYSQL::getPassword);
        registry.add("app.jwt-secret", TestSecrets::jwt);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void validLoginIssuesAnAccessTokenAndHttpOnlyRefreshCookie() throws Exception {
        String username = insertUser(unique("login"), "ADMIN", 0, null, true);
        MvcResult result = login(username, PASSWORD);
        String body = result.getResponse().getContentAsString();
        String cookie = refreshCookie(result);

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(jsonField(body, "accessToken")).isNotBlank();
        assertThat(body).doesNotContain("refreshToken").doesNotContain(PASSWORD).doesNotContain(PASSWORD_HASH);
        assertThat(cookie).isNotBlank();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("HttpOnly").contains("SameSite=Strict").contains("Path=/api/v1/auth");
        assertThat(setCookie).doesNotContain("Secure");
    }

    @Test
    void invalidPasswordIsRejectedWithoutConfirmingTheAccount() throws Exception {
        String username = insertUser(unique("bad-password"), "STOREKEEPER", 0, null, true);
        MvcResult result = login(username, "wrong-password-1");
        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(message(result)).isEqualTo(GENERIC_AUTH_ERROR);
        assertThat(result.getResponse().getContentAsString()).doesNotContain(username);
    }

    @Test
    void unknownUsernameUsesTheSameErrorAndADummyArgon2Check() throws Exception {
        String existing = insertUser(unique("known"), "AUDITOR", 0, null, true);
        MvcResult unknown = login(unique("missing"), "wrong-password-1");
        MvcResult known = login(existing, "wrong-password-1");

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(unknown.getResponse().getStatus()).isEqualTo(401);
        softly.assertThat(known.getResponse().getStatus()).isEqualTo(401);
        softly.assertThat(message(unknown)).isEqualTo(GENERIC_AUTH_ERROR);
        softly.assertThat(message(known)).isEqualTo(message(unknown));
        softly.assertThat(applicationContext.getBeansOfType(PasswordEncoder.class))
                .as("unknown usernames must be checked with the Argon2 encoder")
                .isNotEmpty();
        if (!applicationContext.containsBean("unknownUsernamePasswordChecks")) {
            softly.fail("dummy Argon2 verification was not recorded for an unknown username");
        } else {
            int checks = applicationContext.getBean("unknownUsernamePasswordChecks", java.util.concurrent.atomic.AtomicInteger.class).get();
            softly.assertThat(checks).isPositive();
        }
        softly.assertAll();
    }

    @Test
    void inactiveUserCannotLogIn() throws Exception {
        String username = insertUser(unique("inactive"), "ADMIN", 0, null, false);
        MvcResult result = login(username, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(message(result)).isEqualTo(GENERIC_AUTH_ERROR);
        assertThat(result.getResponse().getContentAsString().toLowerCase()).doesNotContain("inactive");
    }

    @Test
    void passwordChangeStoresArgon2AndNotThePlaintextPassword() throws Exception {
        String username = insertUser(unique("hash"), "ADMIN", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String updated = "replacement-password-1";
        MvcResult change = changePassword(accessToken(login), PASSWORD, updated);
        String stored = jdbc.queryForObject(
                "SELECT password_hash FROM app_user WHERE username = ?",
                String.class,
                username
        );
        assertThat(change.getResponse().getStatus()).isEqualTo(200);
        assertThat(stored).startsWith("$argon2id$").isNotEqualTo(updated).isNotEqualTo(PASSWORD_HASH);
        assertThat(change.getResponse().getContentAsString()).doesNotContain(updated).doesNotContain(stored);
    }

    @Test
    void configuredPasswordEncoderIsArgon2() {
        assertThat(applicationContext.getBeansOfType(Argon2PasswordEncoder.class)).isNotEmpty();
    }

    @Test
    void accessTokenLivesForFifteenMinutes() throws Exception {
        String username = insertUser(unique("ttl"), "ADMIN", 0, null, true);
        MvcResult result = login(username, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String token = accessToken(result);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        long issuedAt = Long.parseLong(jsonNumber(payload, "iat"));
        long expiresAt = Long.parseLong(jsonNumber(payload, "exp"));
        assertThat(expiresAt - issuedAt).isEqualTo(Duration.ofMinutes(15).toSeconds());
    }

    @Test
    void malformedAndExpiredTokensAreRejectedByTheJwtDecoder() throws Exception {
        assertThat(jwtDecoderType())
                .as("Nimbus JwtDecoder from spring-boot-starter-security-oauth2-resource-server")
                .isNotNull();
        String malformed = "not-a-jwt";
        MvcResult malformedResult = bearer(malformed);
        assertThat(malformedResult.getResponse().getStatus()).isEqualTo(401);
        assertThat(malformedResult.getResponse().getHeader("WWW-Authenticate")).contains("Bearer");
        assertSecretAbsent(malformedResult.getResponse().getContentAsString(), malformed, "malformed token");

        String expired = unsignedToken("{\"sub\":\"1\",\"exp\":1}");
        MvcResult expiredResult = bearer(expired);
        assertThat(expiredResult.getResponse().getStatus()).isEqualTo(401);
        assertThat(expiredResult.getResponse().getHeader("WWW-Authenticate")).contains("Bearer");
        assertSecretAbsent(expiredResult.getResponse().getContentAsString(), expired, "expired token");
    }

    @Test
    void refreshRotatesTheCookieAndRejectsThePreviousToken() throws Exception {
        String username = insertUser(unique("rotate"), "STOREKEEPER", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String first = refreshCookie(login);
        MvcResult rotated = refresh(first);
        String second = refreshCookie(rotated);
        assertThat(rotated.getResponse().getStatus()).isEqualTo(200);
        assertThat(second).isNotBlank().isNotEqualTo(first);
        assertThat(rotated.getResponse().getContentAsString()).doesNotContain(first).doesNotContain(second);
        assertThat(refresh(first).getResponse().getStatus()).isEqualTo(401);
        assertThat(refresh(second).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        String username = insertUser(unique("logout"), "AUDITOR", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String raw = refreshCookie(login);
        Csrf csrf = issueCsrf();
        MvcResult logout = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie("refresh_token", raw), new Cookie("XSRF-TOKEN", csrf.value()))
                        .header("X-XSRF-TOKEN", csrf.value()))
                .andReturn();
        assertThat(logout.getResponse().getStatus()).isEqualTo(204);
        assertThat(logout.getResponse().getHeader("Set-Cookie")).contains("Max-Age=0");
        assertThat(refresh(raw).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void refreshTokenIsStoredOnlyAsAHash() throws Exception {
        String username = insertUser(unique("stored-hash"), "ADMIN", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String raw = refreshCookie(login);
        List<String> hashes = jdbc.queryForList("SELECT token_hash FROM refresh_token", String.class);
        assertThat(hashes).isNotEmpty();
        assertThat(hashes).noneMatch(hash -> hash.equals(raw) || hash.contains(raw));
    }

    @Test
    void concurrentRefreshAllowsOneWinnerAndRevokesTheFamily() throws Exception {
        Class<?> serviceType = refreshServiceType();
        Object service = applicationContext.getBeanProvider(serviceType).getIfAvailable();
        assertThat(service).as("RefreshTokenService bean").isNotNull();

        long userId = userId(insertUser(unique("family"), "ADMIN", 0, null, true));
        Object session = service.getClass().getMethod("startSession", long.class).invoke(service, userId);
        String raw = (String) session.getClass().getMethod("rawRefreshToken").invoke(session);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("refresh workers were not released");
                    }
                    return service.getClass().getMethod("refresh", String.class).invoke(service, raw);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get(20, TimeUnit.SECONDS));
            }
            long winners = results.stream().filter(result -> statusOf(result) == 200).count();
            long rejected = results.stream().filter(result -> statusOf(result) == 401).count();
            assertThat(winners).isEqualTo(1);
            assertThat(rejected).isEqualTo(threads - 1);
            String issued = results.stream()
                    .filter(result -> statusOf(result) == 200)
                    .map(Step2AuthenticationRedTest::refreshTokenOf)
                    .findFirst()
                    .orElseThrow();
            Object reused = service.getClass().getMethod("refresh", String.class).invoke(service, issued);
            Object originalAgain = service.getClass().getMethod("refresh", String.class).invoke(service, raw);
            assertThat(statusOf(reused)).isEqualTo(401);
            assertThat(statusOf(originalAgain)).isEqualTo(401);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void anonymousCallsToAProtectedEndpointStayUnauthorized() throws Exception {
        mockMvc.perform(get("/api/test/admin-only")).andExpect(status().isUnauthorized());
    }

    @Test
    void roleChecksAreEnforcedOnTheServer() throws Exception {
        int admin = mockMvc.perform(get("/api/test/admin-only").with(user("admin").roles("ADMIN")))
                .andReturn().getResponse().getStatus();
        int storekeeper = mockMvc.perform(get("/api/test/admin-only").with(user("store").roles("STOREKEEPER")))
                .andReturn().getResponse().getStatus();
        int auditor = mockMvc.perform(get("/api/test/admin-only").with(user("audit").roles("AUDITOR")))
                .andReturn().getResponse().getStatus();
        int unknown = mockMvc.perform(get("/api/test/admin-only").with(user("clerk").roles("CLERK")))
                .andReturn().getResponse().getStatus();

        SoftAssertions softly = new SoftAssertions();
        softly.assertThat(admin).isEqualTo(200);
        softly.assertThat(storekeeper).isEqualTo(403);
        softly.assertThat(auditor).isEqualTo(403);
        softly.assertThat(unknown).isEqualTo(403);
        softly.assertAll();
    }

    @Test
    void fiveFailuresLockTheAccountForFifteenMinutes() throws Exception {
        String username = insertUser(unique("lock"), "STOREKEEPER", 0, null, true);
        for (int attempt = 0; attempt < 5; attempt++) {
            login(username, "wrong-password-1");
        }
        Integer attempts = jdbc.queryForObject(
                "SELECT failed_attempt_count FROM app_user WHERE username = ?",
                Integer.class,
                username
        );
        Timestamp lockedUntil = jdbc.queryForObject(
                "SELECT locked_until FROM app_user WHERE username = ?",
                Timestamp.class,
                username
        );
        assertThat(attempts).isEqualTo(5);
        assertThat(lockedUntil).isNotNull();
        assertThat(lockedUntil.toInstant()).isAfter(Instant.now().plus(Duration.ofMinutes(14)));
        MvcResult sixth = login(username, PASSWORD);
        assertThat(sixth.getResponse().getStatus()).isEqualTo(401);
        assertThat(message(sixth)).isEqualTo(GENERIC_AUTH_ERROR);
        assertThat(sixth.getResponse().getContentAsString().toLowerCase()).doesNotContain("locked");
    }

    @Test
    void lockedAccountCannotLogIn() throws Exception {
        String username = insertUser(unique("locked"), "ADMIN", 5, Timestamp.from(Instant.now().plus(Duration.ofMinutes(15))), true);
        MvcResult result = login(username, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(message(result)).isEqualTo(GENERIC_AUTH_ERROR);
    }

    @Test
    void lockoutExpires() throws Exception {
        String username = insertUser(unique("unlocked"), "ADMIN", 5, Timestamp.from(Instant.now().minus(Duration.ofMinutes(1))), true);
        MvcResult result = login(username, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        Integer attempts = jdbc.queryForObject(
                "SELECT failed_attempt_count FROM app_user WHERE username = ?",
                Integer.class,
                username
        );
        assertThat(attempts).isZero();
    }

    @Test
    void successfulLoginResetsTheFailedAttemptCounter() throws Exception {
        String username = insertUser(unique("reset"), "AUDITOR", 3, null, true);
        MvcResult result = login(username, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        Integer attempts = jdbc.queryForObject(
                "SELECT failed_attempt_count FROM app_user WHERE username = ?",
                Integer.class,
                username
        );
        assertThat(attempts).isZero();
    }

    @Test
    void passwordChangeRequiresTheCurrentPasswordAndDropsRefreshTokens() throws Exception {
        String username = insertUser(unique("change"), "ADMIN", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String raw = refreshCookie(login);
        MvcResult rejected = changePassword(accessToken(login), "wrong-password-1", "replacement-password-1");
        assertThat(rejected.getResponse().getStatus()).isEqualTo(401);
        String stored = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username = ?", String.class, username);
        assertThat(stored).isEqualTo(PASSWORD_HASH);

        MvcResult changed = changePassword(accessToken(login), PASSWORD, "replacement-password-1");
        assertThat(changed.getResponse().getStatus()).isEqualTo(200);
        assertThat(refresh(raw).getResponse().getStatus()).isEqualTo(401);
        assertThat(bearer(accessToken(login)).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void roleChangeAndDeactivationRejectExistingAccessTokens() throws Exception {
        assertThat(columnExists("app_user", "token_version")).isTrue();
        String username = insertUser(unique("version"), "ADMIN", 0, null, true);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String token = accessToken(login);
        jdbc.update("UPDATE app_user SET role = 'STOREKEEPER', token_version = token_version + 1 WHERE username = ?", username);
        assertThat(bearer(token).getResponse().getStatus()).isEqualTo(401);

        MvcResult again = login(username, PASSWORD);
        String next = accessToken(again);
        jdbc.update("UPDATE app_user SET active = 0, token_version = token_version + 1 WHERE username = ?", username);
        assertThat(bearer(next).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void authenticationSchemaGainsVersionFamilyAndPasswordChangeColumns() throws Exception {
        assertThat(columnExists("app_user", "token_version")).isTrue();
        assertThat(columnExists("app_user", "must_change_password")).isTrue();
        assertThat(columnExists("refresh_token", "family_id")).isTrue();
        assertThat(columnExists("refresh_token", "used_at")).isTrue();
    }

    @Test
    void mustChangePasswordBlocksOrdinaryOperations() throws Exception {
        assertThat(columnExists("app_user", "must_change_password")).isTrue();
        String username = insertUser(unique("must-change"), "ADMIN", 0, null, true);
        jdbc.update("UPDATE app_user SET must_change_password = 1 WHERE username = ?", username);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        MvcResult blocked = bearer(accessToken(login));
        assertThat(blocked.getResponse().getStatus()).isEqualTo(403);
        MvcResult changed = changePassword(accessToken(login), PASSWORD, "replacement-password-1");
        assertThat(changed.getResponse().getStatus()).isEqualTo(200);
        Boolean stillRequired = jdbc.queryForObject(
                "SELECT must_change_password FROM app_user WHERE username = ?",
                Boolean.class,
                username
        );
        assertThat(stillRequired).isFalse();
    }

    @Test
    void passwordsAreValidatedBeforeHashing() throws Exception {
        String username = unique("rules");
        insertUser(username, "ADMIN", 0, null, true);

        SoftAssertions softly = new SoftAssertions();
        MvcResult shortPassword = login(username, "short-pass1");
        softly.assertThat(shortPassword.getResponse().getStatus()).isEqualTo(400);
        softly.assertThat(message(shortPassword)).isEqualTo("The request is invalid");

        MvcResult sameAsUsername = login(username, username.toUpperCase());
        softly.assertThat(sameAsUsername.getResponse().getStatus()).isEqualTo(400);

        String oversized = "b".repeat(129);
        MvcResult tooLong = login(username, oversized);
        softly.assertThat(tooLong.getResponse().getStatus()).isEqualTo(400);
        rememberLeak(softly, tooLong.getResponse().getContentAsString(), oversized, "oversized password");

        MvcResult acceptedLength = login(username, "c".repeat(128));
        softly.assertThat(acceptedLength.getResponse().getStatus()).isEqualTo(401);
        softly.assertThat(message(acceptedLength)).isEqualTo(GENERIC_AUTH_ERROR);
        softly.assertAll();
    }

    @Test
    void loginAndRefreshDoNotLogSecrets() throws Exception {
        String username = insertUser(unique("logs"), "ADMIN", 0, null, true);
        String wrongPassword = "wrong-password-1";
        LogCapture success = capture(() -> login(username, PASSWORD));
        assertThat(success.result().getResponse().getStatus()).isEqualTo(200);
        String accessToken = accessToken(success.result());
        String refreshToken = refreshCookie(success.result());
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();
        assertSecretAbsent(success.logs(), PASSWORD, "plaintext password");
        assertSecretAbsent(success.logs(), accessToken, "access token");
        assertSecretAbsent(success.logs(), refreshToken, "refresh token");
        assertStoredHashesAbsent(success.logs());

        LogCapture refreshed = capture(() -> refresh(refreshToken));
        assertThat(refreshed.result().getResponse().getStatus()).isEqualTo(200);
        String rotatedAccess = accessToken(refreshed.result());
        String rotatedRefresh = refreshCookie(refreshed.result());
        assertThat(rotatedAccess).isNotBlank();
        assertThat(rotatedRefresh).isNotBlank().isNotEqualTo(refreshToken);
        assertSecretAbsent(refreshed.logs(), PASSWORD, "plaintext password");
        assertSecretAbsent(refreshed.logs(), rotatedAccess, "access token");
        assertSecretAbsent(refreshed.logs(), refreshToken, "refresh token");
        assertSecretAbsent(refreshed.logs(), rotatedRefresh, "refresh token");
        assertStoredHashesAbsent(refreshed.logs());

        LogCapture failure = capture(() -> login(username, wrongPassword));
        assertThat(failure.result().getResponse().getStatus()).isEqualTo(401);
        assertSecretAbsent(failure.logs(), wrongPassword, "plaintext password");
        assertSecretAbsent(failure.logs(), PASSWORD, "plaintext password");
        assertSecretAbsent(failure.logs(), PASSWORD_HASH, "stored password hash");
        assertSecretAbsent(failure.logs(), accessToken, "access token");
        assertSecretAbsent(failure.logs(), refreshToken, "refresh token");
    }

    @Test
    void refreshWithoutACsrfTokenIsForbidden() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("refresh_token", "raw-refresh-token")))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void csrfHeaderIsAllowedForTheLocalFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-xsrf-token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Headers", org.hamcrest.Matchers.containsStringIgnoringCase("x-xsrf-token")));
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void blankJwtSecretFailsStartup() {
        assertStartupRejected("app.jwt.secret=", "", "blank signing secret");
    }

    @Test
    void missingJwtSecretFailsStartup() {
        assertStartupRejected(null, null, "missing signing secret");
    }

    @Test
    void undersizedBase64JwtSecretFailsStartup() {
        String encoded = Base64.getEncoder().encodeToString(new byte[24]);
        assertThat(encoded.length()).isGreaterThanOrEqualTo(32);
        assertStartupRejected("app.jwt.secret=" + encoded, encoded, "undersized signing secret");
    }

    @Test
    void invalidBase64JwtSecretFailsStartup() {
        String secret = "@@@@";
        assertStartupRejected("app.jwt.secret=" + secret, secret, "invalid base64 signing secret");
    }

    @Test
    void forcedPasswordChangeBlocksNormalRoutesUntilThePasswordIsChanged() throws Exception {
        assertThat(columnExists("app_user", "must_change_password")).isTrue();
        String username = insertUser(unique("forced"), "ADMIN", 0, null, true);
        jdbc.update("UPDATE app_user SET must_change_password = 1 WHERE username = ?", username);
        MvcResult login = login(username, PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String oldAccess = accessToken(login);
        String oldRefresh = refreshCookie(login);
        assertThat(oldAccess).isNotBlank();
        assertThat(oldRefresh).isNotBlank();
        assertThat(bearer(oldAccess).getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(get("/api/test/admin-only").header("Authorization", "Bearer " + oldAccess))
                .andReturn().getResponse().getStatus()).isEqualTo(403);

        String updated = "replacement-password-1";
        MvcResult changed = changePassword(oldAccess, PASSWORD, updated);
        assertThat(changed.getResponse().getStatus()).isEqualTo(200);
        Boolean stillRequired = jdbc.queryForObject(
                "SELECT must_change_password FROM app_user WHERE username = ?",
                Boolean.class,
                username
        );
        assertThat(stillRequired).isFalse();
        assertThat(bearer(oldAccess).getResponse().getStatus()).isEqualTo(401);
        assertThat(refresh(oldRefresh).getResponse().getStatus()).isEqualTo(401);
        assertThat(login(username, PASSWORD).getResponse().getStatus()).isEqualTo(401);

        MvcResult fresh = login(username, updated);
        assertThat(fresh.getResponse().getStatus()).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/test/admin-only").header("Authorization", "Bearer " + accessToken(fresh)))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void thirtyTwoByteSecretDoesNotPreventStartup() {
        byte[] key = new byte[32];
        java.security.SecureRandom unused = new java.security.SecureRandom();
        unused.nextBytes(key);
        String encoded = Base64.getEncoder().encodeToString(key);
        LogCapture capture = captureStartup("app.jwt.secret=" + encoded);
        try {
            assertThat(capture.thrown()).isNull();
            assertSecretAbsent(capture.logs(), encoded, "signing secret");
        } finally {
            if (capture.context() != null) {
                capture.context().close();
            }
        }
    }

    private void assertStartupRejected(String property, String secret, String label) {
        LogCapture capture = property == null ? captureStartup() : captureStartup(property);
        try {
            assertThat(capture.thrown()).as(label).isNotNull();
            assertThat(capture.thrownText()).contains("APP_JWT_SECRET");
            assertSecretAbsent(capture.thrownText(), secret, "signing secret");
            assertSecretAbsent(capture.logs(), secret, "signing secret");
        } finally {
            if (capture.context() != null) {
                capture.context().close();
            }
        }
    }

    private LogCapture captureStartup(String... properties) {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        root.addAppender(appender);
        SpringApplicationBuilder builder = new SpringApplicationBuilder(SmartInventoryApplication.class)
                .profiles("test")
                .properties("spring.main.banner-mode=off");
        List<String> args = new ArrayList<>();
        args.add("--spring.datasource.url=" + AuthMySql.MYSQL.getJdbcUrl());
        args.add("--spring.datasource.username=" + AuthMySql.MYSQL.getUsername());
        args.add("--spring.datasource.password=" + AuthMySql.MYSQL.getPassword());
        args.add("--server.port=0");
        if (properties.length > 0) {
            for (String property : properties) {
                args.add("--" + property);
            }
        }
        ConfigurableApplicationContext context = null;
        Throwable thrown = null;
        try {
            context = builder.run(args.toArray(String[]::new));
        } catch (RuntimeException ex) {
            thrown = ex;
        } finally {
            root.detachAppender(appender);
        }
        return new LogCapture(null, format(appender), context, thrown);
    }

    private Class<?> jwtDecoderType() {
        try {
            Class<?> type = Class.forName("org.springframework.security.oauth2.jwt.JwtDecoder");
            assertThat(applicationContext.getBeansOfType(type)).isNotEmpty();
            return type;
        } catch (ClassNotFoundException ex) {
            return null;
        }
    }

    private Class<?> refreshServiceType() {
        try {
            return Class.forName("com.smartinventory.identity.service.RefreshTokenService");
        } catch (ClassNotFoundException ex) {
            fail("RefreshTokenService is missing, so concurrent MySQL refresh was not executed");
            return null;
        }
    }

    private String insertUser(String username, String role, int failedAttempts, Timestamp lockedUntil, boolean active) {
        jdbc.update(
                "INSERT INTO app_user (username, password_hash, role, failed_attempt_count, locked_until, active, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                username,
                PASSWORD_HASH,
                role,
                failedAttempts,
                lockedUntil,
                active
        );
        return username;
    }

    private long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM app_user WHERE username = ?", Long.class, username);
    }

    private MvcResult login(String username, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andReturn();
    }

    private MvcResult refresh(String rawToken) throws Exception {
        Csrf csrf = issueCsrf();
        return mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("refresh_token", rawToken), new Cookie("XSRF-TOKEN", csrf.value()))
                        .header("X-XSRF-TOKEN", csrf.value()))
                .andReturn();
    }

    private Csrf issueCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        String token = "";
        for (Cookie cookie : result.getResponse().getCookies()) {
            if ("XSRF-TOKEN".equals(cookie.getName())) {
                token = cookie.getValue();
            }
        }
        return new Csrf(token);
    }

    private MvcResult bearer(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andReturn();
    }

    private MvcResult changePassword(String accessToken, String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + currentPassword + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andReturn();
    }

    private boolean columnExists(String table, String column) throws Exception {
        try (var connection = jdbc.getDataSource().getConnection();
             var columns = connection.getMetaData().getColumns(connection.getCatalog(), null, "%", "%")) {
            while (columns.next()) {
                if (table.equalsIgnoreCase(columns.getString("TABLE_NAME"))
                        && column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private LogCapture capture(LoginAttempt attempt) throws Exception {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        root.addAppender(appender);
        try {
            return new LogCapture(attempt.run(), format(appender), null, null);
        } finally {
            root.detachAppender(appender);
        }
    }

    private void assertStoredHashesAbsent(String logs) {
        List<String> hashes = jdbc.queryForList("SELECT token_hash FROM refresh_token", String.class);
        assertThat(hashes).isNotEmpty();
        for (String hash : hashes) {
            assertSecretAbsent(logs, hash, "stored refresh-token hash");
        }
    }

    private static void rememberLeak(SoftAssertions softly, String text, String secret, String label) {
        if (secret != null && !secret.isBlank() && text != null && text.contains(secret)) {
            softly.fail(label + " appeared in application output");
        }
    }

    private static void assertSecretAbsent(String text, String secret, String label) {
        if (secret != null && !secret.isBlank() && text != null && text.contains(secret)) {
            fail(label + " appeared in application output");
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

    private static String message(MvcResult result) throws Exception {
        return jsonField(result.getResponse().getContentAsString(), "message");
    }

    private static String accessToken(MvcResult result) throws Exception {
        return jsonField(result.getResponse().getContentAsString(), "accessToken");
    }

    private static String refreshCookie(MvcResult result) {
        String header = result.getResponse().getHeader("Set-Cookie");
        if (header == null || !header.startsWith("refresh_token=")) {
            return null;
        }
        int end = header.indexOf(';');
        String pair = end < 0 ? header : header.substring(0, end);
        return pair.substring("refresh_token=".length());
    }

    private static String jsonField(String json, String field) {
        if (json == null) {
            return null;
        }
        String key = "\"" + field + "\":\"";
        int start = json.indexOf(key);
        if (start < 0) {
            return null;
        }
        int valueStart = start + key.length();
        int valueEnd = json.indexOf('"', valueStart);
        if (valueEnd < 0) {
            return null;
        }
        return json.substring(valueStart, valueEnd);
    }

    private static String jsonNumber(String json, String field) {
        String key = "\"" + field + "\":";
        int start = json.indexOf(key);
        int valueStart = start + key.length();
        int valueEnd = valueStart;
        while (valueEnd < json.length() && Character.isDigit(json.charAt(valueEnd))) {
            valueEnd++;
        }
        return json.substring(valueStart, valueEnd);
    }

    private static String unsignedToken(String payload) {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String body = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return header + "." + body + ".sig";
    }

    private static int statusOf(Object result) {
        try {
            return ((Number) result.getClass().getMethod("status").invoke(result)).intValue();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String refreshTokenOf(Object result) {
        try {
            return (String) result.getClass().getMethod("refreshToken").invoke(result);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @FunctionalInterface
    private interface LoginAttempt {
        MvcResult run() throws Exception;
    }

    private record Csrf(String value) {
    }

    private record LogCapture(MvcResult result, String logs, ConfigurableApplicationContext context, Throwable thrown) {
        private String thrownText() {
            if (thrown == null) {
                return "";
            }
            StringBuilder text = new StringBuilder();
            Throwable current = thrown;
            while (current != null) {
                if (current.getMessage() != null) {
                    text.append(current.getMessage()).append('\n');
                }
                current = current.getCause();
            }
            return text.toString();
        }
    }
}
