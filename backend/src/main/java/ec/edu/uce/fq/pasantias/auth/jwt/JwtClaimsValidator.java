
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class JwtClaimsValidator
        implements OAuth2TokenValidator<Jwt> {

    private static final Duration MAXIMUM_TOKEN_DURATION =
        Duration.ofMinutes(
            JwtPropertiesValidator.EXPIRATION_MINUTES
        );

    private static final OAuth2Error INVALID_TOKEN =
        new OAuth2Error(
            "invalid_token",
            "Token de acceso invalido",
            null
        );

    private final String issuer;

    private final String audience;

    private final Clock clock;

    public JwtClaimsValidator(
        AppProperties.Jwt properties,
        Clock clock
    ) {

        Objects.requireNonNull(properties, "properties");

        this.issuer = Objects.requireNonNull(
            properties.issuer(),
            "issuer"
        );

        this.audience = Objects.requireNonNull(
            properties.audience(),
            "audience"
        );

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
        );
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {

        if (jwt == null) {

            return invalidToken();
        }

        if (!validarEncabezado(jwt.getHeaders())) {

            return invalidToken();
        }

        Map<String, Object> claims = jwt.getClaims();

        if (!validarIdentificadores(claims)) {

            return invalidToken();
        }

        if (!validarEmisor(claims)) {

            return invalidToken();
        }

        if (!validarAudiencia(claims)) {

            return invalidToken();
        }

        if (!validarTiempo(claims)) {

            return invalidToken();
        }

        if (!validarRoles(claims)) {

            return invalidToken();
        }

        if (!validarOrigen(claims)) {

            return invalidToken();
        }

        if (!validarCambioPassword(claims)) {

            return invalidToken();
        }

        return OAuth2TokenValidatorResult.success();
    }

    private boolean validarEncabezado(
        Map<String, Object> headers
    ) {

        return JwtClaims.ALGORITHM.equals(
            headers.get(JwtClaims.HEADER_ALGORITHM)
        ) && JwtClaims.TOKEN_TYPE.equals(
            headers.get(JwtClaims.HEADER_TYPE)
        );
    }

    private boolean validarIdentificadores(
        Map<String, Object> claims
    ) {

        return esUuidValido(
            claims.get(JwtClaims.SUBJECT)
        ) && esUuidValido(
            claims.get(JwtClaims.JWT_ID)
        );
    }

    private boolean esUuidValido(Object value) {

        if (!(value instanceof String identifier)) {

            return false;
        }

        try {

            UUID uuid = UUID.fromString(identifier);

            return uuid.toString()
                .equalsIgnoreCase(identifier);

        } catch (IllegalArgumentException exception) {

            return false;
        }
    }

    private boolean validarEmisor(
        Map<String, Object> claims
    ) {

        return issuer.equals(
            claims.get(JwtClaims.ISSUER)
        );
    }

    private boolean validarAudiencia(
        Map<String, Object> claims
    ) {

        Object value = claims.get(
            JwtClaims.AUDIENCE
        );

        if (!(value instanceof Collection<?> audiences)) {

            return false;
        }

        return audiences.size() == 1
            && audiences.contains(audience);
    }

    private boolean validarTiempo(
        Map<String, Object> claims
    ) {

        Object issuedAtValue = claims.get(
            JwtClaims.ISSUED_AT
        );

        Object expiresAtValue = claims.get(
            JwtClaims.EXPIRES_AT
        );

        if (!(issuedAtValue instanceof Instant issuedAt)) {

            return false;
        }

        if (!(expiresAtValue instanceof Instant expiresAt)) {

            return false;
        }

        Instant now = clock.instant();

        if (issuedAt.isAfter(now)) {

            return false;
        }

        if (!expiresAt.isAfter(issuedAt)) {

            return false;
        }

        if (!expiresAt.isAfter(now)) {

            return false;
        }

        Duration tokenDuration = Duration.between(
            issuedAt,
            expiresAt
        );

        if (tokenDuration.compareTo(
            MAXIMUM_TOKEN_DURATION
        ) > 0) {

            return false;
        }

        return validarNotBefore(
            claims,
            now,
            expiresAt
        );
    }

    private boolean validarNotBefore(
        Map<String, Object> claims,
        Instant now,
        Instant expiresAt
    ) {

        if (!claims.containsKey(JwtClaims.NOT_BEFORE)) {

            return true;
        }

        Object value = claims.get(
            JwtClaims.NOT_BEFORE
        );

        if (!(value instanceof Instant notBefore)) {

            return false;
        }

        return !notBefore.isAfter(now)
            && notBefore.isBefore(expiresAt);
    }

    private boolean validarRoles(
        Map<String, Object> claims
    ) {

        Object value = claims.get(JwtClaims.ROLES);

        if (!(value instanceof Collection<?> roles)) {

            return false;
        }

        if (roles.isEmpty()) {

            return false;
        }

        if (roles.size() > Rol.values().length) {

            return false;
        }

        Set<Rol> uniqueRoles = new HashSet<>();

        for (Object roleValue : roles) {

            if (!(roleValue instanceof String roleName)) {

                return false;
            }

            try {

                Rol role = Rol.valueOf(roleName);

                if (!uniqueRoles.add(role)) {

                    return false;
                }

            } catch (IllegalArgumentException exception) {

                return false;
            }
        }

        return true;
    }

    private boolean validarOrigen(
        Map<String, Object> claims
    ) {

        Object value = claims.get(
            JwtClaims.AUTH_ORIGIN
        );

        return AuthOrigen.LOCAL.name().equals(value);
    }

    private boolean validarCambioPassword(
        Map<String, Object> claims
    ) {

        return claims.get(
            JwtClaims.PASSWORD_CHANGE_REQUIRED
        ) instanceof Boolean;
    }

    private OAuth2TokenValidatorResult invalidToken() {

        return OAuth2TokenValidatorResult.failure(
            INVALID_TOKEN
        );
    }
}
