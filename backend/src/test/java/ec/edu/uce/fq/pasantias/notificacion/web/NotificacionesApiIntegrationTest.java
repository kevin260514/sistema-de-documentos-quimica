package ec.edu.uce.fq.pasantias.notificacion.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.web.SesionApiDePrueba;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Contrato HTTP de SPEC-017: cada usuario ve y marca solo sus avisos. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class NotificacionesApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String AVISOS = "/api/notificaciones";

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private String token;
    private UUID propio;
    private UUID ajeno;

    @BeforeEach
    void prepararAvisos() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        UUID estudiante = escenario.nuevoEstudiante();
        UUID otro = escenario.nuevoEstudiante();
        propio = avisoPara(estudiante, "Solicitud aprobada");
        avisoPara(estudiante, "Evidencias aprobadas");
        ajeno = avisoPara(otro, "Solicitud observada");
        token = SesionApiDePrueba.iniciar(mvc, escenario.correo(estudiante), EscenarioDeTramites.PASSWORD);
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void soloMuestraLosAvisosPropios() throws Exception {
        mvc.perform(get(AVISOS).secure(true)).andExpect(status().isUnauthorized());
        conSesion(get(AVISOS))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.notificaciones.length()").value(2))
            .andExpect(jsonPath("$.noLeidas").value(2))
            .andExpect(jsonPath("$.notificaciones[0].rol").value("ESTUDIANTE"));
    }

    @Test
    void marcarComoLeidoBajaElContadorYNoTocaAvisosAjenos() throws Exception {
        conSesion(post(AVISOS + "/{id}/lectura", ajeno)).andExpect(status().isNotFound());
        conSesion(post(AVISOS + "/{id}/lectura", propio)).andExpect(status().isNoContent());
        conSesion(get(AVISOS)).andExpect(jsonPath("$.noLeidas").value(1));

        conSesion(post(AVISOS + "/lectura")).andExpect(status().isNoContent());
        conSesion(get(AVISOS)).andExpect(jsonPath("$.noLeidas").value(0));
    }

    private UUID avisoPara(UUID usuario, String asunto) {
        return jdbc.queryForObject("""
            insert into notificacion (id, usuario_id, asunto, mensaje, rol_destinatario)
            values (gen_random_uuid(), ?, ?, 'Mensaje de prueba', 'ESTUDIANTE')
            returning id
            """, UUID.class, usuario, asunto);
    }

    private ResultActions conSesion(MockHttpServletRequestBuilder solicitud) throws Exception {
        return mvc.perform(solicitud.secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }
}
