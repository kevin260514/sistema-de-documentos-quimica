
package ec.edu.uce.fq.pasantias.persistence;

import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenRepositoryTest
        extends JpaIntegrationTestSupport {

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final String HASH_A = "a".repeat(64);
    private static final String HASH_B = "b".repeat(64);
    private static final String HASH_C = "c".repeat(64);
    private static final String HASH_D = "d".repeat(64);

    private static final String IP_PRUEBA = "192.0.2.10";

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EntityManager entityManager;

    private Usuario usuario;

    @BeforeEach
    void prepararUsuario() {
        usuario = crearUsuario(
            "0000000001",
            "usuario@example.com"
        );
    }

    @Test
    @DisplayName("Debe persistir y recuperar un refresh token")
    void debePersistirYRecuperarToken() {

        UUID id = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        RefreshToken recuperado = refreshTokenRepository
            .findById(id)
            .orElseThrow();

        assertAll(
            () -> assertEquals(id, recuperado.getId()),
            () -> assertEquals(
                HASH_A,
                recuperado.getTokenHash()
            ),
            () -> assertEquals(
                usuario.getId(),
                recuperado.getUsuario().getId()
            ),
            () -> assertEquals(
                AHORA,
                recuperado.getEmitidoEn()
            ),
            () -> assertEquals(
                AHORA.plus(8, ChronoUnit.HOURS),
                recuperado.getExpiraEn()
            ),
            () -> assertEquals(
                IP_PRUEBA,
                recuperado.getIp()
            ),
            () -> assertNull(recuperado.getRevocadoEn())
        );
    }

    @Test
    @DisplayName("Debe encontrar un refresh token por su hash")
    void debeEncontrarTokenPorHash() {

        UUID id = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        RefreshToken encontrado = refreshTokenRepository
            .findByTokenHash(HASH_A)
            .orElseThrow();

        assertEquals(id, encontrado.getId());
    }

    @Test
    @DisplayName("Debe devolver Optional vacio para un hash inexistente")
    void debeDevolverOptionalVacio() {

        assertTrue(
            refreshTokenRepository
                .findByTokenHash(HASH_A)
                .isEmpty()
        );
    }

    @Test
    @DisplayName("Debe recuperar los tokens asociados a un usuario")
    void debeRecuperarTokensPorUsuario() {

        Usuario otroUsuario = crearUsuario(
            "0000000002",
            "otro@example.com"
        );

        guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        guardarToken(
            crearTokenVigente(usuario, HASH_B)
        );

        guardarToken(
            crearTokenVigente(otroUsuario, HASH_C)
        );

        List<RefreshToken> tokens =
            refreshTokenRepository.findByUsuario_Id(
                usuario.getId()
            );

        assertAll(
            () -> assertEquals(2, tokens.size()),
            () -> assertTrue(
                tokens.stream().allMatch(
                    token -> token.getUsuario()
                        .getId()
                        .equals(usuario.getId())
                )
            )
        );
    }

    @Test
    @DisplayName("Debe incluir un token vigente")
    void debeIncluirTokenVigente() {

        UUID id = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        List<RefreshToken> tokens =
            refreshTokenRepository.findTokensVigentes(
                usuario.getId(),
                AHORA
            );

        assertAll(
            () -> assertEquals(1, tokens.size()),
            () -> assertEquals(id, tokens.getFirst().getId())
        );
    }

    @Test
    @DisplayName("Debe excluir tokens expirados")
    void debeExcluirTokensExpirados() {

        guardarToken(
            crearTokenExpirado(usuario, HASH_A)
        );

        assertTrue(
            refreshTokenRepository.findTokensVigentes(
                usuario.getId(),
                AHORA
            ).isEmpty()
        );
    }

    @Test
    @DisplayName("Debe excluir tokens en el instante de expiracion")
    void debeExcluirTokenEnInstanteExpiracion() {

        RefreshToken token = new RefreshToken(
            usuario,
            HASH_A,
            AHORA.minus(8, ChronoUnit.HOURS),
            AHORA,
            IP_PRUEBA
        );

        guardarToken(token);

        assertTrue(
            refreshTokenRepository.findTokensVigentes(
                usuario.getId(),
                AHORA
            ).isEmpty()
        );
    }

    @Test
    @DisplayName("Debe excluir tokens revocados")
    void debeExcluirTokensRevocados() {

        RefreshToken token =
            crearTokenVigente(usuario, HASH_A);

        token.revocar(AHORA);

        guardarToken(token);

        assertTrue(
            refreshTokenRepository.findTokensVigentes(
                usuario.getId(),
                AHORA
            ).isEmpty()
        );
    }

    @Test
    @DisplayName("Debe excluir tokens con fecha de emision futura")
    void debeExcluirTokensNoEmitidos() {

        RefreshToken token = new RefreshToken(
            usuario,
            HASH_A,
            AHORA.plus(1, ChronoUnit.HOURS),
            AHORA.plus(9, ChronoUnit.HOURS),
            IP_PRUEBA
        );

        guardarToken(token);

        assertTrue(
            refreshTokenRepository.findTokensVigentes(
                usuario.getId(),
                AHORA
            ).isEmpty()
        );
    }

    @Test
    @DisplayName("Debe recuperar los tokens expirados")
    void debeRecuperarTokensExpirados() {

        UUID idExpirado = guardarToken(
            crearTokenExpirado(usuario, HASH_A)
        );

        guardarToken(
            crearTokenVigente(usuario, HASH_B)
        );

        List<RefreshToken> tokens =
            refreshTokenRepository
                .findByExpiraEnLessThanEqual(AHORA);

        assertAll(
            () -> assertEquals(1, tokens.size()),
            () -> assertEquals(
                idExpirado,
                tokens.getFirst().getId()
            )
        );
    }

    @Test
    @DisplayName("Debe recuperar los tokens revocados de un usuario")
    void debeRecuperarTokensRevocados() {

        RefreshToken revocado =
            crearTokenVigente(usuario, HASH_A);

        revocado.revocar(AHORA);

        UUID idRevocado = guardarToken(revocado);

        guardarToken(
            crearTokenVigente(usuario, HASH_B)
        );

        List<RefreshToken> tokens =
            refreshTokenRepository
                .findByUsuario_IdAndRevocadoEnIsNotNull(
                    usuario.getId()
                );

        assertAll(
            () -> assertEquals(1, tokens.size()),
            () -> assertEquals(
                idRevocado,
                tokens.getFirst().getId()
            )
        );
    }

    @Test
    @DisplayName("Debe revocar todos los tokens no revocados del usuario")
    void debeRevocarTokensPorUsuario() {

        Usuario otroUsuario = crearUsuario(
            "0000000002",
            "otro@example.com"
        );

        guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        guardarToken(
            crearTokenVigente(usuario, HASH_B)
        );

        UUID idOtroToken = guardarToken(
            crearTokenVigente(otroUsuario, HASH_C)
        );

        Instant fechaRevocacion =
            AHORA.plus(1, ChronoUnit.HOURS);

        int registrosModificados =
            refreshTokenRepository.revocarTokensPorUsuario(
                usuario.getId(),
                fechaRevocacion
            );

        List<RefreshToken> tokens =
            refreshTokenRepository.findByUsuario_Id(
                usuario.getId()
            );

        RefreshToken otroToken = refreshTokenRepository
            .findById(idOtroToken)
            .orElseThrow();

        assertAll(
            () -> assertEquals(2, registrosModificados),
            () -> assertEquals(2, tokens.size()),
            () -> assertTrue(
                tokens.stream().allMatch(
                    token -> fechaRevocacion.equals(
                        token.getRevocadoEn()
                    )
                )
            ),
            () -> assertFalse(otroToken.estaRevocado())
        );
    }

    @Test
    @DisplayName("La revocacion masiva debe ser idempotente")
    void debeRevocarTokensDeFormaIdempotente() {

        UUID id = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        int primeraRevocacion =
            refreshTokenRepository.revocarTokensPorUsuario(
                usuario.getId(),
                AHORA
            );

        int segundaRevocacion =
            refreshTokenRepository.revocarTokensPorUsuario(
                usuario.getId(),
                AHORA.plus(1, ChronoUnit.HOURS)
            );

        RefreshToken recuperado = refreshTokenRepository
            .findById(id)
            .orElseThrow();

        assertAll(
            () -> assertEquals(1, primeraRevocacion),
            () -> assertEquals(0, segundaRevocacion),
            () -> assertEquals(
                AHORA,
                recuperado.getRevocadoEn()
            )
        );
    }

    @Test
    @DisplayName("La revocacion no debe preceder a la emision")
    void debeRespetarFechaMinimaRevocacion() {

        Instant emision =
            AHORA.plus(1, ChronoUnit.HOURS);

        RefreshToken token = new RefreshToken(
            usuario,
            HASH_A,
            emision,
            emision.plus(8, ChronoUnit.HOURS),
            IP_PRUEBA
        );

        UUID id = guardarToken(token);

        int modificados =
            refreshTokenRepository.revocarTokensPorUsuario(
                usuario.getId(),
                AHORA
            );

        RefreshToken recuperado = refreshTokenRepository
            .findById(id)
            .orElseThrow();

        assertAll(
            () -> assertEquals(1, modificados),
            () -> assertEquals(
                emision,
                recuperado.getRevocadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes duplicados")
    void debeRechazarHashDuplicado() {

        guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        RefreshToken duplicado =
            crearTokenVigente(usuario, HASH_A);

        assertThrows(
            DataIntegrityViolationException.class,
            () -> refreshTokenRepository
                .saveAndFlush(duplicado)
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes con formato invalido")
    void debeRechazarHashInvalido() {

        assertThrows(
            IllegalArgumentException.class,
            () -> crearTokenVigente(
                usuario,
                "hash-invalido"
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una expiracion anterior a la emision")
    void debeRechazarExpiracionInvalida() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH_A,
                AHORA,
                AHORA.minus(1, ChronoUnit.HOURS),
                IP_PRUEBA
            )
        );
    }

    @Test
    @DisplayName("Debe revocar tokens al cambiar el hash de contrasena")
    void debeRevocarTokensAlCambiarPassword() {

        UUID idToken = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        Usuario recuperado = usuarioRepository
            .findById(usuario.getId())
            .orElseThrow();

        recuperado.cambiarPasswordHash(
            "nuevo-hash-de-prueba"
        );

        usuarioRepository.flush();
        entityManager.clear();

        RefreshToken token = refreshTokenRepository
            .findById(idToken)
            .orElseThrow();

        assertTrue(token.estaRevocado());
    }

    @Test
    @DisplayName("Debe revocar tokens al desactivar un usuario")
    void debeRevocarTokensAlDesactivarUsuario() {

        UUID idToken = guardarToken(
            crearTokenVigente(usuario, HASH_A)
        );

        Usuario recuperado = usuarioRepository
            .findById(usuario.getId())
            .orElseThrow();

        recuperado.desactivar();

        usuarioRepository.flush();
        entityManager.clear();

        RefreshToken token = refreshTokenRepository
            .findById(idToken)
            .orElseThrow();

        assertTrue(token.estaRevocado());
    }

    @Test
    @DisplayName("No debe revocar tokens al actualizar datos personales")
    void noDebeRevocarTokensAlActualizarDatosPersonales() {

        UUID idToken = guardarToken(
            crearTokenVigente(usuario, HASH_D)
        );

        Usuario recuperado = usuarioRepository
            .findById(usuario.getId())
            .orElseThrow();

        recuperado.actualizarDatosPersonales(
            "Nuevo nombre",
            "Nuevo apellido",
            "actualizado@example.com"
        );

        usuarioRepository.flush();
        entityManager.clear();

        RefreshToken token = refreshTokenRepository
            .findById(idToken)
            .orElseThrow();

        assertFalse(token.estaRevocado());
    }

    // Metodos auxiliares

    private Usuario crearUsuario(
        String cedula,
        String correo
    ) {
        Usuario nuevoUsuario = new Usuario(
            cedula,
            "Usuario",
            "Prueba",
            correo,
            "hash-de-prueba",
            AHORA
        );

        nuevoUsuario.asignarRol(Rol.ESTUDIANTE);

        return usuarioRepository.saveAndFlush(
            nuevoUsuario
        );
    }

    private RefreshToken crearTokenVigente(
        Usuario propietario,
        String hash
    ) {
        return new RefreshToken(
            propietario,
            hash,
            AHORA,
            AHORA.plus(8, ChronoUnit.HOURS),
            IP_PRUEBA
        );
    }

    private RefreshToken crearTokenExpirado(
        Usuario propietario,
        String hash
    ) {
        return new RefreshToken(
            propietario,
            hash,
            AHORA.minus(9, ChronoUnit.HOURS),
            AHORA.minus(1, ChronoUnit.HOURS),
            IP_PRUEBA
        );
    }

    private UUID guardarToken(RefreshToken token) {

        RefreshToken persistido =
            refreshTokenRepository.saveAndFlush(token);

        UUID id = persistido.getId();

        entityManager.clear();

        return id;
    }
}
