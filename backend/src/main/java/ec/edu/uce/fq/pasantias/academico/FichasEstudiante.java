package ec.edu.uce.fq.pasantias.academico;

import ec.edu.uce.fq.pasantias.common.RegistroAuditoria;
import ec.edu.uce.fq.pasantias.common.RegistroAuditoria.Entidad;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ficha académica de las cuentas con rol ESTUDIANTE (SPEC-013). Sin ficha no se puede crear un borrador. */
@Service
public class FichasEstudiante {

    private final JdbcClient jdbc;
    private final RegistroAuditoria auditoria;

    public FichasEstudiante(JdbcClient jdbc, RegistroAuditoria auditoria) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
    }

    /** Vacío si la cuenta aún no tiene ficha o no es de estudiante. */
    public Optional<FichaEstudiante> consultar(UUID usuario) {
        if (!esEstudiante(usuario)) {
            return Optional.empty();
        }
        return jdbc.sql("""
                SELECT e.carrera_id, c.nombre AS carrera, e.nivel
                FROM estudiante e
                JOIN carrera c ON c.id = e.carrera_id
                WHERE e.usuario_id = :usuario
                """)
            .param("usuario", usuario)
            .query((rs, fila) -> new FichaEstudiante(rs.getObject("carrera_id", UUID.class), rs.getString("carrera"),
                rs.getInt("nivel")))
            .optional();
    }

    @Transactional
    public FichaEstudiante guardar(UUID administrador, UUID usuario, UUID carrera, int nivel) {
        if (!esEstudiante(usuario)) {
            throw new ConflictoAcademicoException("La cuenta no tiene el rol Estudiante.");
        }
        UUID ficha = jdbc.sql("""
                INSERT INTO estudiante (id, usuario_id, carrera_id, nivel)
                SELECT gen_random_uuid(), :usuario, c.id, :nivel FROM carrera c WHERE c.id = :carrera
                ON CONFLICT (usuario_id) DO UPDATE SET carrera_id = EXCLUDED.carrera_id, nivel = EXCLUDED.nivel
                RETURNING id
                """)
            .param("usuario", usuario)
            .param("carrera", carrera)
            .param("nivel", nivel)
            .query(UUID.class)
            .optional()
            .orElseThrow(() -> new DatoAcademicoNoEncontradoException("No encontramos esa carrera."));
        auditoria.registrar(administrador, Rol.ADMIN, AccionAcademica.GUARDAR_FICHA_ESTUDIANTE, Entidad.ESTUDIANTE,
            ficha);
        return consultar(usuario).orElseThrow();
    }

    /** Si la cuenta tiene el rol ESTUDIANTE. Una cuenta inexistente termina en 404. */
    private boolean esEstudiante(UUID usuario) {
        Boolean estudiante = jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM usuario_rol WHERE usuario_id = u.id AND rol = 'ESTUDIANTE')
                FROM usuario u
                WHERE u.id = :usuario
                """)
            .param("usuario", usuario)
            .query(Boolean.class)
            .optional()
            .orElseThrow(() -> new DatoAcademicoNoEncontradoException("No encontramos esa cuenta."));
        return estudiante;
    }
}
