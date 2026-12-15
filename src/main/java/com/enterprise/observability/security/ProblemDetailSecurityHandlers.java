package com.enterprise.observability.security;

import com.enterprise.observability.exception.ApiExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * 401/403 responses as RFC 9457 problem documents, matching the API's other errors. The OAuth2
 * delegates still set the RFC 6750 {@code WWW-Authenticate} challenge (e.g. {@code
 * error="insufficient_scope"}) so standard clients can react to it.
 */
public final class ProblemDetailSecurityHandlers {
  private ProblemDetailSecurityHandlers() {}

  public static AuthenticationEntryPoint entryPoint(ObjectMapper mapper) {
    var delegate = new BearerTokenAuthenticationEntryPoint();
    return (request, response, exception) -> {
      delegate.commence(request, response, exception);
      write(mapper, request, response, "unauthorized", describe(exception));
    };
  }

  public static AccessDeniedHandler accessDeniedHandler(ObjectMapper mapper) {
    var delegate = new BearerTokenAccessDeniedHandler();
    return (request, response, exception) -> {
      delegate.handle(request, response, exception);
      write(mapper, request, response, "forbidden", describe(exception));
    };
  }

  private static String describe(AuthenticationException e) {
    return "Missing, invalid or expired access token";
  }

  private static String describe(AccessDeniedException e) {
    return "The access token does not grant access to this resource";
  }

  private static void write(
      ObjectMapper mapper,
      HttpServletRequest request,
      HttpServletResponse response,
      String type,
      String detail)
      throws IOException {
    if (response.isCommitted()) {
      return;
    }
    HttpStatus status = HttpStatus.valueOf(response.getStatus());
    var body = new LinkedHashMap<String, Object>();
    body.put("type", ApiExceptionHandler.TYPE_BASE + type);
    body.put("title", status.getReasonPhrase());
    body.put("status", status.value());
    body.put("detail", detail);
    body.put("instance", request.getRequestURI());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    mapper.writeValue(response.getOutputStream(), body);
  }
}
