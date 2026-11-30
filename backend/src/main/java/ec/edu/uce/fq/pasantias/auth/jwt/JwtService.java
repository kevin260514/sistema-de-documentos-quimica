package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;

    private final AppProperties.Jwt properties;

    private final Clock clock;

    public JwtService(
        JwtEncoder jwtEncoder,
        AppProperties appProperties,
        Clock clock
    ) {

        this.jwtEncoder = Objects.requireNonNull(
            jwtEncoder,
            "jwtEncoder"
        );

        Objects.requireNonNull(
            appProperties,
            "appProperties"
        );

        this.properties = Objects.requireNonNull(
            appProperties.jwt(),
            "jwtProperties"
        );

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
        );
    }

    public AccessToken generarAccessToken(
        AuthResult authResult
    ) {

        return generarToken(authResult, null);
    }

    public AccessToken generarAccessToken(
        AuthResult authResult,
        RefreshTokenResult refreshToken
    ) {
        Objects.requireNonNull(refreshToken, "refreshToken");
        Objects.requireNonNull(authResult, "authResult");
        if (!authResult.usuarioId().equals(refreshToken.usuarioId())) {
            throw new IllegalArgumentException("Sesion inconsistente");
        }
        return generarToken(authResult, refreshToken);
    }

    private AccessToken generarToken(
        AuthResult authResult,
        RefreshTokenResult refreshToken
    ) {
        validarResultado(authResult);

        Instant issuedAt = clock.instant()
            .truncatedTo(ChronoUnit.SECONDS);

        Instant expiresAt = issuedAt.plus(
            properties.expiracionMinutos(),
            ChronoUnit.MINUTES
        );

        if (refreshToken != null) {
            Instant limite = refreshToken.expiresAt()
                .truncatedTo(ChronoUnit.SECONDS);
            if (limite.isBefore(expiresAt)) {
                expiresAt = limite;
            }
            if (!expiresAt.isAfter(issuedAt)) {
                throw new IllegalStateException("Sesion expirada");
            }
        }

        JwsHeader header = construirEncabezado();

        JwtClaimsSet claims = construirClaims(
            authResult,
            issuedAt,
            expiresAt,
            refreshToken
        );

        Jwt jwt = jwtEncoder.encode(
            JwtEncoderParameters.from(
                header,
                claims
            )
        );

        return new AccessToken(
            jwt.getTokenValue(),
            issuedAt,
            expiresAt
        );
    }

    private void validarResultado(
        AuthResult authResult
    ) {

        Objects.requireNonNull(
            authResult,
            "authResult"
        );

        if (authResult.roles().isEmpty()) {

            throw new IllegalArgumentException(
                "No se puede emitir un token sin roles"
            );
        }

        if (authResult.authOrigen() != AuthOrigen.LOCAL) {

            throw new IllegalArgumentException(
                "Origen de autenticacion no permitido"
            );
        }
    }

    private JwsHeader construirEncabezado() {

        return JwsHeader.with(MacAlgorithm.HS256)
            .type(JwtClaims.TOKEN_TYPE)
            .build();
    }

    private JwtClaimsSet construirClaims(
        AuthResult authResult,
        Instant issuedAt,
        Instant expiresAt,
        RefreshTokenResult refreshToken
    ) {

        List<String> roles = authResult.roles()
            .stream()
            .map(Enum::name)
            .sorted()
            .toList();

        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()

            .subject(
                authResult.usuarioId().toString()
            )

            .issuer(
                properties.issuer()
            )

            .audience(
                List.of(properties.audience())
            )

            .issuedAt(issuedAt)

            .expiresAt(expiresAt)

            .id(
                UUID.randomUUID().toString()
            )

            .claim(
                JwtClaims.ROLES,
                roles
            )

            .claim(
                JwtClaims.AUTH_ORIGIN,
                authResult.authOrigen().name()
            )

            .claim(
                JwtClaims.PASSWORD_CHANGE_REQUIRED,
                authResult.debeCambiarPassword()
            );

        if (refreshToken != null) {
            builder.claim(
                JwtClaims.SESSION_ID,
                refreshToken.familiaId().toString()
            );
        }

        return builder.build();
    }
}
