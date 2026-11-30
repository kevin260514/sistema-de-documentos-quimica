
package ec.edu.uce.fq.pasantias.auth.persistence;

import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenTest {

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final Instant EXPIRACION =
        AHORA.plus(Duration.ofHours(8));

    private static final String HASH =
        "a".repeat(64);

    private static final String NUEVO_HASH =
        "b".repeat(64);

    private static final String IP =
        "127.0.0.1";

    private Usuario usuario;

    private RefreshToken token;

    @BeforeEach
    void prepararPrueba() {

        usuario = new Usuario(
            "0000000001",
            "Usuario",
            "Prueba",
            "refresh-test@example.com",
            "test-password-hash",
            AHORA
        );

        usuario.asignarRol(Rol.ESTUDIANTE);

        token = crearToken();
    }

    // =====================================================
    // TOKEN CREATION
    // =====================================================

    @Test
    @DisplayName("Debe crear un refresh token inicial valido")
    void debeCrearTokenInicial() {

        assertAll(
            () -> assertNotNull(token.getId()),
            () -> assertNotNull(token.getFamiliaId()),
            () -> assertEquals(usuario, token.getUsuario()),
            () -> assertEquals(HASH, token.getTokenHash()),
            () -> assertEquals(AHORA, token.getEmitidoEn()),
            () -> assertEquals(EXPIRACION, token.getExpiraEn()),
            () -> assertEquals(IP, token.getIp()),
            () -> assertNull(token.getRevocadoEn()),
            () -> assertNull(token.getMotivoRevocacion()),
            () -> assertNull(token.getRotadoDesdeId()),
            () -> assertTrue(token.esTokenInicial()),
            () -> assertFalse(token.estaRevocado()),
            () -> assertFalse(token.fueRotado())
        );
    }

    @Test
    @DisplayName("Cada sesion inicial debe tener una familia diferente")
    void debeCrearFamiliasDiferentes() {

        RefreshToken segundo = crearToken();

        assertNotEquals(
            token.getFamiliaId(),
            segundo.getFamiliaId()
        );
    }

    @Test
    @DisplayName("Cada token debe tener un identificador diferente")
    void debeGenerarIdentificadoresDiferentes() {

        assertNotEquals(
            token.getId(),
            crearToken().getId()
        );
    }

    @Test
    @DisplayName("Debe establecer una duracion maxima de ocho horas")
    void debeEstablecerDuracionMaxima() {

        assertEquals(
            Duration.ofHours(8),
            Duration.between(
                token.getEmitidoEn(),
                token.getExpiraEn()
            )
        );
    }

    // =====================================================
    // INPUT VALIDATION
    // =====================================================

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        "hash-invalido",
        "ABC123",
        "123456789",
        "token"
    })
    @DisplayName("Debe rechazar hashes invalidos")
    void debeRechazarHashesInvalidos(String hash) {

        assertThrows(
            RuntimeException.class,
            () -> new RefreshToken(
                usuario,
                hash,
                AHORA,
                EXPIRACION,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes superiores a 64 caracteres")
    void debeRechazarHashLargo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                "a".repeat(65),
                AHORA,
                EXPIRACION,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes con caracteres no hexadecimales")
    void debeRechazarHashNoHexadecimal() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                "g".repeat(64),
                AHORA,
                EXPIRACION,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes en mayusculas")
    void debeRechazarHashMayusculas() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                "A".repeat(64),
                AHORA,
                EXPIRACION,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una expiracion anterior a la emision")
    void debeRechazarExpiracionAnterior() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH,
                AHORA,
                AHORA.minusSeconds(1),
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una expiracion igual a la emision")
    void debeRechazarExpiracionIgual() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH,
                AHORA,
                AHORA,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar duraciones superiores a ocho horas")
    void debeRechazarDuracionExcesiva() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH,
                AHORA,
                EXPIRACION.plusSeconds(1),
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar direcciones IP demasiado largas")
    void debeRechazarIpLarga() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH,
                AHORA,
                EXPIRACION,
                "1".repeat(46)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar caracteres de control en la IP")
    void debeRechazarCaracteresControl() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshToken(
                usuario,
                HASH,
                AHORA,
                EXPIRACION,
                "127.0.0.1\ninvalid"
            )
        );
    }

    // =====================================================
    // TOKEN EXPIRATION
    // =====================================================

    @Test
    @DisplayName("Debe estar vigente desde el instante de emision")
    void debeEstarVigenteDesdeEmision() {

        assertTrue(token.estaVigente(AHORA));
    }

    @Test
    @DisplayName("No debe estar vigente antes de su emision")
    void noDebeEstarVigenteAntesDeEmision() {

        assertFalse(
            token.estaVigente(AHORA.minusSeconds(1))
        );
    }

    @Test
    @DisplayName("Debe estar vigente antes de expirar")
    void debeEstarVigenteAntesDeExpirar() {

        assertTrue(
            token.estaVigente(
                EXPIRACION.minusNanos(1_000)
            )
        );
    }

    @Test
    @DisplayName("Debe expirar en el instante exacto establecido")
    void debeExpirarEnInstanteExacto() {

        assertAll(
            () -> assertTrue(
                token.estaExpirado(EXPIRACION)
            ),
            () -> assertFalse(
                token.estaVigente(EXPIRACION)
            )
        );
    }

    @Test
    @DisplayName("Debe permanecer expirado despues de la expiracion")
    void debePermanecerExpirado() {

        Instant despues =
            EXPIRACION.plusSeconds(60);

        assertAll(
            () -> assertTrue(
                token.estaExpirado(despues)
            ),
            () -> assertFalse(
                token.estaVigente(despues)
            )
        );
    }

    // =====================================================
    // TOKEN REVOCATION
    // =====================================================

    @Test
    @DisplayName("Debe revocar un token por cierre de sesion")
    void debeRevocarToken() {

        Instant revocacion =
            AHORA.plusSeconds(60);

        token.revocar(
            revocacion,
            RefreshTokenRevocationReason.CIERRE_SESION
        );

        assertAll(
            () -> assertTrue(token.estaRevocado()),
            () -> assertEquals(
                revocacion,
                token.getRevocadoEn()
            ),
            () -> assertEquals(
                RefreshTokenRevocationReason.CIERRE_SESION,
                token.getMotivoRevocacion()
            ),
            () -> assertFalse(
                token.estaVigente(revocacion)
            ),
            () -> assertFalse(token.fueRotado())
        );
    }

    @Test
    @DisplayName("Debe utilizar revocacion administrativa por defecto")
    void debeUtilizarMotivoPredeterminado() {

        token.revocar(AHORA.plusSeconds(60));

        assertEquals(
            RefreshTokenRevocationReason.ADMINISTRATIVA,
            token.getMotivoRevocacion()
        );
    }

    @Test
    @DisplayName("La revocacion debe ser idempotente")
    void debeMantenerRevocacionOriginal() {

        Instant primeraRevocacion =
            AHORA.plusSeconds(60);

        token.revocar(
            primeraRevocacion,
            RefreshTokenRevocationReason.CIERRE_SESION
        );

        token.revocar(
            primeraRevocacion.plusSeconds(60),
            RefreshTokenRevocationReason.CIERRE_GLOBAL
        );

        assertAll(
            () -> assertEquals(
                primeraRevocacion,
                token.getRevocadoEn()
            ),
            () -> assertEquals(
                RefreshTokenRevocationReason.CIERRE_SESION,
                token.getMotivoRevocacion()
            )
        );
    }

    @Test
    @DisplayName("Debe impedir revocaciones anteriores a la emision")
    void debeImpedirRevocacionAnterior() {

        assertThrows(
            IllegalArgumentException.class,
            () -> token.revocar(
                AHORA.minusSeconds(1),
                RefreshTokenRevocationReason.CIERRE_SESION
            )
        );

        assertFalse(token.estaRevocado());
    }

    // =====================================================
    // TOKEN ROTATION
    // =====================================================

    @Test
    @DisplayName("Debe identificar un token revocado por rotacion")
    void debeIdentificarRotacion() {

        token.revocar(
            AHORA.plusSeconds(60),
            RefreshTokenRevocationReason.ROTACION
        );

        assertAll(
            () -> assertTrue(token.fueRotado()),
            () -> assertTrue(token.estaRevocado()),
            () -> assertEquals(
                RefreshTokenRevocationReason.ROTACION,
                token.getMotivoRevocacion()
            )
        );
    }

    @Test
    @DisplayName("Debe crear un sucesor conservando la familia")
    void debeCrearSucesor() {

        Instant rotacion =
            AHORA.plusSeconds(60);

        token.revocar(
            rotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        RefreshToken sucesor =
            token.crearSucesor(
                NUEVO_HASH,
                rotacion,
                IP
            );

        assertAll(
            () -> assertNotEquals(
                token.getId(),
                sucesor.getId()
            ),
            () -> assertEquals(
                token.getId(),
                sucesor.getRotadoDesdeId()
            ),
            () -> assertEquals(
                token.getFamiliaId(),
                sucesor.getFamiliaId()
            ),
            () -> assertEquals(
                usuario,
                sucesor.getUsuario()
            ),
            () -> assertEquals(
                NUEVO_HASH,
                sucesor.getTokenHash()
            ),
            () -> assertEquals(
                rotacion,
                sucesor.getEmitidoEn()
            ),
            () -> assertEquals(
                EXPIRACION,
                sucesor.getExpiraEn()
            ),
            () -> assertFalse(
                sucesor.esTokenInicial()
            ),
            () -> assertFalse(
                sucesor.estaRevocado()
            ),
            () -> assertTrue(
                sucesor.estaVigente(rotacion)
            )
        );
    }

    @Test
    @DisplayName("La rotacion no debe extender la expiracion absoluta")
    void noDebeExtenderExpiracion() {

        Instant rotacion =
            AHORA.plus(Duration.ofHours(7));

        token.revocar(
            rotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        RefreshToken sucesor =
            token.crearSucesor(
                NUEVO_HASH,
                rotacion,
                IP
            );

        assertEquals(
            Duration.ofHours(1),
            Duration.between(
                sucesor.getEmitidoEn(),
                sucesor.getExpiraEn()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar la familia durante multiples rotaciones")
    void debeConservarFamiliaEnCadena() {

        Instant primeraRotacion =
            AHORA.plusSeconds(60);

        Instant segundaRotacion =
            AHORA.plusSeconds(120);

        token.revocar(
            primeraRotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        RefreshToken segundo =
            token.crearSucesor(
                NUEVO_HASH,
                primeraRotacion,
                IP
            );

        segundo.revocar(
            segundaRotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        RefreshToken tercero =
            segundo.crearSucesor(
                "c".repeat(64),
                segundaRotacion,
                IP
            );

        assertAll(
            () -> assertEquals(
                token.getFamiliaId(),
                tercero.getFamiliaId()
            ),
            () -> assertEquals(
                segundo.getId(),
                tercero.getRotadoDesdeId()
            ),
            () -> assertEquals(
                EXPIRACION,
                tercero.getExpiraEn()
            ),
            () -> assertTrue(token.estaRevocado()),
            () -> assertTrue(segundo.estaRevocado()),
            () -> assertTrue(
                tercero.estaVigente(segundaRotacion)
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sucesores de tokens no rotados")
    void debeImpedirSucesorSinRotacion() {

        assertThrows(
            IllegalStateException.class,
            () -> token.crearSucesor(
                NUEVO_HASH,
                AHORA.plusSeconds(60),
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sucesores de sesiones cerradas")
    void debeImpedirSucesorDeSesionCerrada() {

        Instant revocacion =
            AHORA.plusSeconds(60);

        token.revocar(
            revocacion,
            RefreshTokenRevocationReason.CIERRE_SESION
        );

        assertThrows(
            IllegalStateException.class,
            () -> token.crearSucesor(
                NUEVO_HASH,
                revocacion,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe impedir reutilizar el mismo hash durante una rotacion")
    void debeImpedirReutilizarHash() {

        Instant rotacion =
            AHORA.plusSeconds(60);

        token.revocar(
            rotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> token.crearSucesor(
                HASH,
                rotacion,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sucesores anteriores a la rotacion")
    void debeImpedirSucesorAnterior() {

        Instant rotacion =
            AHORA.plusSeconds(60);

        token.revocar(
            rotacion,
            RefreshTokenRevocationReason.ROTACION
        );

        assertThrows(
            RuntimeException.class,
            () -> token.crearSucesor(
                NUEVO_HASH,
                rotacion.minusSeconds(1),
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sucesores en el instante de expiracion")
    void debeImpedirSucesorExpirado() {

        token.revocar(
            AHORA.plusSeconds(60),
            RefreshTokenRevocationReason.ROTACION
        );

        assertThrows(
            RuntimeException.class,
            () -> token.crearSucesor(
                NUEVO_HASH,
                EXPIRACION,
                IP
            )
        );
    }

    @Test
    @DisplayName("Debe impedir la rotacion de un token expirado")
    void debeImpedirRotacionExpirada() {

        assertThrows(
            RuntimeException.class,
            () -> token.revocar(
                EXPIRACION,
                RefreshTokenRevocationReason.ROTACION
            )
        );

        assertFalse(token.estaRevocado());
    }

    // =====================================================
    // SENSITIVE INFORMATION
    // =====================================================

    @Test
    @DisplayName("toString no debe exponer el hash del token")
    void noDebeExponerHash() {

        assertFalse(
            token.toString().contains(HASH)
        );
    }

    @Test
    @DisplayName("toString no debe exponer datos sensibles del usuario")
    void noDebeExponerDatosUsuario() {

        String representacion =
            token.toString();

        assertAll(
            () -> assertFalse(
                representacion.contains(
                    usuario.getPasswordHash()
                )
            ),
            () -> assertFalse(
                representacion.contains(
                    usuario.getCorreo()
                )
            )
        );
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================

    private RefreshToken crearToken() {

        return new RefreshToken(
            usuario,
            HASH,
            AHORA,
            EXPIRACION,
            IP
        );
    }
}

