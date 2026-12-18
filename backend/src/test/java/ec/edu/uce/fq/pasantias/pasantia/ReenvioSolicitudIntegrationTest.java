package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** T04 sobre PostgreSQL: el trámite observado se corrige y se reenvía (SPEC-014). */
class ReenvioSolicitudIntegrationTest extends JpaIntegrationTestSupport {

    private static final String OBSERVACION = "La carta no tiene la firma del representante legal.";

    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private EditarBorrador editarBorrador;
    @Autowired private EnviarEtapa enviar;
    @Autowired private BandejaSolicitudes bandeja;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private UUID cuenta;
    private UUID tramite;
    private EscenarioDeTramites escenario;

    @BeforeEach
    void prepararTramiteObservado() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
        tramite = escenario.borradorDe(cuenta);
        escenario.marcarObservado(tramite, escenario.nuevaCuenta("SECRETARIO"), OBSERVACION);
    }

    @Test
    void elTramiteObservadoMuestraLaObservacionYAdmiteCambios() {
        DetalleTramite observado = consulta.buscar(cuenta, tramite).orElseThrow();
        assertThat(observado.estado()).isEqualTo("OBSERVADA");
        assertThat(observado.editable()).isTrue();
        assertThat(observado.observacion()).isEqualTo(OBSERVACION);
        assertThat(observado.faltantesParaEnviar()).isEmpty();

        DetalleTramite corregido = editarBorrador.ejecutar(cuenta, tramite, observado.version(),
            new DatosBorrador(observado.entidad(), "Ing. Ana Pérez", null, observado.fechaInicio(),
                observado.fechaFin(), observado.horas()));

        assertThat(corregido.tutorEmpresarial()).isEqualTo("Ing. Ana Pérez");
        assertThat(corregido.estado()).isEqualTo("OBSERVADA");
    }

    @Test
    void reenviarLoDevuelveALaBandejaConUnaFechaDeEnvioNueva() {
        DetalleTramite observado = consulta.buscar(cuenta, tramite).orElseThrow();

        DetalleTramite reenviado = enviar.ejecutar(cuenta, tramite, Etapa.SOLICITUD, observado.version());

        assertThat(reenviado.estado()).isEqualTo("ENVIADA");
        assertThat(reenviado.editable()).isFalse();
        assertThat(reenviado.observacion()).isNull();
        assertThat(reenviado.enviadaEn()).isAfter(observado.enviadaEn());
        assertThat(acciones()).containsExactly("REENVIAR_SOLICITUD");
        assertThat(bandeja.pendientes(BandejaSolicitudes.Filtro.TODAS, 0, 50).solicitudes()).anyMatch(pendiente -> pendiente.id().equals(tramite));
    }

    @Test
    void alCorregirNoSePuedenVaciarDatosObligatorios() {
        DetalleTramite observado = consulta.buscar(cuenta, tramite).orElseThrow();
        DatosBorrador sinHoras = new DatosBorrador(observado.entidad(), observado.tutorEmpresarial(), null,
            observado.fechaInicio(), observado.fechaFin(), null);

        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, tramite, observado.version(), sinHoras))
            .isInstanceOfSatisfying(SolicitudIncompletaException.class,
                error -> assertThat(error.getFaltantes()).containsExactly("Horas"));
        DetalleTramite despues = consulta.buscar(cuenta, tramite).orElseThrow();
        assertThat(despues.horas()).isEqualTo(observado.horas());
        assertThat(despues.version()).isEqualTo(observado.version());
    }

    @Test
    void unReenvioIncompletoNoCambiaElEstado() {
        escenario.desactivarPeriodo();
        long version = consulta.buscar(cuenta, tramite).orElseThrow().version();

        assertThatThrownBy(() -> enviar.ejecutar(cuenta, tramite, Etapa.SOLICITUD, version))
            .isInstanceOfSatisfying(SolicitudIncompletaException.class,
                error -> assertThat(error.getFaltantes())
                    .containsExactly("El período académico del trámite ya no está activo"));
        assertThat(jdbc.queryForObject("select estado from pasantia where id = ?", String.class, tramite))
            .isEqualTo("OBSERVADA");
    }

    @Test
    void unTramiteAprobadoNoAdmiteCambios() {
        jdbc.update("update pasantia set estado = 'APROBADA', plazo_correccion = null where id = ?", tramite);
        long version = consulta.buscar(cuenta, tramite).orElseThrow().version();

        assertThatThrownBy(() -> enviar.ejecutar(cuenta, tramite, Etapa.SOLICITUD, version))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
        assertThat(consulta.buscar(cuenta, tramite).orElseThrow().editable()).isFalse();
    }

    private List<String> acciones() {
        return jdbc.queryForList("select accion from auditoria where entidad_id = ?", String.class, tramite);
    }
}
