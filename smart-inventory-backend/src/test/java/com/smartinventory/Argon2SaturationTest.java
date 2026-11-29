package com.smartinventory;

import com.smartinventory.support.AuthMySql;
import com.smartinventory.support.TestSecrets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.argon2.max-concurrent=0")
class Argon2SaturationTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String PASSWORD_HASH =
            "$argon2id$v=19$m=131072,t=2,p=1$9exFKkfiMMDuQp5GeRpntA$1TZhBVRNgscbC+BKF6xaMtTjPzvYn4RS+qwCqqyniLc";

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

    @Test
    void loginIsRejectedWhenTheArgon2ConcurrencyCapIsExhausted() throws Exception {
        String username = "argon-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO app_user (username, password_hash, role, failed_attempt_count, active, created_at, updated_at)
                VALUES (?, ?, 'ADMIN', 0, 1, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
                """, username, PASSWORD_HASH);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(503);
        assertThat(result.getResponse().getContentAsString()).doesNotContain(PASSWORD);
    }
}
