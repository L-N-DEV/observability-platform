package com.enterprise.observability.security;

/** OAuth2 scopes guarding the order API, as Spring Security authorities. */
public final class OrderScopes {
  public static final String READ = "SCOPE_orders:read";
  public static final String WRITE = "SCOPE_orders:write";

  private OrderScopes() {}
}
