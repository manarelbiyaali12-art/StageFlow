package dev.stageflow.auth;

import dev.stageflow.auth.AuthDtos.*;
import dev.stageflow.security.AuthCookies;
import dev.stageflow.security.AuthUser;
import dev.stageflow.shared.exception.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookies cookies;

    public AuthController(AuthService authService, AuthCookies cookies) {
        this.authService = authService;
        this.cookies = cookies;
    }

    @Operation(summary = "Primes the XSRF-TOKEN cookie (call once at app start-up)")
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken(); // forces the deferred token to be generated and written as a cookie
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Creates an unverified account and e-mails a confirmation link (no session yet)")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @PostMapping("/verify-email")
    public MeResponse verifyEmail(@Valid @RequestBody TokenRequest req, HttpServletRequest httpReq, HttpServletResponse res) {
        AuthService.Tokens tokens = authService.verifyEmail(req.token(), httpReq.getHeader("User-Agent"));
        cookies.write(res, tokens.accessToken(), tokens.refreshToken());
        return authService.me(tokens.user().getId());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedResponse resendVerification(@Valid @RequestBody EmailRequest req) {
        return authService.resendVerification(req.email());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedResponse forgotPassword(@Valid @RequestBody EmailRequest req) {
        return authService.forgotPassword(req.email());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest req, HttpServletResponse res) {
        authService.resetPassword(req.token(), req.newPassword());
        cookies.clear(res);
    }

    @PostMapping("/login")
    public MeResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest httpReq, HttpServletResponse res) {
        AuthService.Tokens tokens = authService.login(req.email(), req.password(), httpReq.getRemoteAddr(), httpReq.getHeader("User-Agent"), req.otp());
        cookies.write(res, tokens.accessToken(), tokens.refreshToken());
        return authService.me(tokens.user().getId());
    }

    @PostMapping("/refresh")
    public MeResponse refresh(@CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken,
                              HttpServletResponse res) {
        try {
            AuthService.Tokens tokens = authService.refresh(refreshToken);
            if (tokens.refreshToken() == null) {
                cookies.writeAccessOnly(res, tokens.accessToken()); // benign concurrent refresh: keep the winner's cookie
            } else {
                cookies.write(res, tokens.accessToken(), tokens.refreshToken());
            }
            return authService.me(tokens.user().getId());
        } catch (ApiException ex) {
            cookies.clear(res);
            throw ex;
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken, HttpServletResponse res) {
        authService.logout(refreshToken);
        cookies.clear(res);
    }

    /**
     * Lives under /auth (public) so the SPA can probe the session.
     * 204 = anonymous visitor (not an error); 401 = a token was sent but is expired/invalid.
     */
    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal AuthUser user) {
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(authService.me(user.id()));
    }
}
