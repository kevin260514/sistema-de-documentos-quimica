
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

@Component
public class LocalAuthProvider implements AuthProvider {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String dummyPasswordHash;

    public LocalAuthProvider(
        UsuarioRepository usuarioRepository,
        PasswordEncoder passwordEncoder,
        Clock clock
    ) {
        this.usuarioRepository = Objects.requireNonNull(
            usuarioRepository,
            "usuarioRepository"
        );

        this.passwordEncoder = Objects.requireNonNull(
            passwordEncoder,
            "passwordEncoder"
        );

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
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
    @Transactional(readOnly = true)
    public AuthResult autenticar(AuthCredentials credentials) {

        Objects.requireNonNull(credentials, "credentials");

        Usuario usuario = usuarioRepository
            .findByCorreoWithRoles(credentials.getCorreo())
            .orElse(null);

        String passwordHash = usuario == null
            ? dummyPasswordHash
            : usuario.getPasswordHash();

        boolean passwordValido = passwordEncoder.matches(
            credentials.getPassword(),
            passwordHash
        );

        if (usuario == null
                || !passwordValido
                || !cuentaHabilitada(usuario)) {

            throw new InvalidCredentialsException();
        }

        return construirResultado(usuario);
    }

    private boolean cuentaHabilitada(Usuario usuario) {

        return usuario.isActivo()
            && usuario.getAuthOrigen() == getOrigen()
            && !usuario.estaBloqueado(clock.instant());
    }

    private AuthResult construirResultado(Usuario usuario) {

        return new AuthResult(
            usuario.getId(),
            usuario.getCorreo(),
            usuario.getRoles(),
            usuario.getAuthOrigen(),
            usuario.isDebeCambiarPassword()
        );
    }
}
