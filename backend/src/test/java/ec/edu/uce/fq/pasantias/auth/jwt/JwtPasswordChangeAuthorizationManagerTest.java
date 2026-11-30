

package ec.edu.uce.fq.pasantias.auth.jwt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtPasswordChangeAuthorizationManagerTest {

    private JwtPasswordChangeAuthorizationManager manager;

    private RequestAuthorizationContext context;

    private Map<String, Object> claims;

    @BeforeEach
    void setUp() {

        manager =
            new JwtPasswordChangeAuthorizationManager();

        context = mock(
            RequestAuthorizationContext.class
        );

        claims = new HashMap<>();

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );
    }

    @Test
    void debePermitirJwtAutenticadoSinCambioObligatorio() {

        assertGranted(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void debeDenegarJwtConCambioObligatorio() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void debeDenegarJwtNoAutenticado() {

        assertDenied(
            () -> crearAuthentication(false)
        );
    }

    @Test
    void debeDenegarJwtNoAutenticadoConCambioObligatorio() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertDenied(
            () -> crearAuthentication(false)
        );
    }

    @Test
    void debeDenegarSupplierNulo() {

        assertDenied(null);
    }

    @Test
    void debeDenegarAutenticacionNula() {

        assertDenied(() -> null);
    }

    @Test
    void debeDenegarAutenticacionAnonima() {

        Authentication authentication =
            new AnonymousAuthenticationToken(
                "test-key",
                "anonymousUser",
                List.of(
                    new SimpleGrantedAuthority(
                        "ROLE_ANONYMOUS"
                    )
                )
            );

        assertDenied(() -> authentication);
    }

    @Test
    void debeDenegarAutenticacionNoJwt() {

        Authentication authentication =
            new UsernamePasswordAuthenticationToken(
                "test-user",
                null,
                List.of(
                    new SimpleGrantedAuthority(
                        "ROLE_ADMIN"
                    )
                )
            );

        assertTrue(
            authentication.isAuthenticated()
        );

        assertDenied(() -> authentication);
    }

    @Test
    void debeDenegarAutenticacionNoJwtSinAutenticar() {

        Authentication authentication =
            new UsernamePasswordAuthenticationToken(
                "test-user",
                null
            );

        assertDenied(() -> authentication);
    }

    @Test
    void debeDenegarIndicadorPasswordAusente() {

        claims.remove(
            JwtClaims.PASSWORD_CHANGE_REQUIRED
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void debeDenegarIndicadorPasswordNulo() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            null
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "true",
        "false",
        "TRUE",
        "FALSE",
        "0",
        "1",
        "",
        " "
    })
    void debeDenegarIndicadorPasswordComoString(
        String value
    ) {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        -1,
        0,
        1,
        100
    })
    void debeDenegarIndicadorPasswordNumerico(
        int value
    ) {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void debeDenegarIndicadorPasswordComoColeccion() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            List.of(false)
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void debeDenegarIndicadorPasswordComoMapa() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            Map.of("required", false)
        );

        assertDenied(
            () -> crearAuthentication(true)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ROLE_ESTUDIANTE",
        "ROLE_SECRETARIO",
        "ROLE_SUBDECANO",
        "ROLE_ADMIN"
    })
    void debeDenegarCambioObligatorioIndependientementeDelRol(
        String authority
    ) {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        JwtAuthenticationToken authentication =
            new JwtAuthenticationToken(
                crearJwt(),
                List.of(
                    new SimpleGrantedAuthority(
                        authority
                    )
                )
            );

        assertDenied(() -> authentication);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ROLE_ESTUDIANTE",
        "ROLE_SECRETARIO",
        "ROLE_SUBDECANO",
        "ROLE_ADMIN"
    })
    void debePermitirSinCambioObligatorioIndependientementeDelRol(
        String authority
    ) {

        JwtAuthenticationToken authentication =
            new JwtAuthenticationToken(
                crearJwt(),
                List.of(
                    new SimpleGrantedAuthority(
                        authority
                    )
                )
            );

        assertGranted(() -> authentication);
    }

    @Test
    void debeConsultarSupplierUnaSolaVez() {

        @SuppressWarnings("unchecked")
        Supplier<Authentication> supplier =
            mock(Supplier.class);

        JwtAuthenticationToken authentication =
            crearAuthentication(true);

        when(supplier.get())
            .thenReturn(authentication);

        assertGranted(supplier);

        verify(supplier, times(1)).get();

        verifyNoMoreInteractions(supplier);
    }

    @Test
    void noDebeModificarClaimsOriginales() {

        Map<String, Object> original =
            new HashMap<>(claims);

        assertGranted(
            () -> crearAuthentication(true)
        );

        assertEquals(
            original,
            claims
        );
    }

    @Test
    void debeEvaluarCadaSolicitudIndependientemente() {

        assertGranted(
            () -> crearAuthentication(true)
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertDenied(
            () -> crearAuthentication(true)
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );

        assertGranted(
            () -> crearAuthentication(true)
        );
    }

    @Test
    void noDebeConsultarTokenSiNoEstaAutenticado() {

        JwtAuthenticationToken authentication =
            mock(JwtAuthenticationToken.class);

        when(authentication.isAuthenticated())
            .thenReturn(false);

        assertDenied(() -> authentication);

        verify(authentication, never()).getToken();
    }

    private Jwt crearJwt() {

        Jwt jwt = mock(Jwt.class);

        when(jwt.getClaims())
            .thenReturn(claims);

        when(jwt.getSubject())
            .thenReturn(
                "550e8400-e29b-41d4-a716-446655440000"
            );

        return jwt;
    }

    private JwtAuthenticationToken crearAuthentication(
        boolean authenticated
    ) {

        JwtAuthenticationToken authentication =
            new JwtAuthenticationToken(
                crearJwt(),
                List.of(
                    new SimpleGrantedAuthority(
                        "ROLE_ESTUDIANTE"
                    )
                )
            );

        authentication.setAuthenticated(
            authenticated
        );

        return authentication;
    }

    private void assertGranted(
        Supplier<? extends Authentication> supplier
    ) {

        AuthorizationDecision decision =
            manager.authorize(
                supplier,
                context
            );

        assertNotNull(decision);

        assertTrue(
            decision.isGranted()
        );
    }

    private void assertDenied(
        Supplier<? extends Authentication> supplier
    ) {

        AuthorizationDecision decision =
            manager.authorize(
                supplier,
                context
            );

        assertNotNull(decision);

        assertFalse(
            decision.isGranted()
        );
    }
}
