package com.enterprise.observability.security;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationFailureProviderNotFoundEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;

/**
 * Security audit trail: every authentication failure and authorization denial is logged (without
 * credentials or token contents) and counted, so brute-force or misconfigured clients show up in
 * dashboards and alerts.
 */
@Component
public class SecurityAuditListener {
  private static final Logger log = LoggerFactory.getLogger(SecurityAuditListener.class);
  private final MeterRegistry registry;

  public SecurityAuditListener(MeterRegistry registry) {
    this.registry = registry;
  }

  @EventListener
  public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
    if (event instanceof AuthenticationFailureProviderNotFoundEvent) {
      // Routing noise, not a credential failure: after the JWT provider rejects a token, Spring
      // also asks the parent manager (Basic auth for actuator), which cannot handle bearer tokens.
      // Counting it would double-count every rejected token.
      return;
    }
    String reason = event.getException().getClass().getSimpleName();
    registry.counter("security.authentication.failures", "reason", reason).increment();
    log.warn("Authentication failed reason={}", reason);
  }

  @EventListener
  public void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
    registry.counter("security.authorization.denied").increment();
    log.warn("Authorization denied principal={}", event.getAuthentication().get().getName());
  }
}
