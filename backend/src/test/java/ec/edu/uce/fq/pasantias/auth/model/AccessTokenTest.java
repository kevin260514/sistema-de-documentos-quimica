
package ec.edu.uce.fq.pasantias.auth.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class AccessTokenTest {

    private static final String TOKEN =
        "header.payload.signature";

    private static final Instant ISSUED_AT =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final Instant EXPIRES_AT =
        ISSUED_AT.plusSeconds(900);

    @Test
    void debeCrearAccessTokenValido() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT,
            "Bearer"
        );

        assertAll(
            () -> assertEquals(
                TOKEN,
                token.tokenValue()
            ),
            () -> assertEquals(
                ISSUED_AT,
                token.issuedAt()
            ),
            () -> assertEquals(
                EXPIRES_AT,
                token.expiresAt()
            ),
            () -> assertEquals(
                "Bearer",
                token.tokenType()
            )
        );
    }

    @Test
    void debeAsignarBearerPorDefecto() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertEquals(
            "Bearer",
            token.tokenType()
        );
    }

    @Test
    void debeRechazarTokenNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new AccessToken(
                null,
                ISSUED_AT,
                EXPIRES_AT
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "   ",
        "\t",
        "\n"
    })
    void debeRechazarTokenVacio(String tokenValue) {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AccessToken(
                tokenValue,
                ISSUED_AT,
                EXPIRES_AT
            )
        );
    }

    @Test
    void debeRechazarFechaEmisionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new AccessToken(
                TOKEN,
                null,
                EXPIRES_AT
            )
        );
    }

    @Test
    void debeRechazarFechaExpiracionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                null
            )
        );
    }

    @Test
    void debeRechazarTipoTokenNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                EXPIRES_AT,
                null
            )
        );
    }

    @Test
    void debeRechazarExpiracionAnteriorALaEmision() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                ISSUED_AT.minusSeconds(1)
            )
        );
    }

    @Test
    void debeRechazarExpiracionIgualALaEmision() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                ISSUED_AT
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "bearer",
        "BEARER",
        "Basic",
        "Refresh",
        "JWT",
        " Bearer",
        "Bearer "
    })
    void debeRechazarTiposDeTokenIncompatibles(
        String tokenType
    ) {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                EXPIRES_AT,
                tokenType
            )
        );
    }

    @Test
    void debeConservarDuracionDelToken() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertEquals(
            Duration.ofMinutes(15),
            Duration.between(
                token.issuedAt(),
                token.expiresAt()
            )
        );
    }

    @Test
    void debeAceptarExpiracionPosteriorALaEmision() {

        assertDoesNotThrow(
            () -> new AccessToken(
                TOKEN,
                ISSUED_AT,
                ISSUED_AT.plusSeconds(1)
            )
        );
    }

    @Test
    void debeConservarValorOriginalDelToken() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertEquals(
            TOKEN,
            token.tokenValue()
        );
    }

    @Test
    void noDebeExponerTokenEnToString() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertEquals(
            "AccessToken[REDACTED]",
            token.toString()
        );

        assertFalse(
            token.toString().contains(TOKEN)
        );
    }

    @Test
    void noDebeExponerFechasEnToString() {

        AccessToken token = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertFalse(
            token.toString()
                .contains(ISSUED_AT.toString())
        );

        assertFalse(
            token.toString()
                .contains(EXPIRES_AT.toString())
        );
    }

    @Test
    void debeMantenerIgualdadPorValor() {

        AccessToken first = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        AccessToken second = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        assertEquals(first, second);

        assertEquals(
            first.hashCode(),
            second.hashCode()
        );
    }

    @Test
    void debeDistinguirTokensDiferentes() {

        AccessToken first = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        AccessToken second = new AccessToken(
            "different.payload.signature",
            ISSUED_AT,
            EXPIRES_AT
        );

        assertNotEquals(first, second);
    }

    @Test
    void debeDistinguirFechasDeExpiracionDiferentes() {

        AccessToken first = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT
        );

        AccessToken second = new AccessToken(
            TOKEN,
            ISSUED_AT,
            EXPIRES_AT.plusSeconds(1)
        );

        assertNotEquals(first, second);
    }

    @Test
    void debeConservarConstanteBearer() {

        assertEquals(
            "Bearer",
            AccessToken.TOKEN_TYPE
        );
    }
}
