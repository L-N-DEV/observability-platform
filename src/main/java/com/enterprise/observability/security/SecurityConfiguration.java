package com.enterprise.observability.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Two independent filter chains.
 *
 * <ol>
 *   <li><b>Management</b> ({@code /actuator/**}, internal port): HTTP Basic for the Prometheus
 *       scraper; probes stay anonymous for the orchestrator.
 *   <li><b>API</b>: OAuth2 resource server validating JWT access tokens issued by an external OIDC
 *       provider (signature via JWKS, issuer, audience, expiry). Fine-grained scope checks live on
 *       the controller via {@code @PreAuthorize}. Everything not explicitly allowed is denied.
 * </ol>
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfiguration {
  private static final String[] PUBLIC_DOCS = {
    "/error", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
  };

  @Bean
  @Order(1)
  SecurityFilterChain management(HttpSecurity http) throws Exception {
    return http.securityMatcher("/actuator/**")
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .anyRequest()
                    .hasRole("MONITORING"))
        .httpBasic(Customizer.withDefaults())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // No cookies or browser sessions on this chain, so CSRF does not apply.
        .csrf(c -> c.disable())
        .build();
  }

  @Bean
  @Order(2)
  SecurityFilterChain api(HttpSecurity http, ObjectMapper mapper) throws Exception {
    var entryPoint = ProblemDetailSecurityHandlers.entryPoint(mapper);
    var accessDenied = ProblemDetailSecurityHandlers.accessDeniedHandler(mapper);
    return http.authorizeHttpRequests(
            a ->
                a.requestMatchers(HttpMethod.OPTIONS, "/api/**")
                    .permitAll()
                    .requestMatchers(PUBLIC_DOCS)
                    .permitAll()
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .denyAll())
        .oauth2ResourceServer(
            o ->
                o.jwt(j -> j.jwtAuthenticationConverter(new OidcJwtAuthenticationConverter()))
                    .authenticationEntryPoint(entryPoint)
                    .accessDeniedHandler(accessDenied))
        .exceptionHandling(
            e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDenied))
        .cors(Customizer.withDefaults())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // Bearer tokens are sent explicitly in a header, never automatically by the browser, so
        // CSRF does not apply.
        .csrf(c -> c.disable())
        .headers(
            h ->
                h.contentSecurityPolicy(csp -> csp.policyDirectives("frame-ancestors 'none'"))
                    .referrerPolicy(
                        r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
        .build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
    var source = new UrlBasedCorsConfigurationSource();
    List<String> origins = properties.cors().allowedOrigins();
    if (!origins.isEmpty()) {
      var cors = new CorsConfiguration();
      cors.setAllowedOrigins(origins);
      cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
      cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
      cors.setExposedHeaders(List.of("Location", "WWW-Authenticate"));
      cors.setMaxAge(3600L);
      source.registerCorsConfiguration("/api/**", cors);
    }
    return source;
  }

  /** Delegating encoder ({@code {bcrypt}...}) so the hash algorithm can be upgraded later. */
  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  InMemoryUserDetailsManager monitoringUser(PasswordEncoder encoder, SecurityProperties props) {
    var monitoring = props.monitoring();
    return new InMemoryUserDetailsManager(
        User.withUsername(monitoring.username())
            .password(encoder.encode(monitoring.password()))
            .roles("MONITORING")
            .build());
  }

  /**
   * Publishes an event for every failed authentication, including bearer token failures, which the
   * default publisher does not map. Consumed by {@link SecurityAuditListener}.
   */
  @Bean
  AuthenticationEventPublisher authenticationEventPublisher(ApplicationEventPublisher publisher) {
    var events = new DefaultAuthenticationEventPublisher(publisher);
    events.setDefaultAuthenticationFailureEvent(AuthenticationFailureBadCredentialsEvent.class);
    return events;
  }

  /** Publishes authorization denials (URL and method level) for auditing. */
  @Bean
  AuthorizationEventPublisher authorizationEventPublisher(ApplicationContext context) {
    return new SpringAuthorizationEventPublisher(context);
  }
}
