package ec.edu.uce.fq.pasantias.pasantia.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.web.SesionApiDePrueba;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Contrato HTTP de SPEC-009 y SPEC-011: detalle, edición y envío del trámite propio. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DetalleTramiteApiIntegrationTest extends JpaIntegrationTestSupport {

    private static final String TRAMITE = "/api/pasantias/mias/{id}";

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private UUID cuenta;
    private UUID borrador;
    private String token;

    @BeforeEach
    void prepararBorradorConSesion() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
        borrador = escenario.borradorDe(cuenta);
        token = SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }

    @AfterEach
    void limpiar() {
        escenario.limpiar();
    }

    @Test
    void sinSesionRespondeNoAutorizado() throws Exception {
        mvc.perform(get(TRAMITE, borrador).secure(true)).andExpect(status().isUnauthorized());
        mvc.perform(put(TRAMITE, borrador).secure(true).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void elDuenoConsultaYGuardaSuBorrador() throws Exception {
        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(jsonPath("$.estado").value("BORRADOR"))
            .andExpect(jsonPath("$.editable").value(true))
            .andExpect(jsonPath("$.version").value(0))
            .andExpect(jsonPath("$.entidad").value(nullValue()));

        String ruc = escenario.rucUnico();
        guardar(borrador, token, """
            {"version": 0,
             "entidad": {"identificacion": "%s", "nombre": "Laboratorio Andino", "contactoCorreo": "ana@andino.ec"},
             "tutorEmpresarial": "Ing. Pérez", "fechaInicio": "2026-03-02", "fechaFin": "2026-06-30", "horas": 240}
            """.formatted(ruc))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(1))
            .andExpect(jsonPath("$.estado").value("BORRADOR"))
            .andExpect(jsonPath("$.entidad.identificacion").value(ruc))
            .andExpect(jsonPath("$.fechaInicio").value("2026-03-02"))
            .andExpect(jsonPath("$.horas").value(240));
    }

    @Test
    void aceptaComoIdentificacionDeLaEntidadUnaCedula() throws Exception {
        String cedula = escenario.cedulaUnica();

        guardar(borrador, token, """
            {"version": 0, "entidad": {"identificacion": "%s", "nombre": "Ana Ruiz, consultora"}}
            """.formatted(cedula))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entidad.identificacion").value(cedula));
    }

    @Test
    void otroEstudianteRecibeNoEncontrado() throws Exception {
        UUID otraCuenta = escenario.nuevoEstudiante();
        String otroToken = SesionApiDePrueba.iniciar(mvc, escenario.correo(otraCuenta), EscenarioDeTramites.PASSWORD);

        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(otroToken)))
            .andExpect(status().isNotFound());
        guardar(borrador, otroToken, "{\"version\": 0}").andExpect(status().isNotFound());
    }

    @Test
    void rechazaDatosInvalidosSinGuardar() throws Exception {
        guardar(borrador, token, """
            {"version": 0, "fechaInicio": "2026-06-30", "fechaFin": "2026-03-02"}
            """).andExpect(status().isBadRequest());
        guardar(borrador, token, """
            {"version": 0, "entidad": {"identificacion": "1712345670", "nombre": "Entidad"}}
            """)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("El RUC o la cédula de la entidad no es válido."))
            .andExpect(jsonPath("$.errores[0].campo").value("entidad.identificacionValida"));
        guardar(borrador, token, "{\"version\": 0, \"horas\": 0}").andExpect(status().isBadRequest());
        guardar(borrador, token, "{}").andExpect(status().isBadRequest());

        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void distingueVersionDesactualizadaDeTramiteNoEditable() throws Exception {
        guardar(borrador, token, "{\"version\": 0, \"tutorEmpresarial\": \"Primero\"}").andExpect(status().isOk());

        guardar(borrador, token, "{\"version\": 0, \"tutorEmpresarial\": \"Segundo\"}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("VERSION_DESACTUALIZADA"));

        escenario.marcarEnviado(borrador);
        guardar(borrador, token, "{\"version\": 1}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_EDITABLE"));
    }

    @Test
    void enviaSoloCuandoNoFaltaNada() throws Exception {
        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.faltantesParaEnviar.length()").value(7));
        enviar("{\"version\": 0}")
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.faltantes[0]").value("Entidad receptora"));

        escenario.completarBorrador(borrador);
        enviar("{}").andExpect(status().isBadRequest());
        enviar("{\"version\": 0}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("ENVIADA"))
            .andExpect(jsonPath("$.editable").value(false))
            .andExpect(jsonPath("$.enviadaEn").isNotEmpty())
            .andExpect(jsonPath("$.faltantesParaEnviar.length()").value(0));

        enviar("{\"version\": 1}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_EDITABLE"));
    }

    @Test
    void corrigeYReenviaUnTramiteObservado() throws Exception {
        escenario.marcarObservado(borrador, escenario.nuevaCuenta("SECRETARIO"), "Falta la firma del tutor.");

        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.estado").value("OBSERVADA"))
            .andExpect(jsonPath("$.editable").value(true))
            .andExpect(jsonPath("$.observacion").value("Falta la firma del tutor."));
        guardar(borrador, token, "{\"version\": 0}")
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.faltantes.length()").value(5))
            .andExpect(jsonPath("$.faltantes[0]").value("Entidad receptora"));

        enviar("{\"version\": 0}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("ENVIADA"))
            .andExpect(jsonPath("$.observacion").value(nullValue()));
    }

    @Test
    void enviaLasEvidenciasDeUnTramiteAprobado() throws Exception {
        escenario.marcarAprobado(borrador, escenario.nuevaCuenta("SECRETARIO"));

        mvc.perform(get(TRAMITE, borrador).secure(true).header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(jsonPath("$.editable").value(false))
            .andExpect(jsonPath("$.etapaEditable").value("EVIDENCIAS"))
            .andExpect(jsonPath("$.faltantesParaEnviar.length()").value(2));
        enviarEvidencias("{\"version\": 0}")
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.faltantes.length()").value(2));

        escenario.subirObligatorios(borrador, Etapa.EVIDENCIAS);
        enviarEvidencias("{\"version\": 0}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("EVIDENCIAS_ENVIADAS"))
            .andExpect(jsonPath("$.etapaEditable").value(nullValue()));
    }

    @Test
    void elEstudianteCancelaSuTramiteConUnMotivo() throws Exception {
        cancelar("{\"version\": 0, \"motivo\": \" \"}").andExpect(status().isBadRequest());

        cancelar("{\"version\": 0, \"motivo\": \"Cambié de entidad.\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("CANCELADA"))
            .andExpect(jsonPath("$.cancelable").value(false))
            .andExpect(jsonPath("$.cancelacion.motivo").value("Cambié de entidad."))
            .andExpect(jsonPath("$.cancelacion.porSecretaria").value(false));
        cancelar("{\"version\": 1, \"motivo\": \"Otra vez.\"}")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.codigo").value("TRAMITE_NO_CANCELABLE"));
    }

    private ResultActions cancelar(String cuerpo) throws Exception {
        return mvc.perform(post(TRAMITE + "/cancelacion", borrador).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions enviarEvidencias(String cuerpo) throws Exception {
        return mvc.perform(post(TRAMITE + "/evidencias/envio", borrador).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions enviar(String cuerpo) throws Exception {
        return mvc.perform(post(TRAMITE + "/envio", borrador).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }

    private ResultActions guardar(UUID tramite, String accessToken, String cuerpo) throws Exception {
        return mvc.perform(put(TRAMITE, tramite).secure(true)
            .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
    }
}
