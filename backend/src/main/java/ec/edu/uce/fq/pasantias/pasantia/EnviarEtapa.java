package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envía a Secretaría la etapa editable del trámite con las mismas guardas para todas: T01 y T04 para la solicitud
 * (SPEC-011, SPEC-014), T06 y T10 para las evidencias (SPEC-015).
 */
@Service
public class EnviarEtapa {

    private final JdbcClient jdbc;
    private final BloqueoTramiteEditable bloqueo;
    private final RequisitosEnvio requisitos;
    private final AuditoriaTramites auditoria;
    private final ConsultaDetalleTramite consulta;
    private final ApplicationEventPublisher eventos;

    public EnviarEtapa(JdbcClient jdbc, BloqueoTramiteEditable bloqueo, RequisitosEnvio requisitos,
                       AuditoriaTramites auditoria, ConsultaDetalleTramite consulta,
                       ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.bloqueo = bloqueo;
        this.requisitos = requisitos;
        this.auditoria = auditoria;
        this.consulta = consulta;
        this.eventos = eventos;
    }

    @Transactional
    public DetalleTramite ejecutar(UUID usuario, UUID tramite, Etapa etapa, long version) {
        EstadoPasantia origen = bloqueo.bloquear(usuario, tramite, etapa, version);
        origen.validarTransicion(etapa.enviada());
        List<String> faltantes = requisitos.faltantes(tramite, etapa);
        if (!faltantes.isEmpty()) {
            throw SolicitudIncompletaException.alEnviar(etapa, faltantes);
        }
        // La columna sale de una constante del código, nunca de la petición. El plazo se comprueba en el mismo UPDATE:
        // una corrección que llega tarde no se envía aunque la tarea de vencimientos aún no haya pasado (SPEC-020).
        int enviados = jdbc.sql("""
                UPDATE pasantia
                SET estado = :destino, %s = now(), plazo_correccion = NULL, plazo_avisado_en = NULL,
                    version = version + 1, actualizado_en = now()
                WHERE id = :tramite AND (plazo_correccion IS NULL OR plazo_correccion > now())
                """.formatted(columnaFechaEnvio(etapa)))
            .param("destino", etapa.enviada().name())
            .param("tramite", tramite)
            .update();
        if (enviados == 0) {
            throw new EdicionRechazadaException(EdicionRechazadaException.Motivo.PLAZO_VENCIDO);
        }
        auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, accion(etapa, origen == etapa.observada()), tramite);
        eventos.publishEvent(new TransicionTramite(tramite, origen, etapa.enviada(), RolOperativo.ESTUDIANTE));
        return consulta.buscar(usuario, tramite).orElseThrow();
    }

    private static String columnaFechaEnvio(Etapa etapa) {
        return switch (etapa) {
            case SOLICITUD -> "enviada_en";
            case EVIDENCIAS -> "evidencias_enviadas_en";
        };
    }

    private static Accion accion(Etapa etapa, boolean reenvio) {
        return switch (etapa) {
            case SOLICITUD -> reenvio ? Accion.REENVIAR_SOLICITUD : Accion.ENVIAR_SOLICITUD;
            case EVIDENCIAS -> reenvio ? Accion.REENVIAR_EVIDENCIAS : Accion.ENVIAR_EVIDENCIAS;
        };
    }
}
