package ec.edu.uce.fq.pasantias.common;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Escritura única en la auditoría de solo inserción (RN30): quién, con qué rol, qué acción y sobre qué.
 * Exige la transacción del cambio auditado, para que ambos se guarden o ninguno.
 */
@Component
public class RegistroAuditoria {

    public enum Entidad { PASANTIA, CARRERA, PERIODO_ACADEMICO, ESTUDIANTE }

    private final JdbcClient jdbc;

    public RegistroAuditoria(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(UUID actor, Enum<?> rolEfectivo, Enum<?> accion, Entidad entidad, UUID entidadId) {
        jdbc.sql("""
                INSERT INTO auditoria (id, usuario_id, accion, entidad, entidad_id, rol_efectivo)
                VALUES (gen_random_uuid(), :actor, :accion, :entidad, :entidadId, :rol)
                """)
            .param("actor", actor)
            .param("accion", accion.name())
            .param("entidad", entidad.name())
            .param("entidadId", entidadId)
            .param("rol", rolEfectivo.name())
            .update();
    }
}
