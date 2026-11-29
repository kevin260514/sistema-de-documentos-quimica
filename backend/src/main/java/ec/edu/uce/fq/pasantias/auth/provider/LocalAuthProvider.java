
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementacion local del contrato interno
 * de verificacion de credenciales.
 *
 * No consulta repositorios, no administra
 * transacciones y no modifica usuarios.
 */
@Component
public class LocalAuthProvider implements AuthProvider {

    private static final Logger LOGGER =
        LoggerFactory.getLogger(LocalAuthProvider.class);

    private static final int MAXIMO_COSTE_BCRYPT = 14;

    private static final Pattern BCRYPT_PATTERN =
        Pattern.compile(
            "\\A\\$2[aby]\\$"
                + "(0[4-9]|[12][0-9]|3[01])\\$"
                + "[./A-Za-z0-9]{21}[.Oeu]"
                + "[./A-Za-z0-9]{30}[.CGKOSWaeimquy26]"
                + "\\z"
        );

    private final PasswordEncoder passwordEncoder;

    private final PasswordPolicy passwordPolicy;

    private final String dummyPasswordHash;

    public LocalAuthProvider(
        PasswordEncoder passwordEncoder,
        PasswordPolicy passwordPolicy
    ) {

        this.passwordEncoder = Objects.requireNonNull(
            passwordEncoder,
            "passwordEncoder"
        );

        this.passwordPolicy = Objects.requireNonNull(
            passwordPolicy,
            "passwordPolicy"
        );

        this.dummyPasswordHash = passwordEncoder.encode(
            UUID.randomUUID().toString()
        );
    }

    @Override
    public AuthOrigen getOrigen() {

        return AuthOrigen.LOCAL;
    }

    @Override
    public boolean validarCredenciales(
        AuthCredentials credentials
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        try {

            passwordPolicy.validarLimitesTecnicos(
                credentials.getPassword()
            );

            return true;

        } catch (InvalidPasswordException exception) {

            return false;
        }
    }

    @Override
    public AuthenticationOutcome evaluarCredenciales(
        AuthCredentials credentials,
        Usuario usuario,
        Instant ahora
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        Objects.requireNonNull(
            ahora,
            "ahora"
        );

        if (!validarCredenciales(credentials)) {

            return AuthenticationOutcome.failure(
                AuthenticationStatus.INVALID_PASSWORD_FORMAT
            );
        }

        String password =
            credentials.getPassword();

        if (usuario == null) {

            verificarHashFicticio(password);

            return AuthenticationOutcome.failure(
                AuthenticationStatus.USER_NOT_FOUND
            );
        }

        if (!usuario.getCorreo().equals(
                credentials.getCorreo())) {

            throw new IllegalStateException(
                "El usuario recuperado no corresponde a las credenciales"
            );
        }

        AuthenticationStatus estadoPassword =
            verificarPassword(
                password,
                usuario.getPasswordHash()
            );

        AuthenticationStatus estadoCuenta =
            evaluarEstadoCuenta(
                usuario,
                ahora
            );

        if (estadoCuenta != AuthenticationStatus.SUCCESS) {

            return AuthenticationOutcome.failure(
                estadoCuenta
            );
        }

        if (estadoPassword != AuthenticationStatus.SUCCESS) {

            return AuthenticationOutcome.failure(
                estadoPassword
            );
        }

        return AuthenticationOutcome.success(
            construirResultado(usuario)
        );
    }

    private AuthenticationStatus verificarPassword(
        String password,
        String passwordHash
    ) {

        if (!esHashBCryptValido(passwordHash)) {

            LOGGER.warn(
                "Se detecto un hash de autenticacion incompatible"
            );

            verificarHashFicticio(password);

            return AuthenticationStatus.INVALID_PASSWORD_HASH;
        }

        try {

            boolean passwordValido =
                passwordEncoder.matches(
                    password,
                    passwordHash
                );

            return passwordValido
                ? AuthenticationStatus.SUCCESS
                : AuthenticationStatus.INVALID_CREDENTIALS;

        } catch (IllegalArgumentException exception) {

            LOGGER.warn(
                "No fue posible verificar el hash de autenticacion"
            );

            verificarHashFicticio(password);

            return AuthenticationStatus.INVALID_PASSWORD_HASH;
        }
    }

    /**
     * Comprueba la estructura canonica del hash
     * y su coste operativo antes de verificarlo.
     *
     * Esta validacion no comprueba la correspondencia
     * entre la contrasena y el hash almacenado.
     */
    private boolean esHashBCryptValido(
        String passwordHash
    ) {

        if (passwordHash == null) {

            return false;
        }

        Matcher matcher =
            BCRYPT_PATTERN.matcher(passwordHash);

        if (!matcher.matches()) {

            return false;
        }

        int coste = Integer.parseInt(
            matcher.group(1)
        );

        return coste <= MAXIMO_COSTE_BCRYPT;
    }

    private void verificarHashFicticio(
        String password
    ) {

        passwordEncoder.matches(
            password,
            dummyPasswordHash
        );
    }

    private AuthenticationStatus evaluarEstadoCuenta(
        Usuario usuario,
        Instant ahora
    ) {

        if (!usuario.isActivo()) {

            return AuthenticationStatus.ACCOUNT_DISABLED;
        }

        if (usuario.getAuthOrigen() != getOrigen()) {

            return AuthenticationStatus.INVALID_AUTH_ORIGIN;
        }

        if (usuario.estaBloqueado(ahora)) {

            return AuthenticationStatus.ACCOUNT_LOCKED;
        }

        return AuthenticationStatus.SUCCESS;
    }

    private AuthResult construirResultado(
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
}
