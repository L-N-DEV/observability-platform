package com.enterprise.observability.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class OidcJwtAuthenticationConverterTest {
  private final OidcJwtAuthenticationConverter converter = new OidcJwtAuthenticationConverter();

  @Test
  void mapsKeycloakScopesRolesAndUsername() {
    Jwt jwt =
        token(
            Map.of(
                "sub", "f81d4fae",
                "preferred_username", "service-account-observability-client",
                "scope", "openid orders:read orders:write",
                "realm_access", Map.of("roles", List.of("orders-writer"))));

    var auth = converter.convert(jwt);

    assertThat(auth.getName()).isEqualTo("service-account-observability-client");
    assertThat(auth.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder(
            "SCOPE_openid", "SCOPE_orders:read", "SCOPE_orders:write", "ROLE_orders-writer");
  }

  @Test
  void mapsFlatRolesClaimAndFallsBackToSubject() {
    Jwt jwt =
        token(Map.of("sub", "user-42", "scp", List.of("orders:read"), "roles", List.of("ops")));

    var auth = converter.convert(jwt);

    assertThat(auth.getName()).isEqualTo("user-42");
    assertThat(auth.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("SCOPE_orders:read", "ROLE_ops");
  }

  @Test
  void tokenWithoutScopesOrRolesHasNoAuthorities() {
    assertThat(converter.convert(token(Map.of("sub", "x"))).getAuthorities()).isEmpty();
  }

  private static Jwt token(Map<String, Object> claims) {
    return Jwt.withTokenValue("t")
        .header("alg", "RS256")
        .claims(c -> c.putAll(claims))
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(60))
        .build();
  }
}
