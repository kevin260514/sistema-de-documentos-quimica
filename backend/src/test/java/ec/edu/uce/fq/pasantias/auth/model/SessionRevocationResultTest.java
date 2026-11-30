
package ec.edu.uce.fq.pasantias.auth.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SessionRevocationResultTest {

    private static final UUID USUARIO_ID =
        UUID.randomUUID();

    private static final UUID FAMILIA_ID =
        UUID.randomUUID();

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    // =====================================================
    // SINGLE SESSION REVOCATION
    // =====================================================

    @Test
    @DisplayName("Debe construir una revocacion individual valida")
    void debeConstruirRevocacionIndividual() {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                AHORA
            );

        assertAll(
            () -> assertEquals(
                USUARIO_ID,
                resultado.usuarioId()
            ),
            () -> assertEquals(
                FAMILIA_ID,
                resultado.familiaId()
            ),
            () -> assertEquals(
                1,
                resultado.tokensRevocados()
            ),
            () -> assertEquals(
                AHORA,
                resultado.fechaRevocacion()
            ),
            () -> assertFalse(
                resultado.esRevocacionGlobal()
            ),
            () -> assertTrue(
                resultado.modificoTokens()
            )
        );
    }

    @Test
    @DisplayName("Debe permitir una revocacion individual sin cambios")
    void debePermitirRevocacionIndividualSinCambios() {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                0,
                AHORA
            );

        assertAll(
            () -> assertFalse(
                resultado.esRevocacionGlobal()
            ),
            () -> assertFalse(
                resultado.modificoTokens()
            ),
            () -> assertEquals(
                0,
                resultado.tokensRevocados()
            )
        );
    }

    // =====================================================
    // GLOBAL SESSION REVOCATION
    // =====================================================

    @Test
    @DisplayName("Debe construir una revocacion global")
    void debeConstruirRevocacionGlobal() {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                null,
                5,
                AHORA
            );

        assertAll(
            () -> assertTrue(
                resultado.esRevocacionGlobal()
            ),
            () -> assertTrue(
                resultado.modificoTokens()
            ),
            () -> assertNull(
                resultado.familiaId()
            ),
            () -> assertEquals(
                5,
                resultado.tokensRevocados()
            )
        );
    }

    @Test
    @DisplayName("Debe permitir una revocacion global sin sesiones activas")
    void debePermitirRevocacionGlobalSinCambios() {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                null,
                0,
                AHORA
            );

        assertAll(
            () -> assertTrue(
                resultado.esRevocacionGlobal()
            ),
            () -> assertFalse(
                resultado.modificoTokens()
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        1,
        2,
        5,
        10,
        100,
        Integer.MAX_VALUE
    })
    @DisplayName("Debe identificar cantidades positivas de tokens revocados")
    void debeIdentificarTokensModificados(
        int cantidad
    ) {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                null,
                cantidad,
                AHORA
            );

        assertAll(
            () -> assertTrue(
                resultado.modificoTokens()
            ),
            () -> assertEquals(
                cantidad,
                resultado.tokensRevocados()
            )
        );
    }

    // =====================================================
    // INPUT VALIDATION
    // =====================================================

    @Test
    @DisplayName("Debe rechazar un usuario nulo")
    void debeRechazarUsuarioNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionRevocationResult(
                null,
                FAMILIA_ID,
                1,
                AHORA
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una fecha de revocacion nula")
    void debeRechazarFechaNula() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                null
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        -1,
        -2,
        -10,
        -100,
        Integer.MIN_VALUE
    })
    @DisplayName("Debe rechazar cantidades negativas")
    void debeRechazarCantidadesNegativas(
        int cantidad
    ) {

        assertThrows(
            IllegalArgumentException.class,
            () -> new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                cantidad,
                AHORA
            )
        );
    }

    // =====================================================
    // RESULT CONSISTENCY
    // =====================================================

    @Test
    @DisplayName("Debe mantener la fecha exacta de revocacion")
    void debeMantenerFechaRevocacion() {

        Instant fecha =
            AHORA.plusNanos(123_000);

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                fecha
            );

        assertEquals(
            fecha,
            resultado.fechaRevocacion()
        );
    }

    @Test
    @DisplayName("Resultados identicos deben ser iguales")
    void resultadosIdenticosDebenSerIguales() {

        SessionRevocationResult primero =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                AHORA
            );

        SessionRevocationResult segundo =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                AHORA
            );

        assertAll(
            () -> assertEquals(
                primero,
                segundo
            ),
            () -> assertEquals(
                primero.hashCode(),
                segundo.hashCode()
            )
        );
    }

    @Test
    @DisplayName("Debe distinguir revocaciones de familias diferentes")
    void debeDistinguirFamiliasDiferentes() {

        SessionRevocationResult primero =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                AHORA
            );

        SessionRevocationResult segundo =
            new SessionRevocationResult(
                USUARIO_ID,
                UUID.randomUUID(),
                1,
                AHORA
            );

        assertNotEquals(
            primero,
            segundo
        );
    }

    // =====================================================
    // SENSITIVE INFORMATION
    // =====================================================

    @Test
    @DisplayName("No debe exponer identificadores mediante toString")
    void noDebeExponerIdentificadores() {

        SessionRevocationResult resultado =
            new SessionRevocationResult(
                USUARIO_ID,
                FAMILIA_ID,
                1,
                AHORA
            );

        String representacion =
            resultado.toString();

        assertAll(
            () -> assertFalse(
                representacion.contains(
                    USUARIO_ID.toString()
                )
            ),
            () -> assertFalse(
                representacion.contains(
                    FAMILIA_ID.toString()
                )
            )
        );
    }
}
