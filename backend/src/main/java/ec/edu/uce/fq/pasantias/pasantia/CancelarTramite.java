package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T17 (SPEC-018): el estudiante desiste de su trámite o Secretaría lo cancela. CANCELADA es final y deja al
 * estudiante libre para empezar otro trámite (RN6).
 */
@Service
public class CancelarTramite {

    private static final Set<EstadoPasantia> CANCELABLES = Arrays.stream(EstadoPasantia.values())
        .filter(EstadoPasantia::admiteCancelacion)
        .collect(Collectors.toUnmodifiableSet());

    private final JdbcClient jdbc;
    private final BloqueoTramiteEditable bloqueoPropio;
    private final GestionTramite gestion;
    private final AuditoriaTramites auditoria;
    private final ConsultaDetalleTramite consulta;
    private final ApplicationEventPublisher eventos;

    public CancelarTramite(JdbcClient jdbc, BloqueoTramiteEditable bloqueoPropio, GestionTramite gestion,
                           AuditoriaTramites auditoria, ConsultaDetalleTramite consulta,
                           ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.bloqueoPropio = bloqueoPropio;
        this.gestion = gestion;
        this.auditoria = auditoria;
        this.consulta = consulta;
        this.eventos = eventos;
    }

    @Transactional
    public DetalleTramite porEstudiante(UUID estudiante, UUID tramite, long version, String motivo) {
        String texto = exigirMotivo(motivo);
        EstadoPasantia origen = bloqueoPropio.bloquearPropio(estudiante, tramite, version);
        if (!origen.admiteCancelacion()) {
            throw new EdicionRechazadaException(Motivo.TRAMITE_NO_CANCELABLE);
        }
        cancelar(estudiante, RolOperativo.ESTUDIANTE, tramite, origen, texto);
        return consulta.buscar(estudiante, tramite).orElseThrow();
    }

    /** Solo sobre trámites enviados alguna vez: un borrador es privado del estudiante y no se encuentra. */
    @Transactional
    public void porSecretaria(UUID secretario, UUID tramite, long version, String motivo) {
        String texto = exigirMotivo(motivo);
        EstadoPasantia origen = gestion.bloquear(tramite, version, CANCELABLES, Motivo.TRAMITE_NO_CANCELABLE);
        cancelar(secretario, RolOperativo.SECRETARIO, tramite, origen, texto);
    }

    private void cancelar(UUID usuario, RolOperativo rol, UUID tramite, EstadoPasantia origen, String motivo) {
        jdbc.sql("""
                UPDATE pasantia
                SET estado = 'CANCELADA', cancelada_en = now(), cancelada_por = :usuario, motivo_cancelacion = :motivo,
                    plazo_correccion = NULL, plazo_avisado_en = NULL, version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("usuario", usuario)
            .param("motivo", motivo)
            .param("tramite", tramite)
            .update();
        auditoria.registrar(usuario, rol, Accion.CANCELAR_TRAMITE, tramite);
        eventos.publishEvent(new TransicionTramite(tramite, origen, EstadoPasantia.CANCELADA, rol));
    }

    private static String exigirMotivo(String motivo) {
        String texto = Textos.normalizar(motivo);
        if (texto == null) {
            throw new IllegalArgumentException("Escribe el motivo de la cancelación.");
        }
        return texto;
    }
}
