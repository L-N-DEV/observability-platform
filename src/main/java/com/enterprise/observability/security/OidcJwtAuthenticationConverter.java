package com.enterprise.observability.security;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Maps an access token from any OIDC provider to Spring Security authorities.
 *
 * <ul>
 *   <li>{@code scope} / {@code scp} claims become {@code SCOPE_*} authorities (RFC 8693 / 9068).
 *   <li>Keycloak {@code realm_access.roles} and the flat {@code roles} claim used by Entra ID, Okta
 *       and Auth0 become {@code ROLE_*} authorities.
 *   <li>The principal name is {@code preferred_username}, falling back to {@code sub}.
 * </ul>
 */
public class OidcJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
  private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

  @Override
  public AbstractAuthenticationToken convert(Jwt jwt) {
    Set<GrantedAuthority> authorities = new HashSet<>(scopes.convert(jwt));
    roles(jwt).forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
    String name = jwt.getClaimAsString("preferred_username");
    return new JwtAuthenticationToken(jwt, authorities, name != null ? name : jwt.getSubject());
  }

  private static Stream<String> roles(Jwt jwt) {
    Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
    Stream<String> keycloak =
        realmAccess != null && realmAccess.get("roles") instanceof Collection<?> roles
            ? roles.stream().map(String::valueOf)
            : Stream.empty();
    List<String> flat = jwt.hasClaim("roles") ? jwt.getClaimAsStringList("roles") : null;
    return Stream.concat(keycloak, flat != null ? flat.stream() : Stream.empty())
        .filter(role -> !role.isBlank())
        .distinct();
  }
}
