package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.usuario.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionAccessValidatorTest {
    private final Instant now = Instant.parse("2026-11-29T12:00:00Z");
    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();
    private final RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RefreshToken token = mock(RefreshToken.class);
    private final Usuario usuario = mock(Usuario.class);
    private final SessionAccessValidator validator = new SessionAccessValidator(
        tokens, usuarios, Clock.fixed(now, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(tokens.findTokenVigentePorFamilia(userId, familyId, now)).thenReturn(Optional.of(token));
        when(token.getExpiraEn()).thenReturn(now.plusSeconds(3600));
        when(usuarios.findByIdWithRoles(userId)).thenReturn(Optional.of(usuario));
        when(usuario.isActivo()).thenReturn(true);
        when(usuario.getAuthOrigen()).thenReturn(AuthOrigen.LOCAL);
        when(usuario.getRoles()).thenReturn(Set.of(Rol.ESTUDIANTE));
    }

    private Jwt jwt(boolean withSession, UUID session, Instant expiration, String role, boolean changePassword) {
        var builder = Jwt.withTokenValue("test-token").header("alg", "HS256")
            .subject(userId.toString()).issuedAt(now.minusSeconds(1)).expiresAt(expiration)
            .claim(JwtClaims.ROLES, List.of(role)).claim(JwtClaims.AUTH_ORIGIN, "LOCAL")
            .claim(JwtClaims.PASSWORD_CHANGE_REQUIRED, changePassword);
        if (withSession) builder.claim(JwtClaims.SESSION_ID, session.toString());
        return builder.build();
    }

    private Jwt validJwt() { return jwt(true, familyId, now.plusSeconds(900), "ESTUDIANTE", false); }

    @Test void aceptaSesionVigente() { assertFalse(validator.validate(validJwt()).hasErrors()); }
    @Test void rechazaSesionRevocada() {
        when(tokens.findTokenVigentePorFamilia(userId, familyId, now)).thenReturn(Optional.empty());
        assertTrue(validator.validate(validJwt()).hasErrors());
    }
    @Test void rechazaSidAusenteODesconocido() {
        assertTrue(validator.validate(jwt(false, familyId, now.plusSeconds(900), "ESTUDIANTE", false)).hasErrors());
        assertTrue(validator.validate(jwt(true, UUID.randomUUID(), now.plusSeconds(900), "ESTUDIANTE", false)).hasErrors());
    }
    @Test void rechazaCuentaInactivaOBloqueada() {
        when(usuario.isActivo()).thenReturn(false);
        assertTrue(validator.validate(validJwt()).hasErrors());
        when(usuario.isActivo()).thenReturn(true);
        when(usuario.estaBloqueado(now)).thenReturn(true);
        assertTrue(validator.validate(validJwt()).hasErrors());
    }
    @Test void rechazaRolesOEstadoPasswordDesactualizados() {
        assertTrue(validator.validate(jwt(true, familyId, now.plusSeconds(900), "ADMIN", false)).hasErrors());
        when(usuario.isDebeCambiarPassword()).thenReturn(true);
        assertTrue(validator.validate(validJwt()).hasErrors());
    }
    @Test void rechazaExpiracionSuperiorALaSesion() {
        assertTrue(validator.validate(jwt(true, familyId, now.plusSeconds(3601), "ESTUDIANTE", false)).hasErrors());
    }
}
