package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Registra en la auditoría de solo inserción (RN30) las acciones sobre un trámite y el rol con que se hicieron. */
@Component
public class AuditoriaTramites {

    public enum Accion {
        CREAR_BORRADOR, EDITAR_BORRADOR, SUBIR_DOCUMENTO, ENVIAR_SOLICITUD, APROBAR_SOLICITUD, OBSERVAR_SOLICITUD
    }

    private final JdbcClient jdbc;

    public AuditoriaTramites(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Debe ejecutarse dentro de la transacción que modifica el trámite. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(UUID usuario, RolOperativo rol, Accion accion, UUID tramite) {
        jdbc.sql("""
                INSERT INTO auditoria (id, usuario_id, accion, entidad, entidad_id, rol_efectivo)
                VALUES (gen_random_uuid(), :usuario, :accion, 'PASANTIA', :tramite, :rol)
                """)
            .param("usuario", usuario)
            .param("accion", accion.name())
            .param("rol", rol.name())
            .param("tramite", tramite)
            .update();
    }
}
