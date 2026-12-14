package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Validates current session and account state after signature validation. */
@Component
public class SessionAccessValidator implements OAuth2TokenValidator<Jwt> {

    private final RefreshTokenRepository tokens;
    private final UsuarioRepository usuarios;
    private final Clock clock;

    public SessionAccessValidator(
        RefreshTokenRepository tokens,
        UsuarioRepository usuarios,
        Clock clock
    ) {
        this.tokens = Objects.requireNonNull(tokens);
        this.usuarios = Objects.requireNonNull(usuarios);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW,
        isolation = Isolation.REPEATABLE_READ, timeout = 5)
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (jwt == null || jwt.getExpiresAt() == null) {
            return invalid();
        }
        UUID usuarioId = parseUuid(jwt.getClaims().get(JwtClaims.SUBJECT));
        UUID familiaId = parseUuid(jwt.getClaims().get(JwtClaims.SESSION_ID));
        if (usuarioId == null || familiaId == null) {
            return invalid();
        }

        Instant ahora = clock.instant();
        if (!jwt.getExpiresAt().isAfter(ahora)) {
            return invalid();
        }
        RefreshToken token = tokens.findTokenVigentePorFamilia(
            usuarioId, familiaId, ahora
        ).orElse(null);
        if (token == null || jwt.getExpiresAt().isAfter(token.getExpiraEn())) {
            return invalid();
        }

        Usuario usuario = usuarios.findByIdWithRoles(usuarioId).orElse(null);
        if (usuario == null || !usuario.isActivo()
            || usuario.estaBloqueado(ahora)
            || usuario.getAuthOrigen() != AuthOrigen.LOCAL
            || !usuario.getAuthOrigen().name().equals(
                jwt.getClaims().get(JwtClaims.AUTH_ORIGIN))
            || !Boolean.valueOf(usuario.isDebeCambiarPassword()).equals(
                jwt.getClaims().get(JwtClaims.PASSWORD_CHANGE_REQUIRED))
            || !rolesCoinciden(usuario, jwt)) {
            return invalid();
        }
        return OAuth2TokenValidatorResult.success();
    }

    private boolean rolesCoinciden(Usuario usuario, Jwt jwt) {
        Object value = jwt.getClaims().get(JwtClaims.ROLES);
        if (!(value instanceof Collection<?> roles)) {
            return false;
        }
        Set<String> actuales = usuario.getRoles().stream()
            .map(Enum::name).collect(Collectors.toSet());
        return !actuales.isEmpty() && roles.size() == actuales.size()
            && actuales.containsAll(roles);
    }

    private static UUID parseUuid(Object value) {
        if (!(value instanceof String text)) {
            return null;
        }
        try {
            UUID uuid = UUID.fromString(text);
            return uuid.toString().equals(text) ? uuid : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(
            new OAuth2Error("invalid_token", "Token de acceso invalido", null)
        );
    }
}
