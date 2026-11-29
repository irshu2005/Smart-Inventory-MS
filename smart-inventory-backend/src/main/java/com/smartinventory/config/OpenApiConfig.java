package com.smartinventory.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "app", name = "openapi-enabled", havingValue = "true")
public class OpenApiConfig {

    @Bean
    OpenAPI smartInventoryOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Smart Inventory API")
                .version("v1")
                .description("Inventory API baseline. Authentication is added in a later step."));
    }
}
