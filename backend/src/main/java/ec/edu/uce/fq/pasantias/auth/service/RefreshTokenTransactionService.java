
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenRotationResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenRotationStatus;
import ec.edu.uce.fq.pasantias.auth.model.SessionRevocationResult;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRevocationReason;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenGenerator;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenOperations;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Service
public class RefreshTokenTransactionService
        implements RefreshTokenOperations {

    private final RefreshTokenRepository
        refreshTokenRepository;

    private final UsuarioRepository
        usuarioRepository;

    private final RefreshTokenGenerator
        tokenGenerator;

    private final RefreshTokenHasher
        tokenHasher;

    private final AuthenticationLockPolicy
        authenticationLockPolicy;

    private final Clock clock;

    public RefreshTokenTransactionService(
        RefreshTokenRepository refreshTokenRepository,
        UsuarioRepository usuarioRepository,
        RefreshTokenGenerator tokenGenerator,
        RefreshTokenHasher tokenHasher,
        AuthenticationLockPolicy authenticationLockPolicy,
        Clock clock
    ) {

        this.refreshTokenRepository =
            Objects.requireNonNull(
                refreshTokenRepository,
                "refreshTokenRepository"
            );

        this.usuarioRepository =
            Objects.requireNonNull(
                usuarioRepository,
                "usuarioRepository"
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

        this.authenticationLockPolicy =
            Objects.requireNonNull(
                authenticationLockPolicy,
                "authenticationLockPolicy"
            );

        this.clock =
            Objects.requireNonNull(
                clock,
                "clock"
            );
    }

    // ========================================================
    // TOKEN ROTATION
    // ========================================================

    @Override
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public RefreshTokenRotationResult rotarToken(
        String tokenValue,
        String ip
    ) {

        if (!tokenHasher.esFormatoValido(tokenValue)) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_INVALIDO
            );
        }

        String tokenHash =
            tokenHasher.calcularHash(tokenValue);

        authenticationLockPolicy.aplicar();

        UUID usuarioId = refreshTokenRepository
            .findUsuarioIdByTokenHash(tokenHash)
            .orElse(null);

        if (usuarioId == null) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_DESCONOCIDO
            );
        }

        Usuario usuario = usuarioRepository
            .findByIdForUpdate(usuarioId)
            .orElse(null);

        if (usuario == null) {

            return fallo(
                RefreshTokenRotationStatus.USUARIO_INEXISTENTE
            );
        }

        RefreshToken tokenActual = refreshTokenRepository
            .findByTokenHashForUpdate(tokenHash)
            .orElse(null);

        if (tokenActual == null) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_DESCONOCIDO
            );
        }

        if (!usuarioId.equals(
                tokenActual.getUsuario().getId()
            )) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_INVALIDO
            );
        }

        Instant ahora = obtenerInstanteActual();

        // Detectar tokens que ya fueron utilizados
        // exitosamente en una rotacion anterior.

        if (tokenActual.fueRotado()) {

            return procesarReutilizacion(
                usuarioId,
                tokenActual,
                ahora
            );
        }

        if (tokenActual.estaRevocado()) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_REVOCADO
            );
        }

        if (tokenActual.estaExpirado(ahora)) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_EXPIRADO
            );
        }

        if (ahora.isBefore(
                tokenActual.getEmitidoEn()
            )) {

            return fallo(
                RefreshTokenRotationStatus.TOKEN_NO_EMITIDO
            );
        }

        RefreshTokenRotationStatus estadoUsuario =
            validarEstadoUsuario(
                usuario,
                ahora
            );

        if (estadoUsuario
                != RefreshTokenRotationStatus.EXITOSO) {

            return procesarUsuarioNoValido(
                usuarioId,
                estadoUsuario,
                ahora
            );
        }

        return ejecutarRotacion(
            usuario,
            tokenActual,
            ahora,
            ip
        );
    }

    // ========================================================
    // ROTATION EXECUTION
    // ========================================================

    private RefreshTokenRotationResult ejecutarRotacion(
        Usuario usuario,
        RefreshToken tokenActual,
        Instant ahora,
        String ip
    ) {

        AuthResult authentication =
            construirAuthResult(usuario);

        String nuevoToken =
            tokenGenerator.generarToken();

        String nuevoHash =
            tokenHasher.calcularHash(nuevoToken);

        tokenActual.revocar(
            ahora,
            RefreshTokenRevocationReason.ROTACION
        );

        /*
         * PostgreSQL permite un solo token no revocado
         * por familia.
         *
         * La revocacion debe llegar a la base de datos
         * antes de insertar el sucesor.
         */

        refreshTokenRepository.flush();

        RefreshToken sucesor =
            tokenActual.crearSucesor(
                nuevoHash,
                ahora,
                ip
            );

        RefreshToken persistido =
            refreshTokenRepository.saveAndFlush(
                sucesor
            );

        RefreshTokenResult refreshTokenResult =
            new RefreshTokenResult(
                usuario.getId(),
                persistido.getFamiliaId(),
                nuevoToken,
                persistido.getEmitidoEn(),
                persistido.getExpiraEn()
            );

        return RefreshTokenRotationResult.exitoso(
            authentication,
            refreshTokenResult
        );
    }

    // ========================================================
    // TOKEN REUSE DETECTION
    // ========================================================

    private RefreshTokenRotationResult procesarReutilizacion(
        UUID usuarioId,
        RefreshToken token,
        Instant ahora
    ) {

        if (!token.estaExpirado(ahora)) {

            refreshTokenRepository
                .revocarTokensPorFamilia(
                    usuarioId,
                    token.getFamiliaId(),
                    ahora,
                    RefreshTokenRevocationReason.REUTILIZACION
                );
        }

        /*
         * No lanzar una excepcion en esta transaccion.
         *
         * La revocacion debe confirmarse antes de
         * comunicar el rechazo al cliente.
         */

        return fallo(
            RefreshTokenRotationStatus.TOKEN_REUTILIZADO
        );
    }

    // ========================================================
    // USER STATE VALIDATION
    // ========================================================

    private RefreshTokenRotationStatus validarEstadoUsuario(
        Usuario usuario,
        Instant ahora
    ) {

        if (!usuario.isActivo()) {

            return RefreshTokenRotationStatus
                .USUARIO_INACTIVO;
        }

        if (usuario.estaBloqueado(ahora)) {

            return RefreshTokenRotationStatus
                .USUARIO_BLOQUEADO;
        }

        if (usuario.getAuthOrigen() != AuthOrigen.LOCAL) {

            return RefreshTokenRotationStatus
                .ESTADO_USUARIO_INVALIDO;
        }

        if (usuario.getRoles().isEmpty()) {

            return RefreshTokenRotationStatus
                .ESTADO_USUARIO_INVALIDO;
        }

        return RefreshTokenRotationStatus.EXITOSO;
    }

    private RefreshTokenRotationResult procesarUsuarioNoValido(
        UUID usuarioId,
        RefreshTokenRotationStatus estado,
        Instant ahora
    ) {

        RefreshTokenRevocationReason motivo =
            estado == RefreshTokenRotationStatus.USUARIO_INACTIVO

                ? RefreshTokenRevocationReason.USUARIO_DESACTIVADO

                : RefreshTokenRevocationReason.ESTADO_USUARIO_INVALIDO;

        refreshTokenRepository
            .revocarTokensPorUsuarioConMotivo(
                usuarioId,
                ahora,
                motivo
            );

        return fallo(estado);
    }

    // ========================================================
    // SINGLE SESSION REVOCATION
    // ========================================================

    @Override
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public SessionRevocationResult revocarSesion(
        UUID usuarioId,
        UUID familiaId
    ) {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        Objects.requireNonNull(
            familiaId,
            "familiaId"
        );

        authenticationLockPolicy.aplicar();

        boolean usuarioExiste = usuarioRepository
            .findByIdForUpdate(usuarioId)
            .isPresent();

        Instant ahora = obtenerInstanteActual();

        int tokensRevocados = 0;

        if (usuarioExiste) {

            tokensRevocados = refreshTokenRepository
                .revocarTokensPorFamilia(
                    usuarioId,
                    familiaId,
                    ahora,
                    RefreshTokenRevocationReason.CIERRE_SESION
                );
        }

        return new SessionRevocationResult(
            usuarioId,
            familiaId,
            tokensRevocados,
            ahora
        );
    }

    // ========================================================
    // GLOBAL SESSION REVOCATION
    // ========================================================

    @Override
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public SessionRevocationResult revocarTodasLasSesiones(
        UUID usuarioId
    ) {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        authenticationLockPolicy.aplicar();

        boolean usuarioExiste = usuarioRepository
            .findByIdForUpdate(usuarioId)
            .isPresent();

        Instant ahora = obtenerInstanteActual();

        int tokensRevocados = 0;

        if (usuarioExiste) {

            tokensRevocados = refreshTokenRepository
                .revocarTokensPorUsuarioConMotivo(
                    usuarioId,
                    ahora,
                    RefreshTokenRevocationReason.CIERRE_GLOBAL
                );
        }

        return new SessionRevocationResult(
            usuarioId,
            null,
            tokensRevocados,
            ahora
        );
    }

    // ========================================================
    // INTERNAL HELPERS
    // ========================================================

    private AuthResult construirAuthResult(
        Usuario usuario
    ) {

        return new AuthResult(
            usuario.getId(),
            usuario.getCorreo(),
            usuario.getRoles(),
            usuario.getAuthOrigen(),
            usuario.isDebeCambiarPassword()
        );
    }

    private RefreshTokenRotationResult fallo(
        RefreshTokenRotationStatus status
    ) {

        return RefreshTokenRotationResult.fallido(
            status
        );
    }

    private Instant obtenerInstanteActual() {

        return clock.instant()
            .truncatedTo(ChronoUnit.MICROS);
    }
}
