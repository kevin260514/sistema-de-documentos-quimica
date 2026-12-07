package ec.edu.uce.fq.pasantias.pasantia;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CrearBorrador {
    private final JdbcClient jdbc;

    public CrearBorrador(JdbcClient jdbc) {
        this.jdbc = jdbc;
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
                    WHERE estado NOT IN ('FINALIZADA', 'VENCIDA')
                    DO NOTHING
                RETURNING id
                """)
            .param("usuario", usuario)
            .query(UUID.class)
            .optional();

        id.ifPresent(pasantia -> jdbc.sql("""
                INSERT INTO auditoria (id, usuario_id, accion, entidad, entidad_id, rol_efectivo)
                VALUES (gen_random_uuid(), :usuario, 'CREAR_BORRADOR', 'PASANTIA', :pasantia, 'ESTUDIANTE')
                """)
            .param("usuario", usuario)
            .param("pasantia", pasantia)
            .update());

        return id;
    }
}
