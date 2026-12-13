package ec.edu.uce.fq.pasantias.documento.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Contrato HTTP de SPEC-010 con almacenamiento real en un directorio temporal. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-",
    "app.storage.path=${java.io.tmpdir}/pasantias-documentos-pruebas",
    "app.storage.max-archivo-mb=1"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DocumentosTramiteApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String DOCUMENTOS = "/api/pasantias/mias/{tramite}/documentos";
    private static final byte[] PDF = "%PDF-1.7\ncarta de aceptacion\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OTRO_PDF = "%PDF-1.7\ncarta corregida\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID borrador;
    private String token;

    @BeforeEach
    void prepararBorradorConSesion() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        UUID cuenta = escenario.nuevoEstudiante();
        borrador = escenario.borradorDe(cuenta);
        token = SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void listaLosRequisitosConfiguradosSinDocumentos() throws Exception {
        mvc.perform(get(DOCUMENTOS, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].tipo").value("CARTA_ACEPTACION"))
            .andExpect(jsonPath("$[0].obligatorio").value(true))
            .andExpect(jsonPath("$[0].documento").value(nullValue()))
            .andExpect(jsonPath("$[2].tipo").value("DOCUMENTO_ADICIONAL"))
            .andExpect(jsonPath("$[2].obligatorio").value(false));
    }

    @Test
    void subirOtraVezCreaUnaVersionNuevaYAmbasSeDescargan() throws Exception {
        String primera = subir("CARTA_ACEPTACION", pdf("carta.pdf", PDF), token)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.version").value(1))
            .andExpect(jsonPath("$.nombreOriginal").value("carta.pdf"))
            .andExpect(jsonPath("$.tamanoBytes").value(PDF.length))
            .andReturn().getResponse().getContentAsString();
        String segunda = subir("CARTA_ACEPTACION", pdf("carta-corregida.pdf", OTRO_PDF), token)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.version").value(2))
            .andReturn().getResponse().getContentAsString();

        mvc.perform(get(DOCUMENTOS, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$[0].documento.version").value(2))
            .andExpect(jsonPath("$[0].documento.nombreOriginal").value("carta-corregida.pdf"));

        descargar(JsonPath.read(primera, "$.id"), token)
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(content().bytes(PDF));
        descargar(JsonPath.read(segunda, "$.id"), token).andExpect(content().bytes(OTRO_PDF));
        assertThat(eventosDeCarga()).isEqualTo(2);
    }

    @Test
    void rechazaArchivosQueNoSonPdfOSuperanElMaximo() throws Exception {
        subir("CARTA_ACEPTACION", new MockMultipartFile("archivo", "carta.pdf", "application/pdf",
                "<html>no es pdf</html>".getBytes(StandardCharsets.UTF_8)), token)
            .andExpect(status().isBadRequest());
        byte[] grande = new byte[1024 * 1024 + 1];
        System.arraycopy(PDF, 0, grande, 0, PDF.length);
        subir("CARTA_ACEPTACION", pdf("grande.pdf", grande), token)
            .andExpect(status().is(413));

        assertThat(documentosDelBorrador()).isZero();
        assertThat(eventosDeCarga()).isZero();
    }

    @Test
    void otroEstudianteNoVeNiSubeNiDescarga() throws Exception {
        String id = JsonPath.read(subir("PLAN_ACTIVIDADES", pdf("plan.pdf", PDF), token)
            .andReturn().getResponse().getContentAsString(), "$.id");
        UUID otraCuenta = escenario.nuevoEstudiante();
        String otroToken = SesionApiDePrueba.iniciar(mvc, escenario.correo(otraCuenta), EscenarioDeTramites.PASSWORD);

        mvc.perform(get(DOCUMENTOS, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(otroToken)))
            .andExpect(status().isNotFound());
        subir("PLAN_ACTIVIDADES", pdf("plan.pdf", PDF), otroToken).andExpect(status().isNotFound());
        descargar(id, otroToken).andExpect(status().isNotFound());
        assertThat(documentosDelBorrador()).isEqualTo(1);
    }

    @Test
    void soloAceptaTiposActivosDeLaEtapaEditable() throws Exception {
        subir("NO_EXISTE", pdf("x.pdf", PDF), token).andExpect(status().isNotFound());
        subir("INFORME_FINAL", pdf("informe.pdf", PDF), token)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_EDITABLE"));
        assertThat(documentosDelBorrador()).isZero();
    }

    @Test
    void noSubeDocumentosSiElTramiteYaNoEsBorrador() throws Exception {
        escenario.marcarEnviado(borrador);

        subir("CARTA_ACEPTACION", pdf("carta.pdf", PDF), token)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_EDITABLE"));
    }

    @Test
    void unTramiteObservadoAceptaDocumentosCorregidos() throws Exception {
        escenario.marcarObservado(borrador, escenario.nuevaCuenta("SECRETARIO"), "Sube la carta firmada.");

        subir("CARTA_ACEPTACION", pdf("carta-firmada.pdf", OTRO_PDF), token)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void unTramiteAprobadoSubeEvidenciasPeroNoDocumentosDeLaSolicitud() throws Exception {
        escenario.marcarAprobado(borrador, escenario.nuevaCuenta("SECRETARIO"));

        subir("INFORME_FINAL", pdf("informe.pdf", PDF), token).andExpect(status().isCreated());
        subir("CARTA_ACEPTACION", pdf("carta.pdf", OTRO_PDF), token)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_EDITABLE"));

        mvc.perform(get(DOCUMENTOS, borrador).param("etapa", "EVIDENCIAS").secure(true)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].tipo").value("INFORME_FINAL"))
            .andExpect(jsonPath("$[0].documento.nombreOriginal").value("informe.pdf"))
            .andExpect(jsonPath("$[1].documento").value(nullValue()));
        assertThat(jdbc.queryForObject("select etapa from documento where pasantia_id = ? and tipo = 'INFORME_FINAL'",
            String.class, borrador)).isEqualTo("EVIDENCIAS");
    }

    private ResultActions subir(String tipo, MockMultipartFile archivo, String accessToken) throws Exception {
        return mvc.perform(multipart(DOCUMENTOS + "/{tipo}", borrador, tipo).file(archivo).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)));
    }

    private ResultActions descargar(String documento, String accessToken) throws Exception {
        return mvc.perform(get(DOCUMENTOS + "/{documento}/archivo", borrador, documento).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)));
    }

    private static MockMultipartFile pdf(String nombre, byte[] contenido) {
        return new MockMultipartFile("archivo", nombre, MediaType.APPLICATION_PDF_VALUE, contenido);
    }

    private int documentosDelBorrador() {
        return jdbc.queryForObject("select count(*) from documento where pasantia_id = ?", Integer.class, borrador);
    }

    private int eventosDeCarga() {
        return jdbc.queryForObject("""
            select count(*) from auditoria where entidad_id = ? and accion = 'SUBIR_DOCUMENTO'
            """, Integer.class, borrador);
    }
}
