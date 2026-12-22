package dev.stageflow.security;

import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Reads the access token from the HttpOnly cookie, falling back to the standard
 * "Authorization: Bearer" header (handy for Postman / Swagger).
 */
public class CookieBearerTokenResolver implements BearerTokenResolver {

    private final DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();

    @Override
    public String resolve(HttpServletRequest request) {
        String fromHeader = headerResolver.resolve(request);
        if (fromHeader != null) {
            return fromHeader;
        }
        // Login/refresh/logout must work even with an expired access cookie still present.
        String uri = request.getRequestURI();
        if (uri.startsWith("/api/v1/auth/") && !uri.equals("/api/v1/auth/me")) {
            return null;
        }
        Cookie cookie = WebUtils.getCookie(request, AuthCookies.ACCESS);
        return cookie == null || cookie.getValue().isBlank() ? null : cookie.getValue();
    }
}
