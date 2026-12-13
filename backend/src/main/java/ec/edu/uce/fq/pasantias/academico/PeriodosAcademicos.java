package ec.edu.uce.fq.pasantias.academico;

import static ec.edu.uce.fq.pasantias.pasantia.Textos.normalizar;

import ec.edu.uce.fq.pasantias.common.RegistroAuditoria;
import ec.edu.uce.fq.pasantias.common.RegistroAuditoria.Entidad;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Períodos académicos (SPEC-013). Nunca hay dos activos (RN7); el índice ux_periodo_un_activo lo garantiza. */
@Service
public class PeriodosAcademicos {

    private final JdbcClient jdbc;
    private final RegistroAuditoria auditoria;

    public PeriodosAcademicos(JdbcClient jdbc, RegistroAuditoria auditoria) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
    }

    public List<PeriodoAcademico> listar() {
        return jdbc.sql("""
                SELECT id, nombre, fecha_inicio, fecha_fin, activo
                FROM periodo_academico
                ORDER BY fecha_inicio DESC, nombre
                """)
            .query(PeriodoAcademico.class)
            .list();
    }

    /** Se crea inactivo: activarlo es una decisión aparte porque cambia el período de los borradores nuevos. */
    @Transactional
    public PeriodoAcademico crear(UUID administrador, String nombre, LocalDate fechaInicio, LocalDate fechaFin) {
        if (!fechaFin.isAfter(fechaInicio)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la de inicio.");
        }
        var periodo = new PeriodoAcademico(UUID.randomUUID(), normalizar(nombre), fechaInicio, fechaFin, false);
        try {
            jdbc.sql("""
                    INSERT INTO periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
                    VALUES (:id, :nombre, :inicio, :fin, false)
                    """)
                .param("id", periodo.id())
                .param("nombre", periodo.nombre())
                .param("inicio", fechaInicio)
                .param("fin", fechaFin)
                .update();
        } catch (DuplicateKeyException error) {
            throw new ConflictoAcademicoException("Ya existe un período con ese nombre.");
        }
        auditoria.registrar(administrador, Rol.ADMIN, AccionAcademica.CREAR_PERIODO, Entidad.PERIODO_ACADEMICO,
            periodo.id());
        return periodo;
    }

    /** Activar desactiva primero el período vigente, en la misma transacción, para respetar el índice único. */
    @Transactional
    public List<PeriodoAcademico> cambiarActivo(UUID administrador, UUID id, boolean activo) {
        bloquear(id);
        if (activo) {
            jdbc.sql("UPDATE periodo_academico SET activo = false WHERE activo AND id <> :id").param("id", id).update();
        }
        jdbc.sql("UPDATE periodo_academico SET activo = :activo WHERE id = :id")
            .param("activo", activo)
            .param("id", id)
            .update();
        var accion = activo ? AccionAcademica.ACTIVAR_PERIODO : AccionAcademica.DESACTIVAR_PERIODO;
        auditoria.registrar(administrador, Rol.ADMIN, accion, Entidad.PERIODO_ACADEMICO, id);
        return listar();
    }

    /**
     * Bloquea el período pedido y el vigente: dos activaciones simultáneas se ordenan en lugar de chocar
     * contra el índice único.
     */
    private void bloquear(UUID id) {
        List<UUID> bloqueados = jdbc.sql("""
                SELECT id FROM periodo_academico WHERE id = :id OR activo ORDER BY id FOR UPDATE
                """)
            .param("id", id)
            .query(UUID.class)
            .list();
        if (!bloqueados.contains(id)) {
            throw new DatoAcademicoNoEncontradoException("No encontramos ese período.");
        }
    }
}
