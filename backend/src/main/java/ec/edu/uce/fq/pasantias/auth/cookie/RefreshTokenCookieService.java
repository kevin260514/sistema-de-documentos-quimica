
package ec.edu.uce.fq.pasantias.auth.cookie;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Component
public final class RefreshTokenCookieService {

    public static final String COOKIE_NAME =
        "__Secure-refresh_token";

    public static final String COOKIE_PATH =
        "/api/auth";

    public static final String SAME_SITE =
        "Strict";

    private static final Duration MAX_DURATION =
        Duration.ofHours(8);

    private final Clock clock;

    private final RefreshTokenHasher tokenHasher;

    public RefreshTokenCookieService(
        Clock clock,
        RefreshTokenHasher tokenHasher
    ) {

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
        );

        this.tokenHasher = Objects.requireNonNull(
            tokenHasher,
            "tokenHasher"
        );
    }

    // =====================================================
    // COOKIE CREATION
    // =====================================================

    public ResponseCookie crearCookie(
        RefreshTokenResult refreshToken
    ) {

        Objects.requireNonNull(
            refreshToken,
            "refreshToken"
        );

        if (!tokenHasher.esFormatoValido(
                refreshToken.tokenValue()
            )) {

            throw new InvalidRefreshTokenException();
        }

        Instant ahora = clock.instant();

        if (ahora.isBefore(refreshToken.issuedAt())
                || refreshToken.estaExpirado(ahora)) {

            throw new InvalidRefreshTokenException();
        }

        Duration duracionRestante =
            refreshToken.obtenerDuracionRestante(
                ahora
            );

        if (duracionRestante.isNegative()
                || duracionRestante.isZero()
                || duracionRestante.compareTo(MAX_DURATION) > 0
                || duracionRestante.getSeconds() < 1) {

            throw new InvalidRefreshTokenException();
        }

        return construirCookie(
            refreshToken.tokenValue(),
            Duration.ofSeconds(
                duracionRestante.getSeconds()
            )
        );
    }

    // =====================================================
    // COOKIE REMOVAL
    // =====================================================

    public ResponseCookie eliminarCookie() {

        return construirCookie(
            "",
            Duration.ZERO
        );
    }

    // =====================================================
    // COOKIE EXTRACTION
    // =====================================================

    public String extraerToken(
        HttpServletRequest request
    ) {

        Objects.requireNonNull(
            request,
            "request"
        );

        Cookie[] cookies = request.getCookies();

        if (cookies == null || cookies.length == 0) {

            throw new InvalidRefreshTokenException();
        }

        String tokenValue = null;

        boolean encontrada = false;

        for (Cookie cookie : cookies) {

            if (cookie == null) {

                continue;
            }

            if (!COOKIE_NAME.equals(cookie.getName())) {

                continue;
            }

            if (encontrada) {

                throw new InvalidRefreshTokenException();
            }

            encontrada = true;

            tokenValue = cookie.getValue();
        }

        if (!encontrada
                || !tokenHasher.esFormatoValido(tokenValue)) {

            throw new InvalidRefreshTokenException();
        }

        return tokenValue;
    }

    // =====================================================
    // SECURE COOKIE CONFIGURATION
    // =====================================================

    private ResponseCookie construirCookie(
        String value,
        Duration maxAge
    ) {

        return ResponseCookie
            .from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(true)
            .sameSite(SAME_SITE)
            .path(COOKIE_PATH)
            .maxAge(maxAge)
            .build();
    }
}
