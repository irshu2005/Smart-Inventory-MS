package com.smartinventory;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class AuthProfileExpectationsTest {

    @Test
    void productionProfileWillRequireASecureRefreshCookie() throws Exception {
        String production = Files.readString(Path.of("src/main/resources/application-prod.yml"));
        assertThat(production).contains("cookie-secure: true");
    }

    @Test
    void developmentProfileKeepsTheRefreshCookieUsableOnHttp() throws Exception {
        String development = Files.readString(Path.of("src/main/resources/application-dev.yml"));
        assertThat(development).contains("cookie-secure: false");
    }

    @Test
    void exampleEnvDocumentsTheJwtSecretPlaceholder() throws Exception {
        String example = Files.readString(Path.of(".env.example"));
        assertThat(example).contains("APP_JWT_SECRET=replace-with-base64-key");
        assertThat(example).doesNotContain("APP_JWT_SECRET=c2VjcmV0");
    }
}
