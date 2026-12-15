package com.enterprise.observability.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
  @Bean
  OpenAPI openApi(@Value("${info.app.version:unknown}") String version) {
    return new OpenAPI()
        .info(
            new Info()
                .title("Observability Platform API")
                .description("Order lifecycle API instrumented with metrics, traces and health")
                .version(version))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description(
                            "OAuth2 access token from the configured OIDC provider."
                                + " Scopes: orders:read, orders:write")));
  }
}
