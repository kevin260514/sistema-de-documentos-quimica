package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el borrador del estudiante en el período activo, si no tiene otro trámite activo (RN6). El predicado del
 * ON CONFLICT debe ser el mismo del índice parcial {@code ux_pasantia_una_activa} (V17); si no, PostgreSQL no
 * encuentra el índice y la inserción falla.
 */
@Service
public class CrearBorrador {
    private final JdbcClient jdbc;
    private final AuditoriaTramites auditoria;

    public CrearBorrador(JdbcClient jdbc, AuditoriaTramites auditoria) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
    }

    @Transactional
    public Optional<UUID> ejecutar(UUID usuario) {
        var id = jdbc.sql("""
                INSERT INTO pasantia (id, estudiante_id, periodo_id, estado)
                SELECT gen_random_uuid(), e.id, pa.id, 'BORRADOR'
                FROM estudiante e
                CROSS JOIN periodo_academico pa
                WHERE e.usuario_id = :usuario AND pa.activo
                ON CONFLICT (estudiante_id)
                    WHERE estado NOT IN ('FINALIZADA', 'VENCIDA', 'CANCELADA')
                    DO NOTHING
                RETURNING id
                """)
            .param("usuario", usuario)
            .query(UUID.class)
            .optional();

        id.ifPresent(pasantia -> auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, Accion.CREAR_BORRADOR, pasantia));

        return id;
    }
}
