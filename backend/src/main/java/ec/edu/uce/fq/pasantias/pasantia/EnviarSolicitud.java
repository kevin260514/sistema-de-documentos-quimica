package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Transición T01: el estudiante envía su borrador completo a Secretaría (SPEC-011). */
@Service
public class EnviarSolicitud {

    private final JdbcClient jdbc;
    private final BloqueoBorrador bloqueo;
    private final RequisitosEnvio requisitos;
    private final AuditoriaTramites auditoria;
    private final ConsultaDetalleTramite consulta;

    public EnviarSolicitud(JdbcClient jdbc, BloqueoBorrador bloqueo, RequisitosEnvio requisitos,
                           AuditoriaTramites auditoria, ConsultaDetalleTramite consulta) {
        this.jdbc = jdbc;
        this.bloqueo = bloqueo;
        this.requisitos = requisitos;
        this.auditoria = auditoria;
        this.consulta = consulta;
    }

    @Transactional
    public DetalleTramite ejecutar(UUID usuario, UUID tramite, long version) {
        bloqueo.bloquear(usuario, tramite, version);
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
        auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, Accion.ENVIAR_SOLICITUD, tramite);
        return consulta.buscar(usuario, tramite).orElseThrow();
    }
}
