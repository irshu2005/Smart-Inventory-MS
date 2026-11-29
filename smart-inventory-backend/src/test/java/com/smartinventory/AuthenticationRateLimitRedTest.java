package com.smartinventory;

import com.smartinventory.identity.security.InMemoryRateLimiter;
import com.smartinventory.support.AuthMySql;
import com.smartinventory.support.TestSecrets;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.rate-limit.login-per-ip=5",
        "app.rate-limit.login-per-username=3",
        "app.rate-limit.refresh-per-ip=4"
})
class AuthenticationRateLimitRedTest {

    @DynamicPropertySource
    static void datasource(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AuthMySql.MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", AuthMySql.MYSQL::getUsername);
        registry.add("spring.datasource.password", AuthMySql.MYSQL::getPassword);
        registry.add("app.jwt-secret", TestSecrets::jwt);
        registry.add("spring.profiles.active", () -> "test");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private InMemoryRateLimiter rateLimiter;

    @BeforeEach
    void resetRateLimiter() {
        rateLimiter.clear();
    }

    @Test
    void loginIsRateLimitedPerUsername() throws Exception {
        String username = insertUser();
        List<Integer> statuses = new ArrayList<>();
        for (int attempt = 0; attempt < 4; attempt++) {
            statuses.add(login(username, "wrong-password-1", null).getResponse().getStatus());
        }
        assertThat(statuses.get(0)).isNotEqualTo(429);
        assertThat(statuses).contains(429);
    }

    @Test
    void spoofedForwardedForDoesNotBypassTheIpLimit() throws Exception {
        List<Integer> statuses = new ArrayList<>();
        for (int attempt = 0; attempt < 6; attempt++) {
            statuses.add(login(insertUser(), "wrong-password-1", "203.0.113." + attempt).getResponse().getStatus());
        }
        assertThat(statuses).contains(429);
    }

    @Test
    void refreshIsRateLimitedPerIp() throws Exception {
        List<Integer> statuses = new ArrayList<>();
        for (int attempt = 0; attempt < 5; attempt++) {
            MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                            .header("X-Forwarded-For", "198.51.100." + attempt)
                            .cookie(new Cookie("refresh_token", "refresh-" + attempt)))
                    .andReturn();
            statuses.add(result.getResponse().getStatus());
            assertSecretAbsent(result.getResponse().getContentAsString(), "refresh-" + attempt);
        }
        assertThat(statuses).contains(429);
    }

    private MvcResult login(String username, String password, String forwardedFor) throws Exception {
        var request = post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
        if (forwardedFor != null) {
            request.header("X-Forwarded-For", forwardedFor);
        }
        MvcResult result = mockMvc.perform(request).andReturn();
        assertSecretAbsent(result.getResponse().getContentAsString(), password);
        return result;
    }

    private String insertUser() {
        String username = "rate-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update(
                "INSERT INTO app_user (username, password_hash, role, failed_attempt_count, active, created_at, updated_at) "
                        + "VALUES (?, ?, 'ADMIN', 0, 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                username,
                Step2AuthenticationRedTest.PASSWORD_HASH
        );
        return username;
    }

    private static void assertSecretAbsent(String text, String secret) {
        if (text != null && text.contains(secret)) {
            fail("a credential or token appeared in the response");
        }
    }
}
