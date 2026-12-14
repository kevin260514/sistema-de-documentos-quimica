package ec.edu.uce.fq.pasantias.pasantia.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Contrato HTTP de /api/pasantias/mias: autenticación, rol y respuestas de la API. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MisTramitesApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String MIS_TRAMITES = "/api/pasantias/mias";

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID cuenta;

    @BeforeEach
    void prepararEstudianteConPeriodoActivo() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void sinSesionRespondeNoAutorizado() throws Exception {
        mvc.perform(get(MIS_TRAMITES).secure(true)).andExpect(status().isUnauthorized());
        mvc.perform(post(MIS_TRAMITES).secure(true)).andExpect(status().isUnauthorized());
    }

    @Test
    void otroRolNoAccedeALosTramitesDeEstudiante() throws Exception {
        jdbc.update("update usuario_rol set rol = 'SECRETARIO' where usuario_id = ?", cuenta);
        String token = iniciarSesion();

        mvc.perform(get(MIS_TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isForbidden());
        mvc.perform(post(MIS_TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isForbidden());
    }

    @Test
    void conCambioDeContrasenaPendienteNoAccede() throws Exception {
        jdbc.update("update usuario set debe_cambiar_password = true where id = ?", cuenta);
        String token = iniciarSesion();

        mvc.perform(post(MIS_TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isForbidden());
    }

    @Test
    void creaUnBorradorVisibleYRechazaUnSegundoTramiteActivo() throws Exception {
        String token = iniciarSesion();

        String creado = mvc.perform(post(MIS_TRAMITES).secure(true)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(jsonPath("$.id").isNotEmpty())
            .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(creado, "$.id");

        mvc.perform(get(MIS_TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramites.length()").value(1))
            .andExpect(jsonPath("$.tramites[0].id").value(id))
            .andExpect(jsonPath("$.tramites[0].estado").value("BORRADOR"));

        mvc.perform(post(MIS_TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    private String iniciarSesion() throws Exception {
        return SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }
}
