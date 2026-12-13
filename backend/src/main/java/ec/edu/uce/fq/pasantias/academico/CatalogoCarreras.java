package ec.edu.uce.fq.pasantias.academico;

import static ec.edu.uce.fq.pasantias.pasantia.Textos.normalizar;

import ec.edu.uce.fq.pasantias.common.RegistroAuditoria;
import ec.edu.uce.fq.pasantias.common.RegistroAuditoria.Entidad;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Carreras de la facultad (SPEC-013). No se eliminan: las fichas y los trámites las referencian. */
@Service
public class CatalogoCarreras {

    private static final String NOMBRE_REPETIDO = "Ya existe una carrera con ese nombre.";

    private final JdbcClient jdbc;
    private final RegistroAuditoria auditoria;

    public CatalogoCarreras(JdbcClient jdbc, RegistroAuditoria auditoria) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
    }

    public List<Carrera> listar() {
        return jdbc.sql("SELECT id, nombre FROM carrera ORDER BY nombre")
            .query(Carrera.class)
            .list();
    }

    @Transactional
    public Carrera crear(UUID administrador, String nombre) {
        Carrera carrera = new Carrera(UUID.randomUUID(), normalizar(nombre));
        try {
            jdbc.sql("INSERT INTO carrera (id, nombre) VALUES (:id, :nombre)")
                .param("id", carrera.id())
                .param("nombre", carrera.nombre())
                .update();
        } catch (DuplicateKeyException error) {
            throw new ConflictoAcademicoException(NOMBRE_REPETIDO);
        }
        auditoria.registrar(administrador, Rol.ADMIN, AccionAcademica.CREAR_CARRERA, Entidad.CARRERA, carrera.id());
        return carrera;
    }

    @Transactional
    public Carrera renombrar(UUID administrador, UUID id, String nombre) {
        Carrera carrera = new Carrera(id, normalizar(nombre));
        int filas;
        try {
            filas = jdbc.sql("UPDATE carrera SET nombre = :nombre WHERE id = :id")
                .param("id", id)
                .param("nombre", carrera.nombre())
                .update();
        } catch (DuplicateKeyException error) {
            throw new ConflictoAcademicoException(NOMBRE_REPETIDO);
        }
        if (filas == 0) {
            throw new DatoAcademicoNoEncontradoException("No encontramos esa carrera.");
        }
        auditoria.registrar(administrador, Rol.ADMIN, AccionAcademica.RENOMBRAR_CARRERA, Entidad.CARRERA, id);
        return carrera;
    }
}
