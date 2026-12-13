package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transiciones T01 (envío del borrador, SPEC-011) y T04 (reenvío tras una observación, SPEC-014):
 * mismas guardas, distinta acción auditada.
 */
@Service
public class EnviarSolicitud {

    private final JdbcClient jdbc;
    private final BloqueoTramiteEditable bloqueo;
    private final RequisitosEnvio requisitos;
    private final AuditoriaTramites auditoria;
    private final ConsultaDetalleTramite consulta;

    public EnviarSolicitud(JdbcClient jdbc, BloqueoTramiteEditable bloqueo, RequisitosEnvio requisitos,
                           AuditoriaTramites auditoria, ConsultaDetalleTramite consulta) {
        this.jdbc = jdbc;
        this.bloqueo = bloqueo;
        this.requisitos = requisitos;
        this.auditoria = auditoria;
        this.consulta = consulta;
    }

    @Transactional
    public DetalleTramite ejecutar(UUID usuario, UUID tramite, long version) {
        EstadoPasantia origen = bloqueo.bloquear(usuario, tramite, version);
        origen.validarTransicion(EstadoPasantia.ENVIADA);
        List<String> faltantes = requisitos.faltantes(tramite);
        if (!faltantes.isEmpty()) {
            throw new SolicitudIncompletaException(faltantes);
        }
        jdbc.sql("""
                UPDATE pasantia
                SET estado = 'ENVIADA', enviada_en = now(), version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("tramite", tramite)
            .update();
        Accion accion = origen == EstadoPasantia.OBSERVADA ? Accion.REENVIAR_SOLICITUD : Accion.ENVIAR_SOLICITUD;
        auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, accion, tramite);
        return consulta.buscar(usuario, tramite).orElseThrow();
    }
}
