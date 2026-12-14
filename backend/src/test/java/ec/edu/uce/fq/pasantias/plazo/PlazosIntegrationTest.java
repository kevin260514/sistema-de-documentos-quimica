package ec.edu.uce.fq.pasantias.plazo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.CancelarTramite;
import ec.edu.uce.fq.pasantias.pasantia.ConsultaDetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.CrearBorrador;
import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EnviarEtapa;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.DecisionRevision;
import ec.edu.uce.fq.pasantias.revision.RevisarSolicitud;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** SPEC-020 sobre PostgreSQL: plazo para corregir, aviso previo y vencimiento (T05, T11). */
class PlazosIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private PlazosDeCorreccion plazos;
    @Autowired private RevisarSolicitud revisar;
    @Autowired private EnviarEtapa enviar;
    @Autowired private CancelarTramite cancelar;
    @Autowired private CrearBorrador crearBorrador;
    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID secretaria;
    private UUID tramite;

    @BeforeEach
    void observarSolicitud() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        tramite = escenario.borradorDe(estudiante);
        escenario.marcarEnviado(tramite);
        revisar.ejecutar(secretaria, tramite, 0, DecisionRevision.OBSERVADO, "Falta la firma del tutor.");
    }

    @Test
    void observarAbreUnPlazoDeQuinceDiasQueVeElEstudiante() {
        OffsetDateTime plazo = detalle().plazoCorreccion();

        assertThat(Duration.between(OffsetDateTime.now(), plazo)).isBetween(Duration.ofDays(15).minusMinutes(5),
            Duration.ofDays(15).plusMinutes(5));
    }

    @Test
    void avisaUnaSolaVezCuandoQuedanTresDiasOMenos() {
        moverPlazo("4 days");
        plazos.avisarProximos();
        assertThat(avisos()).doesNotContain("Plazo por vencer");

        moverPlazo("2 days");
        plazos.avisarProximos();
        plazos.avisarProximos();

        assertThat(avisos()).containsOnlyOnce("Plazo por vencer");
        assertThat(detalle().estado()).isEqualTo("OBSERVADA");
    }

    @Test
    void alCumplirseElPlazoVenceAvisaYPermiteEmpezarOtroTramite() {
        moverPlazo("-1 minute");

        plazos.vencerCumplidos();

        DetalleTramite vencido = detalle();
        assertThat(vencido.estado()).isEqualTo("VENCIDA");
        assertThat(vencido.plazoCorreccion()).isBefore(OffsetDateTime.now());
        assertThat(vencido.cancelable()).isFalse();
        assertThat(avisos()).contains("Trámite vencido");
        Map<String, Object> auditoria = jdbc.queryForMap("""
            select usuario_id, rol_efectivo from auditoria where entidad_id = ? and accion = 'VENCER_TRAMITE'
            """, tramite);
        assertThat(auditoria).containsEntry("rol_efectivo", "SISTEMA").containsEntry("usuario_id", null);
        assertThat(crearBorrador.ejecutar(estudiante)).isPresent();
    }

    @Test
    void lasEvidenciasObservadasTambienVencen() {
        UUID otro = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.marcarEvidenciasEnviadas(otro, secretaria);
        revisar.ejecutar(secretaria, otro, 0, DecisionRevision.OBSERVADO, "Falta el informe final.");
        jdbc.update("update pasantia set plazo_correccion = now() - interval '1 minute' where id = ?", otro);

        plazos.vencerCumplidos();

        assertThat(jdbc.queryForObject("select estado from pasantia where id = ?", String.class, otro))
            .isEqualTo("VENCIDA");
    }

    @Test
    void reenviarATiempoCierraElPlazoYReenviarTardeSeRechaza() {
        long version = detalle().version();
        moverPlazo("-1 minute");

        assertThatThrownBy(() -> enviar.ejecutar(estudiante, tramite, Etapa.SOLICITUD, version))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.PLAZO_VENCIDO));
        assertThat(detalle().estado()).isEqualTo("OBSERVADA");

        moverPlazo("1 day");
        DetalleTramite reenviado = enviar.ejecutar(estudiante, tramite, Etapa.SOLICITUD, version);

        assertThat(reenviado.estado()).isEqualTo("ENVIADA");
        assertThat(reenviado.plazoCorreccion()).isNull();
    }

    @Test
    void cancelarUnTramiteObservadoCierraSuPlazo() {
        cancelar.porEstudiante(estudiante, tramite, detalle().version(), "Ya no haré la pasantía.");

        assertThat(detalle().plazoCorreccion()).isNull();
    }

    private void moverPlazo(String desdeAhora) {
        jdbc.update("update pasantia set plazo_correccion = now() + cast(? as interval) where id = ?", desdeAhora,
            tramite);
    }

    private DetalleTramite detalle() {
        return consulta.buscar(estudiante, tramite).orElseThrow();
    }

    private List<String> avisos() {
        return jdbc.queryForList("select asunto from notificacion where usuario_id = ? and pasantia_id = ?",
            String.class, estudiante, tramite);
    }
}
