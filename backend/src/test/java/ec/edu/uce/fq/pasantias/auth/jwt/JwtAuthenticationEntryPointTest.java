
package ec.edu.uce.fq.pasantias.auth.jwt;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import static org.junit.jupiter.api.Assertions.*;

class JwtAuthenticationEntryPointTest {

    private JwtAuthenticationEntryPoint entryPoint;

    private MockHttpServletRequest request;

    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {

        entryPoint = new JwtAuthenticationEntryPoint();

        request = new MockHttpServletRequest();

        response = new MockHttpServletResponse();
    }

    @Test
    void debeResponder401CuandoNoExisteAutenticacion() {

        entryPoint.commence(
            request,
            response,
            new InsufficientAuthenticationException(
                "Authentication required"
            )
        );

        assertEquals(
            HttpServletResponse.SC_UNAUTHORIZED,
            response.getStatus()
        );

        assertEquals(
            "Bearer",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @Test
    void debeResponder401CuandoTokenEsInvalido() {

        entryPoint.commence(
            request,
            response,
            new InvalidBearerTokenException(
                "Internal JWT validation failure"
            )
        );

        assertEquals(
            HttpServletResponse.SC_UNAUTHORIZED,
            response.getStatus()
        );

        assertEquals(
            "Bearer error=\"invalid_token\"",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @Test
    void debeResponder400CuandoSolicitudEsInvalida() {

        OAuth2Error error = new OAuth2Error(
            "invalid_request",
            "Internal request processing failure",
            null
        );

        entryPoint.commence(
            request,
            response,
            new OAuth2AuthenticationException(error)
        );

        assertEquals(
            HttpServletResponse.SC_BAD_REQUEST,
            response.getStatus()
        );

        assertEquals(
            "Bearer error=\"invalid_request\"",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @Test
    void debeResponder401AnteCredencialesInvalidas() {

        entryPoint.commence(
            request,
            response,
            new BadCredentialsException(
                "Internal credential validation failure"
            )
        );

        assertEquals(
            HttpServletResponse.SC_UNAUTHORIZED,
            response.getStatus()
        );

        assertEquals(
            "Bearer",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "invalid_token",
        "invalid_grant",
        "invalid_client",
        "server_error",
        "unknown_error",
        "insufficient_scope"
    })
    void debeNormalizarCodigosOAuthNoPermitidos(
        String errorCode
    ) {

        OAuth2Error error = new OAuth2Error(
            errorCode,
            "Internal authentication detail",
            null
        );

        entryPoint.commence(
            request,
            response,
            new OAuth2AuthenticationException(error)
        );

        assertEquals(
            HttpServletResponse.SC_UNAUTHORIZED,
            response.getStatus()
        );

        assertEquals(
            "Bearer error=\"invalid_token\"",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Invalid JWT signature",
        "Unexpected signing algorithm",
        "Malformed JWT payload",
        "Invalid issuer",
        "Invalid audience",
        "Token expired",
        "Missing required claim",
        "Internal decoder exception",
        "confidential.test.token",
        "sensitive-test-secret"
    })
    void noDebeExponerDetallesInternos(
        String internalMessage
    ) throws Exception {

        entryPoint.commence(
            request,
            response,
            new InvalidBearerTokenException(
                internalMessage
            )
        );

        assertEquals(
            HttpServletResponse.SC_UNAUTHORIZED,
            response.getStatus()
        );

        assertEquals(
            "Bearer error=\"invalid_token\"",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );

        assertFalse(
            response.getContentAsString()
                .contains(internalMessage)
        );

        for (String headerName :
                response.getHeaderNames()) {

            for (String headerValue :
                    response.getHeaders(headerName)) {

                assertFalse(
                    headerValue.contains(
                        internalMessage
                    )
                );
            }
        }
    }

    @Test
    void noDebeExponerDescripcionOAuth() {

        OAuth2Error error = new OAuth2Error(
            "invalid_token",
            "Confidential error description",
            null
        );

        entryPoint.commence(
            request,
            response,
            new OAuth2AuthenticationException(error)
        );

        String challenge = response.getHeader(
            HttpHeaders.WWW_AUTHENTICATE
        );

        assertNotNull(challenge);

        assertFalse(
            challenge.contains("error_description")
        );

        assertFalse(
            challenge.contains(
                "Confidential error description"
            )
        );
    }

    @Test
    void noDebeExponerUriInternaDeError() {

        OAuth2Error error = new OAuth2Error(
            "invalid_token",
            "Internal error",
            "https://internal.example.com/security/error"
        );

        entryPoint.commence(
            request,
            response,
            new OAuth2AuthenticationException(error)
        );

        String challenge = response.getHeader(
            HttpHeaders.WWW_AUTHENTICATE
        );

        assertNotNull(challenge);

        assertFalse(
            challenge.contains("error_uri")
        );

        assertFalse(
            challenge.contains(
                "internal.example.com"
            )
        );
    }

    @Test
    void debeImpedirAlmacenamientoEnCache() {

        entryPoint.commence(
            request,
            response,
            new InvalidBearerTokenException(
                "Invalid token"
            )
        );

        assertEquals(
            "no-store",
            response.getHeader(
                HttpHeaders.CACHE_CONTROL
            )
        );

        assertEquals(
            "no-cache",
            response.getHeader(
                HttpHeaders.PRAGMA
            )
        );
    }

    @Test
    void debeMantenerCuerpoDeRespuestaVacio() throws Exception {

        entryPoint.commence(
            request,
            response,
            new InvalidBearerTokenException(
                "Internal error"
            )
        );

        assertEquals(
            "",
            response.getContentAsString()
        );
    }

    @Test
    void noDebeCrearSesionHttp() {

        entryPoint.commence(
            request,
            response,
            new InsufficientAuthenticationException(
                "Authentication required"
            )
        );

        assertNull(
            request.getSession(false)
        );

        assertNull(
            response.getCookie("JSESSIONID")
        );
    }

    @Test
    void debeReemplazarEncabezadoDeAutenticacionPrevio() {

        response.setHeader(
            HttpHeaders.WWW_AUTHENTICATE,
            "Bearer error_description=\"Internal error\""
        );

        entryPoint.commence(
            request,
            response,
            new InvalidBearerTokenException(
                "Invalid token"
            )
        );

        assertEquals(
            "Bearer error=\"invalid_token\"",
            response.getHeader(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );

        assertEquals(
            1,
            response.getHeaders(
                HttpHeaders.WWW_AUTHENTICATE
            ).size()
        );
    }
}
