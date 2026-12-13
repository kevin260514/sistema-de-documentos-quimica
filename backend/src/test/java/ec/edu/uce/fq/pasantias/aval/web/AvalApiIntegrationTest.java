package ec.edu.uce.fq.pasantias.aval.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.web.SesionApiDePrueba;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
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

/** Contrato HTTP de SPEC-016: Secretaría genera, el Subdecanato firma o rechaza y el estudiante descarga. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-",
    "app.storage.path=${java.io.tmpdir}/pasantias-aval-api-pruebas"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AvalApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String SECRETARIA = "/api/secretaria/solicitudes/{id}";
    private static final String SUBDECANO = "/api/subdecano";
    private static final byte[] ESCANEO = "%PDF-1.7\naval firmado\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID tramite;
    private String tokenEstudiante;
    private String tokenSecretaria;
    private String tokenSubdecano;

    @BeforeEach
    void prepararEvidenciasAprobadas() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        UUID estudiante = escenario.nuevoEstudiante();
        UUID secretaria = escenario.nuevaCuenta("SECRETARIO");
        tramite = escenario.borradorDe(estudiante);
        escenario.marcarEvidenciasAprobadas(tramite, secretaria);
        tokenEstudiante = iniciarSesion(estudiante);
        tokenSecretaria = iniciarSesion(secretaria);
        tokenSubdecano = iniciarSesion(escenario.nuevaCuenta("SUBDECANO"));
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void soloElSubdecanatoUsaSuApi() throws Exception {
        mvc.perform(get(SUBDECANO + "/avales").secure(true)).andExpect(status().isUnauthorized());
        como(tokenEstudiante, get(SUBDECANO + "/avales")).andExpect(status().isForbidden());
        como(tokenSecretaria, get(SUBDECANO + "/avales")).andExpect(status().isForbidden());
        como(tokenSubdecano, get(SUBDECANO + "/avales")).andExpect(status().isOk());
        // Sin aval, el expediente no le corresponde.
        como(tokenSubdecano, get(SUBDECANO + "/tramites/{id}", tramite)).andExpect(status().isNotFound());
    }

    @Test
    void secretariaGeneraElAvalYElSubdecanatoLoFirma() throws Exception {
        generarAval("{\"version\": 0}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("AVAL_PENDIENTE_FIRMA"))
            .andExpect(jsonPath("$.avales[0].estado").value("PENDIENTE_FIRMA"));
        String aval = jdbc.queryForObject("select id::text from aval where pasantia_id = ?", String.class, tramite);
        como(tokenSecretaria, get(SECRETARIA + "/avales/{aval}/archivo", tramite, aval))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        como(tokenSubdecano, get(SUBDECANO + "/avales"))
            .andExpect(jsonPath("$.avales[*].tramite", hasItem(tramite.toString())));
        como(tokenSubdecano, get(SUBDECANO + "/tramites/{id}", tramite))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.version").value(1));
        // El builder multipart no es un MockHttpServletRequestBuilder: se arma aquí con la sesión del Subdecanato.
        mvc.perform(multipart(SUBDECANO + "/tramites/{id}/aval/firma", tramite)
                .file(new MockMultipartFile("archivo", "aval-firmado.pdf", "application/pdf", ESCANEO))
                .param("version", "1")
                .secure(true)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenSubdecano)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("FINALIZADA"))
            .andExpect(jsonPath("$.avales[0].estado").value("FIRMADO"));

        como(tokenEstudiante, get("/api/pasantias/mias/{id}/aval/archivo", tramite))
            .andExpect(status().isOk())
            .andExpect(content().bytes(ESCANEO));
    }

    @Test
    void rechazarExigeMotivoYDevuelveElTramiteASecretaria() throws Exception {
        generarAval("{\"version\": 0}").andExpect(status().isOk());

        rechazar("{\"version\": 1, \"motivo\": \"  \"}").andExpect(status().isBadRequest());
        rechazar("{\"version\": 1, \"motivo\": \"Falta el sello.\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("EVIDENCIAS_APROBADAS"))
            .andExpect(jsonPath("$.avales[0].motivo").value("Falta el sello."));
        rechazar("{\"version\": 2, \"motivo\": \"Otra vez.\"}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("AVAL_NO_PENDIENTE"));
        como(tokenEstudiante, get("/api/pasantias/mias/{id}/aval/archivo", tramite)).andExpect(status().isNotFound());
    }

    @Test
    void secretariaAnulaElAvalEnFirmaYCancelaConMotivo() throws Exception {
        generarAval("{\"version\": 0}").andExpect(status().isOk());

        anular("{\"version\": 1, \"motivo\": \"\"}").andExpect(status().isBadRequest());
        anular("{\"version\": 1, \"motivo\": \"Horas incorrectas.\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("EVIDENCIAS_APROBADAS"))
            .andExpect(jsonPath("$.avales[0].estado").value("ANULADO"));

        // Con las evidencias aprobadas el trámite ya no se cancela: primero se termina o se anula el aval.
        como(tokenSecretaria, post(SECRETARIA + "/cancelacion", tramite)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": 2, \"motivo\": \"No corresponde.\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_CANCELABLE"));
    }

    private ResultActions anular(String cuerpo) throws Exception {
        return como(tokenSecretaria, post(SECRETARIA + "/aval/anulacion", tramite)
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions generarAval(String cuerpo) throws Exception {
        return como(tokenSecretaria, post(SECRETARIA + "/aval", tramite)
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions rechazar(String cuerpo) throws Exception {
        return como(tokenSubdecano, post(SUBDECANO + "/tramites/{id}/aval/rechazo", tramite)
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions como(String token, MockHttpServletRequestBuilder solicitud) throws Exception {
        return mvc.perform(solicitud.secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private String iniciarSesion(UUID cuenta) throws Exception {
        return SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }
}
