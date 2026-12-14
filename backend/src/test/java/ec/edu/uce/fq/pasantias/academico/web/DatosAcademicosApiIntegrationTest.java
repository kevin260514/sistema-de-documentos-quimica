package ec.edu.uce.fq.pasantias.academico.web;

import static ec.edu.uce.fq.pasantias.web.SesionApiDePrueba.bearer;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.web.SesionApiDePrueba;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Contrato HTTP de SPEC-013: acceso del administrador y habilitación de un estudiante sin SQL. */
@TestPropertySource(properties = {
    "app.security.auth-api-enabled=true",
    "app.security.allowed-origins=" + SesionApiDePrueba.ORIGEN,
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DatosAcademicosApiIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy filtrosDeSeguridad;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private EscenarioDeTramites escenario;
    private String tokenAdministrador;
    private final List<UUID> carrerasCreadas = new ArrayList<>();
    private final List<UUID> periodosCreados = new ArrayList<>();

    @BeforeEach
    void prepararAdministrador() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filtrosDeSeguridad).build();
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        tokenAdministrador = iniciarSesion(escenario.nuevaCuenta("ADMIN"));
    }

    @AfterEach
    void limpiar() {
        for (UUID periodo : periodosCreados) {
            jdbc.update("delete from pasantia where periodo_id = ?", periodo);
        }
        escenario.limpiar();
        periodosCreados.forEach(periodo -> jdbc.update("delete from periodo_academico where id = ?", periodo));
        carrerasCreadas.forEach(carrera -> jdbc.update("delete from carrera where id = ?", carrera));
    }

    @Test
    void soloElAdministradorAccede() throws Exception {
        mvc.perform(get("/api/admin/carreras").secure(true)).andExpect(status().isUnauthorized());
        String tokenEstudiante = iniciarSesion(escenario.nuevoEstudiante());
        mvc.perform(get("/api/admin/periodos").secure(true).header(HttpHeaders.AUTHORIZATION, bearer(tokenEstudiante)))
            .andExpect(status().isForbidden());
        comoAdministrador(get("/api/admin/carreras")).andExpect(status().isOk());
    }

    @Test
    void elAdministradorHabilitaAUnEstudianteQuePuedeCrearSuBorrador() throws Exception {
        UUID carrera = crearCarrera("Química " + UUID.randomUUID());
        UUID periodo = crearPeriodo("Periodo " + UUID.randomUUID());
        comoAdministrador(put("/api/admin/periodos/{id}/activo", periodo), "{\"activo\": true}")
            .andExpect(status().isOk());
        UUID estudiante = escenario.nuevaCuenta("ESTUDIANTE");

        comoAdministrador(get("/api/admin/usuarios/{id}/ficha-estudiante", estudiante))
            .andExpect(jsonPath("$.ficha").value(nullValue()));
        comoAdministrador(put("/api/admin/usuarios/{id}/ficha-estudiante", estudiante),
                "{\"carreraId\": \"%s\", \"nivel\": 7}".formatted(carrera))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ficha.carreraId").value(carrera.toString()))
            .andExpect(jsonPath("$.ficha.nivel").value(7));

        mvc.perform(post("/api/pasantias/mias").secure(true)
                .header(HttpHeaders.AUTHORIZATION, bearer(iniciarSesion(estudiante))))
            .andExpect(status().isCreated());
    }

    @Test
    void rechazaNombresRepetidosYDatosInvalidos() throws Exception {
        String nombre = "Química " + UUID.randomUUID();
        crearCarrera(nombre);
        comoAdministrador(post("/api/admin/carreras"), "{\"nombre\": \"%s\"}".formatted(nombre))
            .andExpect(status().isConflict());

        comoAdministrador(post("/api/admin/periodos"),
                "{\"nombre\": \"P\", \"fechaInicio\": \"2027-08-01\", \"fechaFin\": \"2027-04-01\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("La fecha de fin debe ser posterior a la de inicio."));
        UUID estudiante = escenario.nuevaCuenta("ESTUDIANTE");
        comoAdministrador(put("/api/admin/usuarios/{id}/ficha-estudiante", estudiante),
                "{\"carreraId\": \"%s\", \"nivel\": 13}".formatted(UUID.randomUUID()))
            .andExpect(status().isBadRequest());
        UUID secretaria = escenario.nuevaCuenta("SECRETARIO");
        comoAdministrador(put("/api/admin/usuarios/{id}/ficha-estudiante", secretaria),
                "{\"carreraId\": \"%s\", \"nivel\": 3}".formatted(carrerasCreadas.getFirst()))
            .andExpect(status().isConflict());
    }

    private UUID crearCarrera(String nombre) throws Exception {
        String respuesta = comoAdministrador(post("/api/admin/carreras"), "{\"nombre\": \"%s\"}".formatted(nombre))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(respuesta, "$.id"));
        carrerasCreadas.add(id);
        return id;
    }

    private UUID crearPeriodo(String nombre) throws Exception {
        String respuesta = comoAdministrador(post("/api/admin/periodos"),
                "{\"nombre\": \"%s\", \"fechaInicio\": \"2027-04-01\", \"fechaFin\": \"2027-08-31\"}".formatted(nombre))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.activo").value(false))
            .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(respuesta, "$.id"));
        periodosCreados.add(id);
        return id;
    }

    private ResultActions comoAdministrador(MockHttpServletRequestBuilder solicitud) throws Exception {
        return mvc.perform(solicitud.secure(true).header(HttpHeaders.AUTHORIZATION, bearer(tokenAdministrador)));
    }

    private ResultActions comoAdministrador(MockHttpServletRequestBuilder solicitud, String cuerpo) throws Exception {
        return comoAdministrador(solicitud.contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String iniciarSesion(UUID cuenta) throws Exception {
        return SesionApiDePrueba.iniciar(mvc, escenario.correo(cuenta), EscenarioDeTramites.PASSWORD);
    }
}
