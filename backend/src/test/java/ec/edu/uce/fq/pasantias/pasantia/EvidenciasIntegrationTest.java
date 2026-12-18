package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes.Tarea;
import ec.edu.uce.fq.pasantias.revision.ConsultaExpediente;
import ec.edu.uce.fq.pasantias.revision.DecisionRevision;
import ec.edu.uce.fq.pasantias.revision.Expediente;
import ec.edu.uce.fq.pasantias.revision.RevisarSolicitud;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** T06, T08, T09 y T10 sobre PostgreSQL: el ciclo de las evidencias (SPEC-015). */
class EvidenciasIntegrationTest extends JpaIntegrationTestSupport {

    private static final String INFORME = "Informe final de la pasantía";
    private static final String CERTIFICADO = "Certificado de cumplimiento de la entidad receptora";
    private static final String OBSERVACION = "El informe no tiene la firma del tutor empresarial.";

    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private EditarBorrador editarBorrador;
    @Autowired private EnviarEtapa enviar;
    @Autowired private RevisarSolicitud revisar;
    @Autowired private ConsultaExpediente expedientes;
    @Autowired private BandejaSolicitudes bandeja;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID cuenta;
    private UUID secretaria;
    private UUID tramite;

    @BeforeEach
    void prepararTramiteAprobado() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        tramite = escenario.borradorDe(cuenta);
        escenario.marcarAprobado(tramite, secretaria);
    }

    @Test
    void unTramiteAprobadoSoloAdmiteEvidencias() {
        DetalleTramite aprobado = detalle();
        assertThat(aprobado.editable()).isFalse();
        assertThat(aprobado.etapaEditable()).isEqualTo(Etapa.EVIDENCIAS);
        assertThat(aprobado.faltantesParaEnviar()).containsExactly(INFORME, CERTIFICADO);

        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, tramite, aprobado.version(),
                new DatosBorrador(aprobado.entidad(), "Otro tutor", null, aprobado.fechaInicio(), aprobado.fechaFin(),
                    aprobado.horas())))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
        assertThatThrownBy(() -> enviar.ejecutar(cuenta, tramite, Etapa.SOLICITUD, aprobado.version()))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
    }

    @Test
    void unBorradorNoPuedeEnviarEvidencias() {
        UUID borrador = escenario.borradorDe(escenario.nuevoEstudiante());
        UUID dueno = jdbc.queryForObject("""
            select s.usuario_id from pasantia p join estudiante s on s.id = p.estudiante_id where p.id = ?
            """, UUID.class, borrador);

        assertThatThrownBy(() -> enviar.ejecutar(dueno, borrador, Etapa.EVIDENCIAS, 0))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
    }

    @Test
    void enviarEvidenciasIncompletasNoCambiaElEstado() {
        long version = detalle().version();

        assertThatThrownBy(() -> enviar.ejecutar(cuenta, tramite, Etapa.EVIDENCIAS, version))
            .isInstanceOfSatisfying(SolicitudIncompletaException.class, error -> {
                assertThat(error.getFaltantes()).containsExactly(INFORME, CERTIFICADO);
                assertThat(error.getMessage()).contains("evidencias");
            });
        assertThat(estado()).isEqualTo("APROBADA");
    }

    @Test
    void lasEvidenciasNoDependenDelPeriodoActivo() {
        escenario.subirObligatorios(tramite, Etapa.EVIDENCIAS);
        escenario.desactivarPeriodo();

        DetalleTramite enviado = enviar.ejecutar(cuenta, tramite, Etapa.EVIDENCIAS, detalle().version());

        assertThat(enviado.estado()).isEqualTo("EVIDENCIAS_ENVIADAS");
    }

    @Test
    void cicloDeEvidenciasConObservacionYAprobacion() {
        escenario.subirObligatorios(tramite, Etapa.EVIDENCIAS);

        DetalleTramite enviado = enviar.ejecutar(cuenta, tramite, Etapa.EVIDENCIAS, detalle().version());
        assertThat(enviado.estado()).isEqualTo("EVIDENCIAS_ENVIADAS");
        assertThat(enviado.etapaEditable()).isNull();
        assertThat(enviado.faltantesParaEnviar()).isEmpty();
        assertThat(jdbc.queryForObject("select evidencias_enviadas_en is not null from pasantia where id = ?",
            Boolean.class, tramite)).isTrue();
        assertThat(bandeja.pendientes(BandejaSolicitudes.Filtro.TODAS, 0, 50).solicitudes())
            .filteredOn(pendiente -> pendiente.id().equals(tramite))
            .singleElement()
            .satisfies(pendiente -> assertThat(pendiente.tarea()).isEqualTo(Tarea.REVISAR_EVIDENCIAS));

        Expediente observado = revisar.ejecutar(secretaria, tramite, enviado.version(), DecisionRevision.OBSERVADO,
            OBSERVACION);
        assertThat(observado.tramite().estado()).isEqualTo("EVIDENCIAS_OBSERVADAS");
        assertThat(observado.etapaEnRevision()).isNull();
        assertThat(observado.revisiones()).anySatisfy(revision -> {
            assertThat(revision.etapa()).isEqualTo("EVIDENCIAS");
            assertThat(revision.decision()).isEqualTo("OBSERVADO");
        });
        DetalleTramite paraCorregir = detalle();
        assertThat(paraCorregir.observacion()).isEqualTo(OBSERVACION);
        assertThat(paraCorregir.etapaEditable()).isEqualTo(Etapa.EVIDENCIAS);

        DetalleTramite reenviado = enviar.ejecutar(cuenta, tramite, Etapa.EVIDENCIAS, paraCorregir.version());
        assertThat(reenviado.estado()).isEqualTo("EVIDENCIAS_ENVIADAS");
        assertThat(reenviado.observacion()).isNull();

        Expediente aprobado = revisar.ejecutar(secretaria, tramite, reenviado.version(), DecisionRevision.APROBADO,
            null);
        assertThat(aprobado.tramite().estado()).isEqualTo("EVIDENCIAS_APROBADAS");
        // Todas las filas de la transacción comparten la fecha: se compara el conjunto, no el orden.
        assertThat(acciones()).containsExactlyInAnyOrder(
            "ENVIAR_EVIDENCIAS", "OBSERVAR_EVIDENCIAS", "REENVIAR_EVIDENCIAS", "APROBAR_EVIDENCIAS");
    }

    @Test
    void elExpedienteMuestraLasEvidenciasSoloDesdeLaEtapaDeEvidencias() {
        UUID enSolicitud = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.marcarEnviado(enSolicitud);
        Expediente solicitud = expedientes.buscar(enSolicitud);
        assertThat(solicitud.etapaEnRevision()).isEqualTo(Etapa.SOLICITUD);
        assertThat(solicitud.evidencias()).isEmpty();

        escenario.subirObligatorios(tramite, Etapa.EVIDENCIAS);
        enviar.ejecutar(cuenta, tramite, Etapa.EVIDENCIAS, detalle().version());
        Expediente evidencias = expedientes.buscar(tramite);
        assertThat(evidencias.etapaEnRevision()).isEqualTo(Etapa.EVIDENCIAS);
        assertThat(evidencias.evidencias()).hasSize(3)
            .filteredOn(requisito -> requisito.obligatorio())
            .allSatisfy(requisito -> assertThat(requisito.documento()).isNotNull());
        assertThat(evidencias.documentos()).isNotEmpty();
    }

    private DetalleTramite detalle() {
        return consulta.buscar(cuenta, tramite).orElseThrow();
    }

    private String estado() {
        return jdbc.queryForObject("select estado from pasantia where id = ?", String.class, tramite);
    }

    private List<String> acciones() {
        return jdbc.queryForList("select accion from auditoria where entidad_id = ? and accion like '%EVIDENCIAS'",
            String.class, tramite);
    }
}
