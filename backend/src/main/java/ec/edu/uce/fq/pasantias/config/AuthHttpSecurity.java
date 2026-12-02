package ec.edu.uce.fq.pasantias.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
public class AuthHttpSecurity {

    private static final Set<String> SAFE_METHODS =
        Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    private final List<String> allowedOrigins;

    public AuthHttpSecurity(
        @Value("${app.security.allowed-origins:https://localhost:8443}")
        String origins
    ) {
        allowedOrigins = Arrays.stream(origins.split(",", -1))
            .map(String::strip).map(AuthHttpSecurity::validateOrigin)
            .distinct().toList();
    }

    private static String validateOrigin(String origin) {
        URI uri = URI.create(origin);
        String host = uri.getHost();
        boolean loopback = "localhost".equals(host) || "127.0.0.1".equals(host);
        if (host == null || uri.getRawUserInfo() != null
            || uri.getRawQuery() != null || uri.getRawFragment() != null
            || !uri.getRawPath().isEmpty()
            || !("https".equals(uri.getScheme())
                || (loopback && "http".equals(uri.getScheme())))
            || uri.getPort() == 0 || uri.getPort() > 65535) {
            throw new IllegalArgumentException("Invalid allowed origin");
        }
        return origin;
    }

    public static boolean requiresProtection(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return (path.equals("/api/auth") || path.startsWith("/api/auth/"))
            && !SAFE_METHODS.contains(request.getMethod());
    }

    CookieCsrfTokenRepository csrfRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookieName("__Secure-auth_csrf");
        repository.setHeaderName("X-CSRF-TOKEN");
        repository.setCookieCustomizer(cookie -> cookie
            .path("/api/auth").secure(true).httpOnly(true).sameSite("Strict"));
        return repository;
    }

    UrlBasedCorsConfigurationSource corsSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(allowedOrigins);
        cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "Authorization", "X-CSRF-TOKEN"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/auth/**", cors);
        return source;
    }

    OncePerRequestFilter originFilter() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request,
                HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
                if (requiresProtection(request)) {
                    var origins = java.util.Collections.list(request.getHeaders("Origin"));
                    if (origins.size() != 1 || !allowedOrigins.contains(origins.getFirst())) {
                        response.setHeader("Cache-Control", "no-store");
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        return;
                    }
                }
                chain.doFilter(request, response);
            }
        };
    }
}
