package com.enterprise.observability.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
public class SecurityConfiguration {
  @Bean
  @Order(1)
  SecurityFilterChain management(HttpSecurity h) throws Exception {
    return h.securityMatcher("/actuator/**")
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .anyRequest()
                    .hasRole("MONITORING"))
        .httpBasic(Customizer.withDefaults())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // Stateless HTTP Basic API without cookies: CSRF protection does not apply.
        .csrf(c -> c.disable())
        .build();
  }

  /** Deny-by-default: only the API, error page and (optionally enabled) API docs are reachable. */
  @Bean
  @Order(2)
  SecurityFilterChain application(HttpSecurity h) throws Exception {
    return h.authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/**")
                    .hasRole("APP")
                    .requestMatchers(
                        "/error", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .httpBasic(Customizer.withDefaults())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .csrf(c -> c.disable())
        .headers(
            headers ->
                headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives("frame-ancestors 'none'"))
                    .referrerPolicy(
                        r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
        .build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  InMemoryUserDetailsManager users(
      PasswordEncoder encoder,
      @Value("${app.security.monitoring.username}") String mu,
      @Value("${app.security.monitoring.password}") String mp,
      @Value("${app.security.application.username}") String au,
      @Value("${app.security.application.password}") String ap) {
    return new InMemoryUserDetailsManager(
        User.withUsername(mu).password(encoder.encode(mp)).roles("MONITORING").build(),
        User.withUsername(au).password(encoder.encode(ap)).roles("APP").build());
  }
}
