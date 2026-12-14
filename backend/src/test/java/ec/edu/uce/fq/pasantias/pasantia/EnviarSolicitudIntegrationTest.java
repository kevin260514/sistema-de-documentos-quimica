package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Guardas y efectos de T01 sobre PostgreSQL (SPEC-011). */
class EnviarSolicitudIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private EnviarEtapa enviar;
    @Autowired private EditarBorrador editarBorrador;
    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID cuenta;
    private UUID borrador;

    @BeforeEach
    void prepararBorrador() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
        borrador = escenario.borradorDe(cuenta);
    }

    @Test
    void enviaUnBorradorCompletoYDejaDeSerEditable() {
        escenario.completarBorrador(borrador);

        DetalleTramite enviado = enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 0);

        assertThat(enviado.estado()).isEqualTo("ENVIADA");
        assertThat(enviado.editable()).isFalse();
        assertThat(enviado.version()).isEqualTo(1);
        assertThat(enviado.enviadaEn()).isNotNull();
        assertThat(enviado.faltantesParaEnviar()).isEmpty();
        assertThat(jdbc.queryForObject("""
            select count(*) from auditoria where entidad_id = ? and accion = 'ENVIAR_SOLICITUD'
            """, Integer.class, borrador)).isEqualTo(1);
    }

    @Test
    void rechazaUnBorradorIncompletoConCadaFaltanteSinCambiarlo() {
        assertThatThrownBy(() -> enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 0))
            .isInstanceOfSatisfying(SolicitudIncompletaException.class, error ->
                assertThat(error.getFaltantes()).containsExactly(
                    "Entidad receptora", "Tutor empresarial", "Fecha de inicio", "Fecha de fin", "Horas",
                    "Carta de aceptación de la entidad receptora", "Plan de actividades de la pasantía"));
        assertThat(estado()).isEqualTo("BORRADOR");
    }

    @Test
    void elDetalleMuestraLosMismosFaltantesQueElEnvio() {
        escenario.completarBorrador(borrador);
        escenario.desactivarPeriodo();

        assertThat(consulta.buscar(cuenta, borrador).orElseThrow().faltantesParaEnviar())
            .containsExactly("El período académico del trámite ya no está activo");
        assertThatThrownBy(() -> enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 0))
            .isInstanceOf(SolicitudIncompletaException.class);
    }

    @Test
    void trasEnviarNoSePuedeEditarNiReenviar() {
        escenario.completarBorrador(borrador);
        enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 0);

        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, borrador, 1,
                new DatosBorrador(null, null, null, null, null, null)))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
        assertThatThrownBy(() -> enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 1))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
    }

    @Test
    void rechazaUnaVersionDesactualizadaYTramitesAjenos() {
        escenario.completarBorrador(borrador);
        UUID otraCuenta = escenario.nuevoEstudiante();

        assertThatThrownBy(() -> enviar.ejecutar(cuenta, borrador, Etapa.SOLICITUD, 7))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.VERSION_DESACTUALIZADA));
        assertThatThrownBy(() -> enviar.ejecutar(otraCuenta, borrador, Etapa.SOLICITUD, 0))
            .isInstanceOf(TramiteNoEncontradoException.class);
        assertThat(estado()).isEqualTo("BORRADOR");
    }

    private String estado() {
        return jdbc.queryForObject("select estado from pasantia where id = ?", String.class, borrador);
    }
}
