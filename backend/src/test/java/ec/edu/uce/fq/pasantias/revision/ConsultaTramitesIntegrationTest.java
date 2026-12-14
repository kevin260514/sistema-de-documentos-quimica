package ec.edu.uce.fq.pasantias.revision;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.pasantia.CancelarTramite;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.ConsultaTramites.Filtro;
import ec.edu.uce.fq.pasantias.revision.ConsultaTramites.TramiteEncontrado;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** SPEC-019 sobre PostgreSQL: Secretaría encuentra los trámites enviados en cualquier estado. */
class ConsultaTramitesIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private ConsultaTramites consulta;
    @Autowired private CancelarTramite cancelar;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID enviado;
    private UUID borrador;
    private UUID cancelado;
    private UUID conEvidencias;

    @BeforeEach
    void prepararTramites() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        UUID secretaria = escenario.nuevaCuenta("SECRETARIO");
        UUID jose = escenario.nuevoEstudiante();
        jdbc.update("update usuario set nombres = 'José', apellidos = 'Pérez', cedula = '1712345678' where id = ?",
            jose);
        enviado = escenario.borradorDe(jose);
        escenario.marcarEnviado(enviado);

        borrador = escenario.borradorDe(escenario.nuevoEstudiante());

        cancelado = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.marcarEnviado(cancelado);
        cancelar.porSecretaria(secretaria, cancelado, 0, "Desistió.");

        conEvidencias = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.marcarEvidenciasAprobadas(conEvidencias, secretaria);
    }

    @Test
    void listaLosEnviadosEnCualquierEstadoPeroNuncaLosBorradores() {
        assertThat(ids(buscar(null, null))).containsExactlyInAnyOrder(enviado, cancelado, conEvidencias)
            .doesNotContain(borrador);
    }

    @Test
    void buscaPorNombreSinTildesNiMayusculasPorCedulaYPorEntidad() {
        assertThat(ids(buscar("  JOSE   perez ", null))).containsExactly(enviado);
        assertThat(ids(buscar("234567", null))).containsExactly(enviado);
        assertThat(ids(buscar("entidad de prueba", null))).containsExactlyInAnyOrder(enviado, cancelado,
            conEvidencias);
        // Los comodines se buscan como texto: "%" no encuentra todo.
        assertThat(buscar("%", null)).isEmpty();
    }

    @Test
    void filtraPorEstado() {
        assertThat(buscar(null, EstadoPasantia.CANCELADA)).singleElement().satisfies(tramite -> {
            assertThat(tramite.id()).isEqualTo(cancelado);
            assertThat(tramite.enviadaEn()).isNotNull();
        });
        assertThat(buscar(null, EstadoPasantia.BORRADOR)).isEmpty();
    }

    @Test
    void paginaSinRepetirNiSaltarTramites() {
        Filtro todos = new Filtro(null, null, escenario.periodo());
        ConsultaTramites.Pagina primera = consulta.buscar(todos, 0, 2);
        ConsultaTramites.Pagina segunda = consulta.buscar(todos, 1, 2);

        assertThat(primera.haySiguiente()).isTrue();
        assertThat(segunda.haySiguiente()).isFalse();
        assertThat(ids(primera.tramites())).hasSize(2).doesNotContainAnyElementsOf(ids(segunda.tramites()));
        assertThat(ids(segunda.tramites())).hasSize(1);
    }

    /** Siempre dentro del período del escenario, para no ver los trámites que dejan otras pruebas. */
    private List<TramiteEncontrado> buscar(String texto, EstadoPasantia estado) {
        return consulta.buscar(new Filtro(texto, estado, escenario.periodo()), 0, 50).tramites();
    }

    private static List<UUID> ids(List<TramiteEncontrado> tramites) {
        return tramites.stream().map(TramiteEncontrado::id).toList();
    }
}
