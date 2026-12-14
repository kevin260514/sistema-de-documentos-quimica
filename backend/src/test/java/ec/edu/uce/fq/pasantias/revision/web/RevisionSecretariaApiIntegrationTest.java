package ec.edu.uce.fq.pasantias.revision.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.web.SesionApiDePrueba;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

/** Contrato HTTP de SPEC-012: acceso por rol, bandeja, expediente, descarga y decisión. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-",
    "app.storage.path=${java.io.tmpdir}/pasantias-revision-pruebas"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RevisionSecretariaApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String SOLICITUDES = "/api/secretaria/solicitudes";
    private static final byte[] PDF = "%PDF-1.7\ncarta\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Value("${app.storage.path}") private String almacenamiento;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID solicitud;
    private String tokenSecretaria;

    @BeforeEach
    void prepararSolicitudEnviada() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        solicitud = escenario.borradorDe(estudiante);
        escenario.marcarEnviado(solicitud);
        tokenSecretaria = iniciarSesion(escenario.nuevaCuenta("SECRETARIO"));
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void soloSecretariaAccedeALaBandeja() throws Exception {
        mvc.perform(get(SOLICITUDES).secure(true)).andExpect(status().isUnauthorized());
        mvc.perform(get(SOLICITUDES).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(iniciarSesion(estudiante))))
            .andExpect(status().isForbidden());
        comoSecretaria(get(SOLICITUDES))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.solicitudes[*].id", hasItem(solicitud.toString())));
    }

    @Test
    void muestraElExpedienteYDescargaSusDocumentos() throws Exception {
        String documento = jdbc.queryForObject(
            "select id::text from documento where pasantia_id = ? and tipo = 'CARTA_ACEPTACION'", String.class, solicitud);
        guardarArchivoDe(documento);

        comoSecretaria(get(SOLICITUDES + "/{id}", solicitud))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("ENVIADA"))
            .andExpect(jsonPath("$.estudiante.apellidos").value("Prueba"))
            .andExpect(jsonPath("$.documentos[0].documento.id").value(documento))
            .andExpect(jsonPath("$.revisiones.length()").value(0));
        comoSecretaria(get(SOLICITUDES + "/{id}/documentos/{documento}/archivo", solicitud, documento))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(content().bytes(PDF));
    }

    @Test
    void losBorradoresNoSeVen() throws Exception {
        UUID borrador = escenario.borradorDe(escenario.nuevoEstudiante());

        comoSecretaria(get(SOLICITUDES + "/{id}", borrador)).andExpect(status().isNotFound());
        comoSecretaria(get(SOLICITUDES))
            .andExpect(jsonPath("$.solicitudes[*].id", not(hasItem(borrador.toString()))));
    }

    @Test
    void observarExigeComentarioYDecidirDosVecesEsConflicto() throws Exception {
        revisar("{\"version\": 0, \"decision\": \"OBSERVADO\", \"comentario\": \"  \"}")
            .andExpect(status().isBadRequest());
        revisar("{\"version\": 0}").andExpect(status().isBadRequest());

        revisar("{\"version\": 0, \"decision\": \"OBSERVADO\", \"comentario\": \"Falta la firma del tutor.\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tramite.estado").value("OBSERVADA"))
            .andExpect(jsonPath("$.revisiones[0].comentario").value("Falta la firma del tutor."));

        revisar("{\"version\": 1, \"decision\": \"APROBADO\"}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("SOLICITUD_YA_REVISADA"));
    }

    private ResultActions revisar(String cuerpo) throws Exception {
        return comoSecretaria(post(SOLICITUDES + "/{id}/revision", solicitud)
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions comoSecretaria(MockHttpServletRequestBuilder solicitudHttp) throws Exception {
        return mvc.perform(solicitudHttp.secure(true).header(HttpHeaders.AUTHORIZATION, bearer(tokenSecretaria)));
    }

    private String iniciarSesion(UUID cuenta) throws Exception {
        return SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }

    private void guardarArchivoDe(String documento) throws Exception {
        String ruta = jdbc.queryForObject("select ruta from documento where id = ?::uuid", String.class, documento);
        Path archivo = Path.of(almacenamiento).toAbsolutePath().normalize().resolve(ruta);
        Files.createDirectories(archivo.getParent());
        Files.write(archivo, PDF);
    }
}
