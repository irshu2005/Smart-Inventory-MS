package com.smartinventory;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileConfigTest {

    @Test
    void productionProfileDisablesOpenApiAndEnablesHsts() throws Exception {
        String production = Files.readString(Path.of("src/main/resources/application-prod.yml"));
        assertThat(production).contains("openapi-enabled: false");
        assertThat(production).contains("hsts-enabled: true");
        assertThat(production).doesNotContain("localhost");
        assertThat(production).doesNotContain("password:");
    }

    @Test
    void exampleEnvContainsPlaceholdersOnly() throws Exception {
        String example = Files.readString(Path.of(".env.example"));
        assertThat(example).contains("replace-with-local-root-password");
        assertThat(example).contains("replace-with-local-app-password");
        assertThat(example).doesNotContain("irshad");
    }
}
