package com.smartinventory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartinventory.support.TestSecrets;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.testcontainers.mysql.MySQLContainer;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real application twice against a private MySQL database.
 * Process-wide environment variables are not set, because they would leak into the shared
 * authentication test database. The bootstrap and JWT values are supplied as application
 * arguments using the same names the production placeholders read.
 */
class BootstrapAdminIntegrationTest {

    private static final String USERNAME = "bootstrap.admin";
    private static final String FIRST_PASSWORD = "bootstrap-password-1";
    private static final String SECOND_PASSWORD = "bootstrap-password-2";

    @Test
    void bootstrapCreatesOneAdminAndASecondStartDoesNotOverwriteIt() {
        MySQLContainer mysql = new MySQLContainer("mysql:8");
        mysql.start();
        try {
            Startup first = start(mysql, FIRST_PASSWORD);
            String hash;
            try (ConfigurableApplicationContext context = first.context()) {
                JdbcTemplate jdbc = new JdbcTemplate(context.getBean(DataSource.class));
                assertThat(count(jdbc, "SELECT COUNT(*) FROM app_user WHERE role = 'ADMIN'")).isEqualTo(1);
                assertThat(count(jdbc, "SELECT COUNT(*) FROM app_user")).isEqualTo(1);
                assertThat(text(jdbc, "SELECT username FROM app_user")).isEqualTo(USERNAME);
                assertThat(text(jdbc, "SELECT role FROM app_user")).isEqualTo("ADMIN");
                hash = text(jdbc, "SELECT password_hash FROM app_user");
                assertThat(hash).startsWith("$argon2id$").isNotEqualTo(FIRST_PASSWORD).doesNotContain(FIRST_PASSWORD);
                assertThat(flag(jdbc, "SELECT must_change_password FROM app_user")).isTrue();
                assertThat(flag(jdbc, "SELECT active FROM app_user")).isTrue();
            }
            assertThat(first.logs()).doesNotContain(FIRST_PASSWORD).doesNotContain(hash);

            Startup second = start(mysql, SECOND_PASSWORD);
            try (ConfigurableApplicationContext context = second.context()) {
                JdbcTemplate jdbc = new JdbcTemplate(context.getBean(DataSource.class));
                assertThat(count(jdbc, "SELECT COUNT(*) FROM app_user WHERE role = 'ADMIN'")).isEqualTo(1);
                assertThat(count(jdbc, "SELECT COUNT(*) FROM app_user")).isEqualTo(1);
                assertThat(text(jdbc, "SELECT username FROM app_user")).isEqualTo(USERNAME);
                assertThat(text(jdbc, "SELECT role FROM app_user")).isEqualTo("ADMIN");
                assertThat(text(jdbc, "SELECT password_hash FROM app_user")).isEqualTo(hash);
                assertThat(flag(jdbc, "SELECT must_change_password FROM app_user")).isTrue();
                Argon2PasswordEncoder encoder = context.getBean(Argon2PasswordEncoder.class);
                assertThat(encoder.matches(FIRST_PASSWORD, hash)).isTrue();
                assertThat(encoder.matches(SECOND_PASSWORD, hash)).isFalse();
            }
            assertThat(second.logs()).doesNotContain(FIRST_PASSWORD).doesNotContain(SECOND_PASSWORD).doesNotContain(hash);
        } finally {
            mysql.stop();
        }
    }

    private static Startup start(MySQLContainer mysql, String password) {
        Logger application = (Logger) LoggerFactory.getLogger("com.smartinventory");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        application.addAppender(appender);
        try {
            ConfigurableApplicationContext context = new SpringApplicationBuilder(SmartInventoryApplication.class)
                    .profiles("test")
                    .properties("spring.main.banner-mode=off")
                    .run(
                            "--spring.datasource.url=" + mysql.getJdbcUrl(),
                            "--spring.datasource.username=" + mysql.getUsername(),
                            "--spring.datasource.password=" + mysql.getPassword(),
                            "--server.port=0",
                            "--APP_JWT_SECRET=" + TestSecrets.jwt(),
                            "--app.jwt-secret=" + TestSecrets.jwt(),
                            "--APP_BOOTSTRAP_ADMIN_USERNAME=" + USERNAME,
                            "--APP_BOOTSTRAP_ADMIN_PASSWORD=" + password,
                            "--app.bootstrap-admin-username=" + USERNAME,
                            "--app.bootstrap-admin-password=" + password
                    );
            return new Startup(context, format(appender));
        } finally {
            application.detachAppender(appender);
        }
    }

    private static int count(JdbcTemplate jdbc, String sql) {
        Integer count = jdbc.queryForObject(sql, Integer.class);
        return count == null ? 0 : count;
    }

    private static String text(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForObject(sql, String.class);
    }

    private static boolean flag(JdbcTemplate jdbc, String sql) {
        Boolean value = jdbc.query(sql, rs -> rs.next() && rs.getBoolean(1));
        return Boolean.TRUE.equals(value);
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

    private record Startup(ConfigurableApplicationContext context, String logs) {
    }
}
