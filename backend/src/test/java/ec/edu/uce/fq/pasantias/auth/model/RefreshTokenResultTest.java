
package ec.edu.uce.fq.pasantias.auth.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenResultTest {

    private static final UUID USUARIO_ID =
        UUID.randomUUID();

    private static final UUID FAMILIA_ID =
        UUID.randomUUID();

    private static final String TOKEN =
        "A".repeat(43);

    private static final Instant EMISION =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final Instant EXPIRACION =
        EMISION.plus(Duration.ofHours(8));

    @Test
    @DisplayName("Debe construir un resultado valido")
    void debeConstruirResultadoValido() {

        RefreshTokenResult resultado = crearResultado();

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
                TOKEN,
                resultado.tokenValue()
            ),
            () -> assertEquals(
                EMISION,
                resultado.issuedAt()
            ),
            () -> assertEquals(
                EXPIRACION,
                resultado.expiresAt()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un usuario nulo")
    void debeRechazarUsuarioNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new RefreshTokenResult(
                null,
                FAMILIA_ID,
                TOKEN,
                EMISION,
                EXPIRACION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una familia nula")
    void debeRechazarFamiliaNula() {

        assertThrows(
            NullPointerException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                null,
                TOKEN,
                EMISION,
                EXPIRACION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un token nulo")
    void debeRechazarTokenNulo() {

        assertThrows(
            RuntimeException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                null,
                EMISION,
                EXPIRACION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar tokens vacios")
    void debeRechazarTokenVacio() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                "",
                EMISION,
                EXPIRACION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una fecha de emision nula")
    void debeRechazarEmisionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                null,
                EXPIRACION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una fecha de expiracion nula")
    void debeRechazarExpiracionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                EMISION,
                null
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una expiracion anterior")
    void debeRechazarExpiracionAnterior() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                EMISION,
                EMISION.minusSeconds(1)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una expiracion igual a la emision")
    void debeRechazarExpiracionIgual() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                EMISION,
                EMISION
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar duraciones superiores a ocho horas")
    void debeRechazarDuracionExcesiva() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                EMISION,
                EXPIRACION.plusSeconds(1)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar una duracion inferior durante una rotacion")
    void debeAceptarDuracionRestante() {

        RefreshTokenResult resultado =
            new RefreshTokenResult(
                USUARIO_ID,
                FAMILIA_ID,
                TOKEN,
                EMISION.plus(Duration.ofHours(7)),
                EXPIRACION
            );

        assertEquals(
            Duration.ofHours(1),
            resultado.obtenerDuracionRestante(
                resultado.issuedAt()
            )
        );
    }

    @Test
    @DisplayName("No debe estar expirado al emitirse")
    void noDebeEstarExpiradoAlEmitirse() {

        assertFalse(
            crearResultado().estaExpirado(EMISION)
        );
    }

    @Test
    @DisplayName("Debe expirar en el instante exacto")
    void debeExpirarEnInstanteExacto() {

        assertTrue(
            crearResultado().estaExpirado(EXPIRACION)
        );
    }

    @Test
    @DisplayName("Debe permanecer expirado despues del vencimiento")
    void debePermanecerExpirado() {

        assertTrue(
            crearResultado().estaExpirado(
                EXPIRACION.plusSeconds(1)
            )
        );
    }

    @Test
    @DisplayName("Debe calcular ocho horas al emitirse")
    void debeCalcularDuracionInicial() {

        assertEquals(
            Duration.ofHours(8),
            crearResultado()
                .obtenerDuracionRestante(EMISION)
        );
    }

    @Test
    @DisplayName("Debe calcular correctamente la duracion restante")
    void debeCalcularDuracionRestante() {

        assertEquals(
            Duration.ofHours(5),
            crearResultado().obtenerDuracionRestante(
                EMISION.plus(Duration.ofHours(3))
            )
        );
    }

    @Test
    @DisplayName("Debe retornar cero al expirar")
    void debeRetornarCeroAlExpirar() {

        assertEquals(
            Duration.ZERO,
            crearResultado()
                .obtenerDuracionRestante(EXPIRACION)
        );
    }

    @Test
    @DisplayName("No debe retornar una duracion negativa")
    void noDebeRetornarDuracionNegativa() {

        assertEquals(
            Duration.ZERO,
            crearResultado().obtenerDuracionRestante(
                EXPIRACION.plusSeconds(60)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar consultas anteriores a la emision")
    void debeRechazarConsultaAnterior() {

        assertThrows(
            IllegalArgumentException.class,
            () -> crearResultado()
                .obtenerDuracionRestante(
                    EMISION.minusSeconds(1)
                )
        );
    }

    @Test
    @DisplayName("No debe exponer el token mediante toString")
    void noDebeExponerToken() {

        assertFalse(
            crearResultado()
                .toString()
                .contains(TOKEN)
        );
    }

    private RefreshTokenResult crearResultado() {

        return new RefreshTokenResult(
            USUARIO_ID,
            FAMILIA_ID,
            TOKEN,
            EMISION,
            EXPIRACION
        );
    }
}
