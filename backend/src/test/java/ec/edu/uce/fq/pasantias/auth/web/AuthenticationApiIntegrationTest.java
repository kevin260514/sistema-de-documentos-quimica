

package ec.edu.uce.fq.pasantias.auth.web;

import ec.edu.uce.fq.pasantias.auth.cookie.RefreshTokenCookieService;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=https://localhost:8443",
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuthenticationApiIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String BASE = "/api/auth";

    private static final String ORIGIN =
        "https://localhost:8443";

    private static final String PASSWORD =
        "Api-integration-password-2026";

    private static final String NEW_PASSWORD =
        "Api-updated-password-2026";
    private static final String JSON_TEMPORAL =
        "{\"passwordTemporal\":\"%s\"}".formatted(NEW_PASSWORD);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FilterChainProxy securityFilterChain;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RefreshTokenRepository tokens;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private MockMvc mvc;

    private TransactionTemplate transaction;

    private UUID usuarioId;

    private String correo;

    // =====================================================
    // TEST SETUP
    // =====================================================

    @BeforeEach
    void prepararPrueba() {

        mvc = MockMvcBuilders
            .webAppContextSetup(context)
            .addFilters(securityFilterChain)
            .build();

        transaction =
            new TransactionTemplate(transactionManager);

        correo = "api-" + UUID.randomUUID()
            + "@example.com";

        usuarioId = transaction.execute(status -> {

            Usuario usuario = new Usuario(
                "0000000096",
                "Usuario",
                "API",
                correo,
                passwordEncoder.encode(PASSWORD),
                clock.instant()
            );

            usuario.asignarRol(Rol.ESTUDIANTE);

            return usuarios.saveAndFlush(usuario)
                .getId();
        });
    }

    // =====================================================
    // TEST CLEANUP
    // =====================================================

    @AfterEach
    void limpiarPrueba() {

        if (usuarioId == null) {
            return;
        }

        transaction.executeWithoutResult(status -> {
            // The shared Testcontainers database is disposable. Remove audit fixtures
            // before deleting the referenced actor; the application never truncates this table.
            jdbcTemplate.execute("TRUNCATE TABLE auditoria");
            jdbcTemplate.update(
                "DELETE FROM refresh_token WHERE usuario_id = ?",
                usuarioId
            );

            usuarios.deleteById(usuarioId);
            usuarios.flush();
        });
    }

    // =====================================================
    // CSRF PROTECTION
    // =====================================================

    @Test
    void debeRechazarLoginSinCsrf() throws Exception {

        mvc.perform(
            post(BASE + "/login")
                .secure(true)
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(PASSWORD))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debeRechazarOrigenNoAutorizado()
            throws Exception {

        CsrfData csrf = obtenerCsrf();

        mvc.perform(
            post(BASE + "/login")
                .secure(true)
                .cookie(csrf.cookie())
                .header(csrf.header(), csrf.token())
                .header(
                    HttpHeaders.ORIGIN,
                    "https://untrusted.example"
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(PASSWORD))
        )
        .andExpect(status().isForbidden());
    }

    // =====================================================
    // LOGIN
    // =====================================================

    @Test
    void debeIniciarSesionCorrectamente()
            throws Exception {

        SessionData sesion = iniciarSesion();

        assertFalse(
            sesion.accessToken().isBlank()
        );

        assertFalse(
            sesion.refreshCookie().getValue().isBlank()
        );

        mvc.perform(
            get(BASE + "/me")
                .secure(true)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + sesion.accessToken()
                )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.usuarioId")
            .value(usuarioId.toString()))
        .andExpect(jsonPath("$.roles[0]")
            .value("ESTUDIANTE"))
        .andExpect(jsonPath("$.debeCambiarPassword")
            .value(true));
    }

    @Test
    void debeRechazarCredencialesIncorrectas()
            throws Exception {

        CsrfData csrf = obtenerCsrf();

        mvc.perform(
            post(BASE + "/login")
                .secure(true)
                .cookie(csrf.cookie())
                .header(csrf.header(), csrf.token())
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    loginBody("Incorrect-password-2026")
                )
        )
        .andExpect(status().isUnauthorized());

        transaction.executeWithoutResult(status -> {

            assertTrue(
                tokens.findByUsuario_Id(usuarioId)
                    .isEmpty()
            );

            assertEquals(
                1,
                usuarios.findById(usuarioId)
                    .orElseThrow()
                    .getIntentosFallidos()
            );
        });
    }

    // =====================================================
    // SESSION REFRESH
    // =====================================================

    @Test
    void debeRotarRefreshToken() throws Exception {

        SessionData inicial = iniciarSesion();

        CsrfData csrf = obtenerCsrf();

        MvcResult resultado = mvc.perform(
            post(BASE + "/refresh")
                .secure(true)
                .cookie(
                    csrf.cookie(),
                    inicial.refreshCookie()
                )
                .header(csrf.header(), csrf.token())
                .header(HttpHeaders.ORIGIN, ORIGIN)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andReturn();

        Cookie renovada = extraerCookie(
            resultado,
            RefreshTokenCookieService.COOKIE_NAME
        );

        assertNotEquals(
            inicial.refreshCookie().getValue(),
            renovada.getValue()
        );
    }

    // =====================================================
    // LOGOUT AND JWT REVOCATION
    // =====================================================

    @Test
    void logoutDebeInvalidarAccessToken()
            throws Exception {

        SessionData sesion = iniciarSesion();

        CsrfData csrf = obtenerCsrf();

        mvc.perform(
            post(BASE + "/logout")
                .secure(true)
                .cookie(
                    csrf.cookie(),
                    sesion.refreshCookie()
                )
                .header(csrf.header(), csrf.token())
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + sesion.accessToken()
                )
        )
        .andExpect(status().isNoContent());

        mvc.perform(
            get(BASE + "/me")
                .secure(true)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + sesion.accessToken()
                )
        )
        .andExpect(status().isUnauthorized());
    }

    // =====================================================
    // PASSWORD CHANGE
    // =====================================================

    @Test
    void cambioPasswordDebeInvalidarSesion()
            throws Exception {

        SessionData sesion = iniciarSesion();

        CsrfData csrf = obtenerCsrf();

        String body = """
            {
                "actual": "%s",
                "nueva": "%s"
            }
            """.formatted(PASSWORD, NEW_PASSWORD);

        mvc.perform(
            post(BASE + "/change-password")
                .secure(true)
                .cookie(
                    csrf.cookie(),
                    sesion.refreshCookie()
                )
                .header(csrf.header(), csrf.token())
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + sesion.accessToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        )
        .andExpect(status().isNoContent());

        mvc.perform(
            get(BASE + "/me")
                .secure(true)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + sesion.accessToken()
                )
        )
        .andExpect(status().isUnauthorized());

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarios
                .findById(usuarioId)
                .orElseThrow();

            assertTrue(
                passwordEncoder.matches(
                    NEW_PASSWORD,
                    usuario.getPasswordHash()
                )
            );

            assertFalse(
                usuario.isDebeCambiarPassword()
            );
        });
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================

    @Test
    void consultarUsuariosRequiereUnaSesion() throws Exception {
        mvc.perform(get("/api/admin/usuarios").secure(true))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/usuarios/{id}", usuarioId).secure(true))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void consultarUsuariosRequiereAdminConContrasenaActualizada() throws Exception {
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        String estudiante = iniciarSesion().accessToken();
        mvc.perform(get("/api/admin/usuarios").secure(true)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + estudiante))
            .andExpect(status().isForbidden());

        jdbcTemplate.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, 'ADMIN')", usuarioId);
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = true WHERE id = ?", usuarioId);
        String temporal = iniciarSesion().accessToken();
        mvc.perform(get("/api/admin/usuarios/{id}", usuarioId).secure(true)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + temporal))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminConsultaCuentasSinExponerDatosDeAutenticacion() throws Exception {
        jdbcTemplate.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, 'ADMIN')", usuarioId);
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        String autorizacion = "Bearer " + iniciarSesion().accessToken();

        mvc.perform(get("/api/admin/usuarios").param("size", "1").secure(true)
                .header(HttpHeaders.AUTHORIZATION, autorizacion))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.pagina").value(0))
            .andExpect(jsonPath("$.usuarios.length()").value(1))
            .andExpect(jsonPath("$.usuarios[0].passwordHash").doesNotExist());

        mvc.perform(get("/api/admin/usuarios/{id}", usuarioId).secure(true)
                .header(HttpHeaders.AUTHORIZATION, autorizacion))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.usuario.id").value(usuarioId.toString()))
            .andExpect(jsonPath("$.usuario.activo").value(true))
            .andExpect(jsonPath("$.usuario.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.usuario.cedula").doesNotExist())
            .andExpect(jsonPath("$.roles[0]").value("ESTUDIANTE"))
            .andExpect(jsonPath("$.roles[1]").value("ADMIN"));

        mvc.perform(get("/api/admin/usuarios/{id}", UUID.randomUUID()).secure(true)
                .header(HttpHeaders.AUTHORIZATION, autorizacion))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/usuarios").param("size", "101").secure(true)
                .header(HttpHeaders.AUTHORIZATION, autorizacion))
            .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/usuarios/{id}", usuarioId).secure(true)
                .header(HttpHeaders.AUTHORIZATION, autorizacion))
            .andExpect(status().isForbidden());
    }

    @Test
    void laEdicionDeCuentasExigeAdminConContrasenaActualizada() throws Exception {
        String datos = datosPersonales(correo);
        mvc.perform(put("/api/admin/usuarios/{id}/datos-personales", usuarioId).secure(true)
                .contentType(MediaType.APPLICATION_JSON).content(datos))
            .andExpect(status().isUnauthorized());

        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        String estudiante = iniciarSesion().accessToken();
        editarDatos(usuarioId, estudiante, datos)
            .andExpect(status().isForbidden());

        jdbcTemplate.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, 'ADMIN')", usuarioId);
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = true WHERE id = ?", usuarioId);
        editarDatos(usuarioId, iniciarSesion().accessToken(), datos)
            .andExpect(status().isForbidden());

        assertEquals("Usuario", usuarios.findById(usuarioId).orElseThrow().getNombres());
    }

    @Test
    void adminEditaDatosPersonalesSinCambiarElRestoDeLaCuenta() throws Exception {
        String token = iniciarAdmin();
        String nuevoCorreo = "Edicion-" + UUID.randomUUID() + "@example.com";
        String datos = datosPersonales(nuevoCorreo);
        Usuario anterior = usuarios.findById(usuarioId).orElseThrow();

        editarDatos(usuarioId, token, datos)
            .andExpect(status().isNoContent())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
        editarDatos(usuarioId, token, datos)
            .andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/usuarios/{id}", usuarioId).secure(true)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.usuario.nombres").value("Nombre editado"))
            .andExpect(jsonPath("$.usuario.apellidos").value("Apellido editado"))
            .andExpect(jsonPath("$.usuario.correo").value(nuevoCorreo.toLowerCase(Locale.ROOT)))
            .andExpect(jsonPath("$.usuario.activo").value(true))
            .andExpect(jsonPath("$.roles[0]").value("ESTUDIANTE"))
            .andExpect(jsonPath("$.roles[1]").value("ADMIN"));

        Usuario editado = usuarios.findById(usuarioId).orElseThrow();
        assertEquals(anterior.getCedula(), editado.getCedula());
        assertEquals(anterior.getPasswordHash(), editado.getPasswordHash());
        assertEquals(anterior.isDebeCambiarPassword(), editado.isDebeCambiarPassword());
    }

    @Test
    void rechazaEdicionesInvalidasOConCorreoDuplicadoSinCambiosParciales() throws Exception {
        String token = iniciarAdmin();
        editarDatos(usuarioId, token, datosPersonales("correo-invalido"))
            .andExpect(status().isBadRequest());
        editarDatos(UUID.randomUUID(), token, datosPersonales(correo))
            .andExpect(status().isNotFound());

        UUID otraCuenta = UUID.randomUUID();
        String otroCorreo = "duplicado-" + otraCuenta + "@example.com";
        jdbcTemplate.update("""
            INSERT INTO usuario (id, cedula, nombres, apellidos, correo, password_hash)
            SELECT ?, '0000000086', nombres, apellidos, ?, password_hash FROM usuario WHERE id = ?
            """, otraCuenta, otroCorreo, usuarioId);
        try {
            editarDatos(usuarioId, token, datosPersonales(otroCorreo.toUpperCase(Locale.ROOT)))
                .andExpect(status().isConflict());

            Usuario persistido = usuarios.findById(usuarioId).orElseThrow();
            assertEquals("Usuario", persistido.getNombres());
            assertEquals("API", persistido.getApellidos());
            assertEquals(correo, persistido.getCorreo());
            getAuditoria(usuarioId, token).andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos.length()").value(2))
                .andExpect(jsonPath("$.eventos[0].accion").value("EDICION_DATOS_PERSONALES"))
                .andExpect(jsonPath("$.eventos[0].motivoRechazo").value("DATOS_DUPLICADOS"))
                .andExpect(jsonPath("$.eventos[1].motivoRechazo").value("DATOS_INVALIDOS"));
        } finally {
            jdbcTemplate.update("DELETE FROM usuario WHERE id = ?", otraCuenta);
        }
    }

    private String iniciarAdmin() throws Exception {
        jdbcTemplate.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, 'ADMIN')", usuarioId);
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        return iniciarSesion().accessToken();
    }

    private ResultActions editarDatos(UUID id, String token, String datos)
            throws Exception {
        return mvc.perform(put("/api/admin/usuarios/{id}/datos-personales", id).secure(true)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON).content(datos));
    }

    private String datosPersonales(String correoEditado) {
        return """
            {
              "nombres": " Nombre editado ",
              "apellidos": "Apellido editado",
              "correo": "%s"
            }
            """.formatted(correoEditado);
    }

    @Test
    void soloAdminConContrasenaActualizadaPuedeDarDeAlta() throws Exception {
        String datos = datosAlta("0000000087", "alta@example.test", "ESTUDIANTE", PASSWORD);
        mvc.perform(post("/api/admin/usuarios").secure(true)
                .contentType(MediaType.APPLICATION_JSON).content(datos))
            .andExpect(status().isUnauthorized());

        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        crearCuenta(iniciarSesion().accessToken(), datos).andExpect(status().isForbidden());
        jdbcTemplate.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, 'ADMIN')", usuarioId);
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = true WHERE id = ?", usuarioId);
        crearCuenta(iniciarSesion().accessToken(), datos).andExpect(status().isForbidden());
        assertFalse(usuarios.existsByCedula("0000000087"));
    }

    @Test
    void adminCreaCuentaActivaConClaveTemporalYRolInicial() throws Exception {
        String admin = iniciarAdmin();
        String correoNuevo = "alta-" + UUID.randomUUID() + "@example.test";
        var resultado = crearCuenta(admin, datosAlta("0000000087", correoNuevo, "SECRETARIO", PASSWORD))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.passwordTemporal").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andReturn();
        UUID nuevoId = UUID.fromString(extraerCampo(resultado.getResponse().getContentAsString(), "id"));

        try {
            assertEquals("/api/admin/usuarios/" + nuevoId,
                resultado.getResponse().getHeader(HttpHeaders.LOCATION));
            Usuario nueva = usuarios.findByIdWithRoles(nuevoId).orElseThrow();
            assertTrue(nueva.isActivo());
            assertTrue(nueva.isDebeCambiarPassword());
            assertTrue(nueva.tieneRol(Rol.SECRETARIO));
            assertNotEquals(PASSWORD, nueva.getPasswordHash());
            assertTrue(passwordEncoder.matches(PASSWORD, nueva.getPasswordHash()));

            String temporal = iniciarSesion(correoNuevo, PASSWORD).accessToken();
            mvc.perform(get(BASE + "/me").secure(true)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + temporal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.debeCambiarPassword").value(true))
                .andExpect(jsonPath("$.roles[0]").value("SECRETARIO"));
            mvc.perform(get("/api/admin/usuarios").secure(true)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + temporal))
                .andExpect(status().isForbidden());
        } finally {
            transaction.executeWithoutResult(status -> {
                jdbcTemplate.update("DELETE FROM refresh_token WHERE usuario_id = ?", nuevoId);
                jdbcTemplate.update("DELETE FROM usuario_rol WHERE usuario_id = ?", nuevoId);
                jdbcTemplate.update("DELETE FROM usuario WHERE id = ?", nuevoId);
            });
        }
    }

    @Test
    void rechazaDuplicadosYAltasInvalidasSinCrearCuentas() throws Exception {
        String admin = iniciarAdmin();
        crearCuenta(admin, datosAlta("0000000096", "cedula-repetida@example.test", "ESTUDIANTE", PASSWORD))
            .andExpect(status().isConflict());
        crearCuenta(admin, datosAlta("0000000087", correo.toUpperCase(Locale.ROOT), "ESTUDIANTE", PASSWORD))
            .andExpect(status().isConflict());
        crearCuenta(admin, datosAlta("0000000087", "alta@example.test", "ADMIN", PASSWORD))
            .andExpect(status().isBadRequest());
        crearCuenta(admin, datosAlta("0000000087", "alta@example.test", "ESTUDIANTE", "corta"))
            .andExpect(status().isBadRequest());
        crearCuenta(admin, datosAlta("123", "alta@example.test", "ESTUDIANTE", PASSWORD))
            .andExpect(status().isBadRequest());
        assertFalse(usuarios.existsByCedula("0000000087"));
        assertFalse(usuarios.existsByCorreoIgnoreCase("cedula-repetida@example.test"));
    }

    private ResultActions crearCuenta(String token, String datos) throws Exception {
        return mvc.perform(post("/api/admin/usuarios").secure(true)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON).content(datos));
    }

    private String datosAlta(String cedula, String correoNuevo, String rol, String temporal) {
        return """
            {
              "cedula": "%s",
              "nombres": "Persona",
              "apellidos": "De prueba",
              "correo": "%s",
              "rol": "%s",
              "passwordTemporal": "%s"
            }
            """.formatted(cedula, correoNuevo, rol, temporal);
    }

    @Test
    void protegeLaGestionOperativaYLasCuentasAdministradoras() throws Exception {
        mvc.perform(put("/api/admin/usuarios/{id}/estado", usuarioId).secure(true)
                .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
            .andExpect(status().isUnauthorized());

        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        String estudiante = iniciarSesion().accessToken();
        gestionarCuenta(usuarioId, "roles", estudiante, "{\"roles\":[\"SECRETARIO\"]}")
            .andExpect(status().isForbidden());

        String admin = iniciarAdmin();
        gestionarCuenta(usuarioId, "estado", admin, "{\"activo\":false}")
            .andExpect(status().isForbidden());
        gestionarCuenta(usuarioId, "roles", admin, "{\"roles\":[\"ESTUDIANTE\"]}")
            .andExpect(status().isForbidden());
        gestionarCuenta(UUID.randomUUID(), "estado", admin, "{\"activo\":true}")
            .andExpect(status().isNotFound());
        gestionarCuenta(usuarioId, "roles", admin, "{\"roles\":[\"ADMIN\"]}")
            .andExpect(status().isBadRequest());
        gestionarCuenta(usuarioId, "roles", admin, "{\"roles\":[]}")
            .andExpect(status().isBadRequest());
        gestionarCuenta(usuarioId, "estado", admin, "{}")
            .andExpect(status().isBadRequest());
        assertTrue(usuarios.findByIdWithRoles(usuarioId).orElseThrow().tieneRol(Rol.ADMIN));
    }

    @Test
    void restaurarRolesOReactivarNoRehabilitaSesionesAnteriores() throws Exception {
        String admin = iniciarAdmin();
        String correoNuevo = "operativa-" + UUID.randomUUID() + "@example.test";
        var alta = crearCuenta(admin, datosAlta("0000000087", correoNuevo, "ESTUDIANTE", PASSWORD))
            .andExpect(status().isCreated()).andReturn();
        UUID id = UUID.fromString(extraerCampo(alta.getResponse().getContentAsString(), "id"));
        try {
            jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", id);
            SessionData inicial = iniciarSesion(correoNuevo, PASSWORD);

            gestionarCuenta(id, "roles", admin, "{\"roles\":[\"ESTUDIANTE\"]}")
                .andExpect(status().isNoContent());
            gestionarCuenta(id, "estado", admin, "{\"activo\":true}")
                .andExpect(status().isNoContent());
            consultarSesion(inicial).andExpect(status().isOk());

            gestionarCuenta(id, "roles", admin, "{\"roles\":[\"SECRETARIO\",\"SUBDECANO\"]}")
                .andExpect(status().isNoContent());
            consultarSesion(inicial).andExpect(status().isUnauthorized());
            SessionData secretario = iniciarSesion(correoNuevo, PASSWORD);
            consultarSesion(secretario)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(2));
            gestionarCuenta(id, "roles", admin, "{\"roles\":[\"ESTUDIANTE\"]}")
                .andExpect(status().isNoContent());
            consultarSesion(inicial).andExpect(status().isUnauthorized());
            renovarSesionRevocada(inicial);

            SessionData restaurada = iniciarSesion(correoNuevo, PASSWORD);
            gestionarCuenta(id, "estado", admin, "{\"activo\":false}")
                .andExpect(status().isNoContent());
            consultarSesion(restaurada).andExpect(status().isUnauthorized());
            gestionarCuenta(id, "estado", admin, "{\"activo\":true}")
                .andExpect(status().isNoContent());
            consultarSesion(restaurada).andExpect(status().isUnauthorized());
            renovarSesionRevocada(restaurada);

            consultarSesion(iniciarSesion(correoNuevo, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ESTUDIANTE"));
        } finally {
            transaction.executeWithoutResult(status -> {
                jdbcTemplate.update("DELETE FROM refresh_token WHERE usuario_id = ?", id);
                jdbcTemplate.update("DELETE FROM usuario_rol WHERE usuario_id = ?", id);
                jdbcTemplate.update("DELETE FROM usuario WHERE id = ?", id);
            });
        }
    }

    @Test
    void restablecerContrasenaRevocaSesionYExigeCambiarLaClave() throws Exception {
        String admin = iniciarAdmin();
        String correoNuevo = "reset-" + UUID.randomUUID() + "@example.test";
        UUID id = crearOperativa(admin, correoNuevo);
        try {
            jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", id);
            SessionData anterior = iniciarSesion(correoNuevo, PASSWORD);

            gestionarCuenta(id, "contrasena-temporal", anterior.accessToken(),
                JSON_TEMPORAL).andExpect(status().isForbidden());
            gestionarCuenta(usuarioId, "contrasena-temporal", admin,
                JSON_TEMPORAL).andExpect(status().isForbidden());
            gestionarCuenta(id, "contrasena-temporal", admin,
                "{\"passwordTemporal\":\"corta\"}").andExpect(status().isBadRequest());
            gestionarCuenta(id, "contrasena-temporal", admin,
                "{\"passwordTemporal\":\"%s\"}".formatted(PASSWORD)).andExpect(status().isBadRequest());
            consultarSesion(anterior).andExpect(status().isOk());

            gestionarCuenta(id, "contrasena-temporal", admin, JSON_TEMPORAL)
                .andExpect(status().isNoContent());
            consultarSesion(anterior).andExpect(status().isUnauthorized());
            renovarSesionRevocada(anterior);

            SessionData nueva = iniciarSesion(correoNuevo, NEW_PASSWORD);
            consultarSesion(nueva).andExpect(status().isOk())
                .andExpect(jsonPath("$.debeCambiarPassword").value(true));
            getAuditoria(id, admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos.length()").value(4))
                .andExpect(jsonPath("$.eventos[0].accion").value("CONTRASENA_RESTABLECIDA"))
                .andExpect(jsonPath("$.eventos[0].actorId").value(usuarioId.toString()))
                .andExpect(jsonPath("$.eventos[0].rolEfectivo").value("ADMIN"))
                .andExpect(jsonPath("$.eventos[0].detalle").doesNotExist());
        } finally {
            eliminarOperativa(id);
        }
    }

    @Test
    void auditoriaRegistraCambiosEfectivosYEsInmutable() throws Exception {
        String admin = iniciarAdmin();
        String correoNuevo = "auditoria-" + UUID.randomUUID() + "@example.test";
        UUID id = crearOperativa(admin, correoNuevo);
        try {
            mvc.perform(get("/api/admin/usuarios/{id}/auditoria", id).secure(true))
                .andExpect(status().isUnauthorized());
            getAuditoria(id, iniciarSesion(correoNuevo, PASSWORD).accessToken())
                .andExpect(status().isForbidden());

            editarDatos(id, admin, datosPersonales(correoNuevo)).andExpect(status().isNoContent());
            editarDatos(id, admin, datosPersonales(correoNuevo)).andExpect(status().isNoContent());
            gestionarCuenta(id, "roles", admin, "{\"roles\":[\"SECRETARIO\"]}")
                .andExpect(status().isNoContent());
            gestionarCuenta(id, "estado", admin, "{\"activo\":false}").andExpect(status().isNoContent());
            gestionarCuenta(id, "estado", admin, "{\"activo\":false}").andExpect(status().isNoContent());
            gestionarCuenta(id, "estado", admin, "{\"activo\":true}").andExpect(status().isNoContent());

            getAuditoria(id, admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos.length()").value(5))
                .andExpect(jsonPath("$.eventos[0].accion").value("CUENTA_REACTIVADA"))
                .andExpect(jsonPath("$.eventos[1].accion").value("CUENTA_DESACTIVADA"))
                .andExpect(jsonPath("$.eventos[2].accion").value("ROLES_MODIFICADOS"))
                .andExpect(jsonPath("$.eventos[3].accion").value("DATOS_PERSONALES_EDITADOS"))
                .andExpect(jsonPath("$.eventos[4].accion").value("CUENTA_CREADA"));

            mvc.perform(get("/api/admin/usuarios/{id}/auditoria", id).secure(true)
                    .param("page", "1").param("size", "2")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.haySiguiente").value(true))
                .andExpect(jsonPath("$.eventos[0].accion").value("ROLES_MODIFICADOS"));

            assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("UPDATE auditoria SET detalle = 'alterado' WHERE entidad_id = ?", id));
            assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("DELETE FROM auditoria WHERE entidad_id = ?", id));
        } finally {
            eliminarOperativa(id);
        }
    }

    @Test
    void historialGlobalRegistraRechazosDeAdminSinGuardarDatosDelFormulario() throws Exception {
        String ruta = "/api/admin/auditoria/usuarios/rechazos";
        String marca = "password-ficticia-para-verificar-redaccion";
        mvc.perform(get(ruta).secure(true)).andExpect(status().isUnauthorized());
        jdbcTemplate.update("UPDATE usuario SET debe_cambiar_password = false WHERE id = ?", usuarioId);
        String estudiante = iniciarSesion().accessToken();
        crearCuenta(estudiante, datosAlta("123", "rechazo@example.test", "ESTUDIANTE", marca))
            .andExpect(status().isForbidden());
        mvc.perform(get(ruta).secure(true)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + estudiante))
            .andExpect(status().isForbidden());

        String admin = iniciarAdmin();
        crearCuenta(admin, datosAlta("123", "rechazo@example.test", "ESTUDIANTE", marca))
            .andExpect(status().isBadRequest());
        gestionarCuenta(usuarioId, "estado", admin, "{\"activo\":false}")
            .andExpect(status().isForbidden());
        UUID inexistente = UUID.randomUUID();
        gestionarCuenta(inexistente, "estado", admin, "{\"activo\":true}")
            .andExpect(status().isNotFound());

        MvcResult historial = mvc.perform(get(ruta).secure(true)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.eventos.length()").value(3))
            .andExpect(jsonPath("$.eventos[0].motivoRechazo").value("CUENTA_NO_ENCONTRADA"))
            .andExpect(jsonPath("$.eventos[0].usuarioId").value(inexistente.toString()))
            .andExpect(jsonPath("$.eventos[1].motivoRechazo").value("CUENTA_PROTEGIDA"))
            .andExpect(jsonPath("$.eventos[2].accion").value("ALTA_CUENTA"))
            .andExpect(jsonPath("$.eventos[2].actorId").value(usuarioId.toString()))
            .andExpect(jsonPath("$.eventos[2].motivoRechazo").value("DATOS_INVALIDOS"))
            .andExpect(jsonPath("$.eventos[2].usuarioId").isEmpty())
            .andReturn();
        String json = historial.getResponse().getContentAsString();
        assertFalse(json.contains(marca));
        assertFalse(json.contains("rechazo@example.test"));
        assertFalse(usuarios.existsByCorreoIgnoreCase("rechazo@example.test"));
    }

    private UUID crearOperativa(String admin, String correoNuevo) throws Exception {
        var resultado = crearCuenta(admin, datosAlta("0000000087", correoNuevo, "ESTUDIANTE", PASSWORD))
            .andExpect(status().isCreated()).andReturn();
        return UUID.fromString(extraerCampo(resultado.getResponse().getContentAsString(), "id"));
    }

    private void eliminarOperativa(UUID id) {
        transaction.executeWithoutResult(status -> {
            jdbcTemplate.update("DELETE FROM refresh_token WHERE usuario_id = ?", id);
            jdbcTemplate.update("DELETE FROM usuario_rol WHERE usuario_id = ?", id);
            jdbcTemplate.update("DELETE FROM usuario WHERE id = ?", id);
        });
    }

    private ResultActions getAuditoria(UUID id, String token) throws Exception {
        return mvc.perform(get("/api/admin/usuarios/{id}/auditoria", id).secure(true)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions gestionarCuenta(UUID id, String operacion, String token, String datos)
            throws Exception {
        return mvc.perform(put("/api/admin/usuarios/{id}/{operacion}", id, operacion).secure(true)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON).content(datos));
    }

    private ResultActions consultarSesion(SessionData sesion) throws Exception {
        return mvc.perform(get(BASE + "/me").secure(true)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + sesion.accessToken()));
    }

    private void renovarSesionRevocada(SessionData sesion) throws Exception {
        CsrfData csrf = obtenerCsrf();
        mvc.perform(post(BASE + "/refresh").secure(true).cookie(csrf.cookie(), sesion.refreshCookie())
                .header(csrf.header(), csrf.token()).header(HttpHeaders.ORIGIN, ORIGIN))
            .andExpect(status().isUnauthorized());
    }

    private SessionData iniciarSesion() throws Exception {
        return iniciarSesion(correo, PASSWORD);
    }

    private SessionData iniciarSesion(String correoCuenta, String password) throws Exception {
        CsrfData csrf = obtenerCsrf();

        MvcResult resultado = mvc.perform(
            post(BASE + "/login")
                .secure(true)
                .cookie(csrf.cookie())
                .header(csrf.header(), csrf.token())
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(correoCuenta, password))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andReturn();

        String jwt = extraerCampo(
            resultado.getResponse().getContentAsString(),
            "accessToken"
        );

        Cookie refresh = extraerCookie(
            resultado,
            RefreshTokenCookieService.COOKIE_NAME
        );

        return new SessionData(jwt, refresh);
    }

    private CsrfData obtenerCsrf() throws Exception {

        MvcResult resultado = mvc.perform(
            get(BASE + "/csrf")
                .secure(true)
        )
        .andExpect(status().isOk())
        .andReturn();

        String body =
            resultado.getResponse().getContentAsString();

        return new CsrfData(
            extraerCampo(body, "headerName"),
            extraerCampo(body, "token"),
            extraerCookie(
                resultado,
                "__Secure-auth_csrf"
            )
        );
    }

    private String loginBody(String password) {
        return loginBody(correo, password);
    }

    private String loginBody(String correoCuenta, String password) {
        return """
            {
                "correo": "%s",
                "password": "%s"
            }
            """.formatted(correoCuenta, password);
    }

    // =====================================================
    // COOKIE SECURITY VALIDATION
    // =====================================================

    private Cookie extraerCookie(
        MvcResult resultado,
        String nombre
    ) {

        Cookie cookie = resultado.getResponse()
            .getCookie(nombre);

        assertNotNull(
            cookie,
            "Missing expected cookie: " + nombre
        );

        assertNotNull(
            cookie.getValue(),
            "Cookie value must not be null"
        );

        assertFalse(
            cookie.getValue().isBlank(),
            "Cookie value must not be empty"
        );

        assertTrue(
            cookie.getSecure(),
            "Cookie must be Secure: " + nombre
        );

        assertTrue(
            cookie.isHttpOnly(),
            "Cookie must be HttpOnly: " + nombre
        );

        assertEquals(
            BASE,
            cookie.getPath(),
            "Invalid cookie path: " + nombre
        );

        assertEquals(
            "Strict",
            cookie.getAttribute("SameSite"),
            "Cookie must use SameSite=Strict: " + nombre
        );

        return cookie;
    }

    // =====================================================
    // JSON RESPONSE EXTRACTION
    // =====================================================

    private String extraerCampo(
        String json,
        String campo
    ) {

        Pattern pattern = Pattern.compile(
            "\"" + Pattern.quote(campo)
                + "\"\\s*:\\s*\"([^\"]+)\""
        );

        var matcher = pattern.matcher(json);

        assertTrue(
            matcher.find(),
            "Missing expected response field: " + campo
        );

        return matcher.group(1);
    }

    // =====================================================
    // INTERNAL TEST MODELS
    // =====================================================

    private record CsrfData(
        String header,
        String token,
        Cookie cookie
    ) {}

    private record SessionData(
        String accessToken,
        Cookie refreshCookie
    ) {}
}
