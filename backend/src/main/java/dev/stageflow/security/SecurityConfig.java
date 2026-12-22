package dev.stageflow.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The Spring Security filter chain. Every HTTP request goes through it BEFORE reaching a controller.
 *
 * <ul>
 *   <li>Stateless: no HTTP session, identity comes from the JWT cookie on each request.</li>
 *   <li>CSRF: because the browser sends cookies automatically, we use the double-submit pattern
 *       (XSRF-TOKEN cookie readable by Angular, echoed in the X-XSRF-TOKEN header).</li>
 *   <li>Coarse role rules here; fine-grained ownership checks live in the services.</li>
 * </ul>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Actuator lives on a separate management port (default 9091) that is NOT published by Docker/Nginx.
     * Only Prometheus (inside the private network) and the container health check can reach it.
     */
    @Bean
    @Order(1)
    SecurityFilterChain managementChain(HttpSecurity http, @Value("${management.server.port:9091}") int managementPort) throws Exception {
        http.securityMatcher(request -> request.getLocalPort() == managementPort)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/health", "/actuator/info", "/actuator/prometheus").permitAll()
                .anyRequest().denyAll())
            .csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService, AuthUserConverter converter,
                                            SecurityProperties props) throws Exception {
        ProblemAuthHandlers problems = new ProblemAuthHandlers();
        http
            .cors(cors -> cors.configurationSource(corsSource(props)))
            .csrf(csrf -> csrf.spa())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .authorizeHttpRequests(auth -> auth
                // SSE completion / error re-dispatches carry no new credentials: the original request was already authorized
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC, jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/**").denyAll() // never on the public port
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").access(swaggerAccess(props))
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/internships/**", "/api/v1/companies/**",
                        "/api/v1/catalog/**", "/api/v1/stats/public", "/api/v1/meta", "/api/v1/invitations/preview",
                        "/robots.txt", "/sitemap.xml", "/sitemap-pages.xml", "/sitemap-offers-*.xml").permitAll()
                .requestMatchers("/api/v1/invitations/accept").hasRole("RECRUITER")
                .requestMatchers("/api/v1/me/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.POST, "/api/v1/internships/*/applications").hasRole("STUDENT")
                .requestMatchers("/api/v1/recruiter/**").hasRole("RECRUITER")
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(rs -> rs
                .bearerTokenResolver(new CookieBearerTokenResolver())
                .jwt(jwt -> jwt.decoder(jwtService.decoder()).jwtAuthenticationConverter(converter))
                .authenticationEntryPoint(problems))
            .exceptionHandling(e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'; object-src 'none'"))
                .frameOptions(f -> f.deny())
                .referrerPolicy(r -> r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000)));
        return http.build();
    }

    /** Swagger UI is handy in dev; in production it can be restricted to admins (stageflow.security.swagger-public=false). */
    private static org.springframework.security.authorization.AuthorizationManager<org.springframework.security.web.access.intercept.RequestAuthorizationContext> swaggerAccess(SecurityProperties props) {
        return props.swaggerPublic()
                ? (auth, ctx) -> new org.springframework.security.authorization.AuthorizationDecision(true)
                : org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("ADMIN");
    }

    /** BCrypt: slow, salted, adaptive hash — never store passwords in clear text. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    private CorsConfigurationSource corsSource(SecurityProperties props) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(props.allowedOrigins());
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Authorization"));
        cfg.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }
}
