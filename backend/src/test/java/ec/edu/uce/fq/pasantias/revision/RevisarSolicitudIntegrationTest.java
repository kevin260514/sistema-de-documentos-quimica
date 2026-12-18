package ec.edu.uce.fq.pasantias.revision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.ConsultaMisTramites;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** T02/T03 sobre PostgreSQL: bandeja, decisión, historial, auditoría y conflictos (SPEC-012). */
class RevisarSolicitudIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private RevisarSolicitud revisarSolicitud;
    @Autowired private BandejaSolicitudes bandeja;
    @Autowired private ConsultaMisTramites misTramites;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID secretaria;
    private UUID estudiante;
    private UUID solicitud;

    @BeforeEach
    void prepararSolicitudEnviada() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        estudiante = escenario.nuevoEstudiante();
        solicitud = escenario.borradorDe(estudiante);
        escenario.marcarEnviado(solicitud);
    }

    @Test
    void laBandejaMuestraSoloEnviadasDeLaMasAntiguaALaMasReciente() {
        UUID otroEstudiante = escenario.nuevoEstudiante();
        UUID reciente = escenario.borradorDe(otroEstudiante);
        escenario.marcarEnviado(reciente);
        UUID borrador = escenario.borradorDe(escenario.nuevoEstudiante());
        jdbc.update("update pasantia set enviada_en = now() - interval '2 days' where id = ?", solicitud);

        var ids = bandeja.pendientes(BandejaSolicitudes.Filtro.TODAS, 0, 50).solicitudes().stream().map(BandejaSolicitudes.SolicitudPendiente::id).toList();

        assertThat(ids).containsSubsequence(solicitud, reciente).doesNotContain(borrador);
    }

    @Test
    void aprobarRegistraLaRevisionLaAuditoriaYSaleDeLaBandeja() {
        Expediente expediente = revisarSolicitud.ejecutar(secretaria, solicitud, 0, DecisionRevision.APROBADO, "  ");

        assertThat(expediente.tramite().estado()).isEqualTo("APROBADA");
        assertThat(expediente.tramite().version()).isEqualTo(1);
        assertThat(expediente.revisiones()).singleElement().satisfies(revision -> {
            assertThat(revision.decision()).isEqualTo("APROBADO");
            assertThat(revision.comentario()).isNull();
            assertThat(revision.etapa()).isEqualTo("SOLICITUD");
        });
        assertThat(jdbc.queryForObject("""
            select count(*) from auditoria
            where entidad_id = ? and accion = 'APROBAR_SOLICITUD' and rol_efectivo = 'SECRETARIO' and usuario_id = ?
            """, Integer.class, solicitud, secretaria)).isEqualTo(1);
        assertThat(bandeja.pendientes(BandejaSolicitudes.Filtro.TODAS, 0, 50).solicitudes())
            .noneMatch(pendiente -> pendiente.id().equals(solicitud));
    }

    @Test
    void observarExigeComentarioYElEstudianteLoVe() {
        assertThatThrownBy(() -> revisarSolicitud.ejecutar(secretaria, solicitud, 0, DecisionRevision.OBSERVADO, " "))
            .isInstanceOf(IllegalArgumentException.class);

        revisarSolicitud.ejecutar(secretaria, solicitud, 0, DecisionRevision.OBSERVADO, " Falta la firma del tutor. ");

        assertThat(misTramites.listar(estudiante, 0, 20).tramites()).singleElement().satisfies(tramite -> {
            assertThat(tramite.estado()).isEqualTo("OBSERVADA");
            assertThat(tramite.observacion()).isEqualTo("Falta la firma del tutor.");
        });
    }

    @Test
    void noSeDecideDosVecesNiConUnaVersionAnterior() {
        assertThatThrownBy(() -> revisarSolicitud.ejecutar(secretaria, solicitud, 5, DecisionRevision.APROBADO, null))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.VERSION_DESACTUALIZADA));

        revisarSolicitud.ejecutar(secretaria, solicitud, 0, DecisionRevision.APROBADO, null);

        assertThatThrownBy(() -> revisarSolicitud.ejecutar(secretaria, solicitud, 1, DecisionRevision.OBSERVADO, "Tarde"))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.SOLICITUD_YA_REVISADA));
    }

    @Test
    void losBorradoresNoExistenParaSecretaria() {
        UUID borrador = escenario.borradorDe(escenario.nuevoEstudiante());

        assertThatThrownBy(() -> revisarSolicitud.ejecutar(secretaria, borrador, 0, DecisionRevision.APROBADO, null))
            .isInstanceOf(TramiteNoEncontradoException.class);
        assertThatThrownBy(() -> revisarSolicitud.ejecutar(secretaria, UUID.randomUUID(), 0, DecisionRevision.APROBADO,
                null))
            .isInstanceOf(TramiteNoEncontradoException.class);
    }
}
