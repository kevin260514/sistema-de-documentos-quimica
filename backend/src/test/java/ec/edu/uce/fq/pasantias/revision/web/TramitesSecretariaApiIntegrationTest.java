package ec.edu.uce.fq.pasantias.revision.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/** Contrato HTTP de SPEC-019: búsqueda de trámites y períodos para Secretaría. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TramitesSecretariaApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String TRAMITES = "/api/secretaria/tramites";

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID tramite;
    private String tokenSecretaria;

    @BeforeEach
    void prepararTramiteEnviado() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        tramite = escenario.borradorDe(estudiante);
        escenario.marcarEnviado(tramite);
        tokenSecretaria = iniciarSesion(escenario.nuevaCuenta("SECRETARIO"));
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void soloSecretariaBusca() throws Exception {
        mvc.perform(get(TRAMITES).secure(true)).andExpect(status().isUnauthorized());
        mvc.perform(get(TRAMITES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(iniciarSesion(estudiante))))
            .andExpect(status().isForbidden());
    }

    @Test
    void buscaConFiltrosYListaLosPeriodos() throws Exception {
        comoSecretaria(get(TRAMITES).param("periodo", escenario.periodo().toString()).param("estado", "ENVIADA"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramites[0].id").value(tramite.toString()))
            .andExpect(jsonPath("$.tramites[0].estado").value("ENVIADA"))
            .andExpect(jsonPath("$.haySiguiente").value(false));
        comoSecretaria(get(TRAMITES).param("periodo", escenario.periodo().toString()).param("estado", "CANCELADA"))
            .andExpect(jsonPath("$.tramites").isEmpty());
        comoSecretaria(get("/api/secretaria/periodos"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(escenario.periodo().toString())));
    }

    @Test
    void rechazaFiltrosInvalidos() throws Exception {
        comoSecretaria(get(TRAMITES).param("estado", "INVENTADO")).andExpect(status().isBadRequest());
        comoSecretaria(get(TRAMITES).param("periodo", "no-es-uuid")).andExpect(status().isBadRequest());
        comoSecretaria(get(TRAMITES).param("texto", "x".repeat(101))).andExpect(status().isBadRequest());
        comoSecretaria(get(TRAMITES).param("size", "51")).andExpect(status().isBadRequest());
    }

    private ResultActions comoSecretaria(MockHttpServletRequestBuilder solicitud) throws Exception {
        return mvc.perform(solicitud.secure(true).header(HttpHeaders.AUTHORIZATION, bearer(tokenSecretaria)));
    }

    private String iniciarSesion(UUID cuenta) throws Exception {
        return SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }
}
