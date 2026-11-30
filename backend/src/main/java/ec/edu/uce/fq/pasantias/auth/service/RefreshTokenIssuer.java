
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.SessionIssuanceException;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenGenerator;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Component
public class RefreshTokenIssuer {

    private final RefreshTokenRepository refreshTokenRepository;

    private final RefreshTokenGenerator tokenGenerator;

    private final RefreshTokenHasher tokenHasher;

    private final Duration refreshTokenDuration;

    private final Clock clock;

    public RefreshTokenIssuer(
        RefreshTokenRepository refreshTokenRepository,
        RefreshTokenGenerator tokenGenerator,
        RefreshTokenHasher tokenHasher,
        @Qualifier("refreshTokenDuration")
        Duration refreshTokenDuration,
        Clock clock
    ) {

        this.refreshTokenRepository =
            Objects.requireNonNull(
                refreshTokenRepository,
                "refreshTokenRepository"
            );

        this.tokenGenerator =
            Objects.requireNonNull(
                tokenGenerator,
                "tokenGenerator"
            );

        this.tokenHasher =
            Objects.requireNonNull(
                tokenHasher,
                "tokenHasher"
            );

        this.refreshTokenDuration =
            Objects.requireNonNull(
                refreshTokenDuration,
                "refreshTokenDuration"
            );

        this.clock =
            Objects.requireNonNull(
                clock,
                "clock"
            );

        if (!Duration.ofHours(8).equals(
                refreshTokenDuration
            )) {

            throw new IllegalArgumentException(
                "Duracion de refresh token invalida"
            );
        }
    }

    /**
     * Emite el token inicial de una nueva sesion.
     *
     * Debe ejecutarse exclusivamente desde el flujo
     * transaccional de autenticacion, despues de verificar
     * las credenciales y adquirir el bloqueo del usuario.
     *
     * No constituye un punto de entrada de autenticacion.
     */
    @Transactional(
        propagation = Propagation.MANDATORY
    )
    public RefreshTokenResult emitirTokenInicial(
        Usuario usuario,
        String ip
    ) {

        Objects.requireNonNull(
            usuario,
            "usuario"
        );

        Instant ahora = clock.instant()
            .truncatedTo(ChronoUnit.MICROS);

        validarUsuario(
            usuario,
            ahora
        );

        String tokenValue =
            tokenGenerator.generarToken();

        String tokenHash =
            tokenHasher.calcularHash(tokenValue);

        Instant expiracion =
            ahora.plus(refreshTokenDuration);

        RefreshToken refreshToken =
            new RefreshToken(
                usuario,
                tokenHash,
                ahora,
                expiracion,
                ip
            );

        RefreshToken persistido =
            refreshTokenRepository.saveAndFlush(
                refreshToken
            );

        return new RefreshTokenResult(
            usuario.getId(),
            persistido.getFamiliaId(),
            tokenValue,
            persistido.getEmitidoEn(),
            persistido.getExpiraEn()
        );
    }

    private void validarUsuario(
        Usuario usuario,
        Instant ahora
    ) {

        if (usuario.getId() == null
                || !usuario.isActivo()
                || usuario.estaBloqueado(ahora)
                || usuario.getAuthOrigen() != AuthOrigen.LOCAL
                || usuario.getRoles().isEmpty()) {

            throw new SessionIssuanceException();
        }
    }
}
