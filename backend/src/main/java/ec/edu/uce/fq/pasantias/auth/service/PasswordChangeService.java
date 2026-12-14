
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Coordinates password changes for authenticated users.
 *
 * Delegates password validation to PasswordPolicy.
 * Database triggers guarantee automatic session
 * revocation after password changes or account lockout.
 */
@Service
public class PasswordChangeService {

    private static final Pattern BCRYPT_HASH_PATTERN =
        Pattern.compile(
            "\\$2[aby]\\$(0[4-9]|1[0-4])\\$[./A-Za-z0-9]{53}"
        );

    private final UsuarioRepository usuarios;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final AuthParameterService parametros;
    private final AuthenticationLockPolicy lockPolicy;
    private final Clock clock;

    public PasswordChangeService(
        UsuarioRepository usuarios,
        RefreshTokenRepository tokens,
        PasswordEncoder encoder,
        PasswordPolicy policy,
        AuthParameterService parametros,
        AuthenticationLockPolicy lockPolicy,
        Clock clock
    ) {

        this.usuarios = Objects.requireNonNull(
            usuarios,
            "usuarios"
        );

        this.tokens = Objects.requireNonNull(
            tokens,
            "tokens"
        );

        this.encoder = Objects.requireNonNull(
            encoder,
            "encoder"
        );

        this.policy = Objects.requireNonNull(
            policy,
            "policy"
        );

        this.parametros = Objects.requireNonNull(
            parametros,
            "parametros"
        );

        this.lockPolicy = Objects.requireNonNull(
            lockPolicy,
            "lockPolicy"
        );

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
        );
    }

    // =====================================================
    // PASSWORD CHANGE
    // =====================================================

    /**
     * Changes the password within an independent transaction.
     *
     * Expected authentication rejections return false,
     * preserving failed attempts and account lockout.
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public boolean cambiar(
        UUID usuarioId,
        UUID familiaId,
        String actual,
        String nueva
    ) {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        Objects.requireNonNull(
            familiaId,
            "familiaId"
        );

        lockPolicy.aplicar();

        var limites =
            parametros.obtenerParametros();

        Usuario usuario = usuarios
            .findByIdForUpdate(usuarioId)
            .orElse(null);

        Instant ahora = clock.instant();

        if (!usuarioPuedeCambiarPassword(
                usuario,
                usuarioId,
                familiaId,
                ahora
            )) {

            return false;
        }

        if (!passwordActualValida(usuario, actual)) {

            if (usuario.getBloqueadoHasta() != null) {

                usuario.desbloquear();
            }

            usuario.registrarIntentoFallido();

            if (usuario.getIntentosFallidos()
                    >= limites.intentosBloqueo()) {

                usuario.bloquearHasta(
                    ahora.plus(limites.duracionBloqueo())
                );

                /*
                 * The V6 database trigger revokes
                 * all existing sessions atomically.
                 */
                usuarios.flush();
            }

            return false;
        }

        policy.validarNuevaPassword(nueva);

        if (encoder.matches(
                nueva,
                usuario.getPasswordHash()
            )) {

            throw new InvalidPasswordException(
                "La nueva contrasena debe ser diferente"
            );
        }

        usuario.cambiarPasswordHash(
            encoder.encode(nueva)
        );

        usuario.desbloquear();

        /*
         * The existing database trigger revokes
         * all sessions after the password hash changes.
         */
        usuarios.flush();

        return true;
    }

    // =====================================================
    // USER AND SESSION VALIDATION
    // =====================================================

    private boolean usuarioPuedeCambiarPassword(
        Usuario usuario,
        UUID usuarioId,
        UUID familiaId,
        Instant ahora
    ) {

        return usuario != null

            && usuario.isActivo()

            && !usuario.estaBloqueado(ahora)

            && usuario.getAuthOrigen() == AuthOrigen.LOCAL

            && !usuario.getRoles().isEmpty()

            && tokens.findTokenVigentePorFamilia(
                usuarioId,
                familiaId,
                ahora
            ).isPresent();
    }

    // =====================================================
    // CURRENT PASSWORD VERIFICATION
    // =====================================================

    private boolean passwordActualValida(
        Usuario usuario,
        String password
    ) {

        return policy.cumpleLimitesTecnicos(password)

            && hashValido(usuario.getPasswordHash())

            && encoder.matches(
                password,
                usuario.getPasswordHash()
            );
    }

    private boolean hashValido(String hash) {

        return hash != null

            && BCRYPT_HASH_PATTERN
                .matcher(hash)
                .matches();
    }
}

