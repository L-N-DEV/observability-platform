package com.enterprise.observability.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Typed, validated security settings. Startup fails fast when a required secret is missing instead
 * of silently running with an empty password.
 */
@Validated
@ConfigurationProperties("app.security")
public record SecurityProperties(@Valid Monitoring monitoring, @Valid @DefaultValue Cors cors) {

  /** HTTP Basic identity used by Prometheus to scrape the internal management port. */
  public record Monitoring(@NotBlank String username, @NotBlank String password) {}

  /** Browser origins allowed to call the API. Empty (the default) disables cross-origin access. */
  public record Cors(@DefaultValue List<String> allowedOrigins) {}
}
