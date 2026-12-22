package dev.stageflow.security;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Tokens live in HttpOnly cookies: JavaScript (and therefore an XSS payload) cannot read them.
 * The refresh cookie is scoped to the auth endpoints only.
 */
@Component
public class AuthCookies {

    public static final String ACCESS = "sf_at";
    public static final String REFRESH = "sf_rt";

    private final SecurityProperties props;

    public AuthCookies(SecurityProperties props) {
        this.props = props;
    }

    public void write(HttpServletResponse res, String accessToken, String refreshToken) {
        res.addHeader(HttpHeaders.SET_COOKIE, cookie(ACCESS, accessToken, "/api", props.accessTokenTtl()).toString());
        res.addHeader(HttpHeaders.SET_COOKIE, cookie(REFRESH, refreshToken, "/api/v1/auth", props.refreshTokenTtl()).toString());
    }

    /** Concurrent-refresh loser: only a fresh access token, the refresh cookie set by the winner stays untouched. */
    public void writeAccessOnly(HttpServletResponse res, String accessToken) {
        res.addHeader(HttpHeaders.SET_COOKIE, cookie(ACCESS, accessToken, "/api", props.accessTokenTtl()).toString());
    }

    public void clear(HttpServletResponse res) {
        res.addHeader(HttpHeaders.SET_COOKIE, cookie(ACCESS, "", "/api", Duration.ZERO).toString());
        res.addHeader(HttpHeaders.SET_COOKIE, cookie(REFRESH, "", "/api/v1/auth", Duration.ZERO).toString());
    }

    private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(props.cookieSecure())
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
