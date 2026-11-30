
package ec.edu.uce.fq.pasantias.auth.jwt;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;

import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.Map;
import java.util.Set;

public final class JwtStrictClaimsConverter
        implements Converter<
            Map<String, Object>,
            Map<String, Object>
        > {

    private static final String INVALID_TOKEN_MESSAGE =
        "Token de acceso invalido";

    private static final Set<String> REQUIRED_CLAIMS =
        Set.of(
            JwtClaims.SUBJECT,
            JwtClaims.ISSUER,
            JwtClaims.AUDIENCE,
            JwtClaims.ISSUED_AT,
            JwtClaims.EXPIRES_AT,
            JwtClaims.JWT_ID,
            JwtClaims.ROLES,
            JwtClaims.AUTH_ORIGIN,
            JwtClaims.PASSWORD_CHANGE_REQUIRED
        );

    private final MappedJwtClaimSetConverter delegate =
        MappedJwtClaimSetConverter.withDefaults(
            Map.of()
        );

    @Override
    public Map<String, Object> convert(
        Map<String, Object> claims
    ) {

        if (claims == null) {

            throw invalidToken();
        }

        validarClaimsObligatorios(claims);

        validarString(
            claims.get(JwtClaims.SUBJECT)
        );

        validarString(
            claims.get(JwtClaims.ISSUER)
        );

        validarString(
            claims.get(JwtClaims.JWT_ID)
        );

        validarColeccionDeStrings(
            claims.get(JwtClaims.AUDIENCE)
        );

        validarColeccionDeStrings(
            claims.get(JwtClaims.ROLES)
        );

        validarFecha(
            claims.get(JwtClaims.ISSUED_AT)
        );

        validarFecha(
            claims.get(JwtClaims.EXPIRES_AT)
        );

        if (claims.containsKey(JwtClaims.NOT_BEFORE)) {

            validarFecha(
                claims.get(JwtClaims.NOT_BEFORE)
            );
        }

        validarString(
            claims.get(JwtClaims.AUTH_ORIGIN)
        );

        if (!(claims.get(
            JwtClaims.PASSWORD_CHANGE_REQUIRED
        ) instanceof Boolean)) {

            throw invalidToken();
        }

        return delegate.convert(claims);
    }

    private void validarClaimsObligatorios(
        Map<String, Object> claims
    ) {

        for (String requiredClaim : REQUIRED_CLAIMS) {

            if (!claims.containsKey(requiredClaim)) {

                throw invalidToken();
            }

            if (claims.get(requiredClaim) == null) {

                throw invalidToken();
            }
        }
    }

    private void validarString(Object value) {

        if (!(value instanceof String text)) {

            throw invalidToken();
        }

        if (text.isBlank()) {

            throw invalidToken();
        }
    }

    private void validarColeccionDeStrings(
        Object value
    ) {

        if (!(value instanceof Collection<?> values)) {

            throw invalidToken();
        }

        if (values.isEmpty()) {

            throw invalidToken();
        }

        for (Object element : values) {

            validarString(element);
        }
    }

    private void validarFecha(Object value) {

        if (!(value instanceof Date)
                && !(value instanceof Instant)) {

            throw invalidToken();
        }
    }

    private BadJwtException invalidToken() {

        return new BadJwtException(
            INVALID_TOKEN_MESSAGE
        );
    }
}
