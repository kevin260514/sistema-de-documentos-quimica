package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Guarda los datos del borrador de su dueño con bloqueo optimista por {@code version} (SPEC-009). */
@Service
public class EditarBorrador {

    private final JdbcClient jdbc;
    private final ConsultaDetalleTramite consulta;
    private final AuditoriaTramites auditoria;

    public EditarBorrador(JdbcClient jdbc, ConsultaDetalleTramite consulta, AuditoriaTramites auditoria) {
        this.jdbc = jdbc;
        this.consulta = consulta;
        this.auditoria = auditoria;
    }

    @Transactional
    public DetalleTramite ejecutar(UUID usuario, UUID tramite, long version, DatosBorrador datos) {
        BorradorGuardado actual = bloquear(usuario, tramite);
        if (actual.estado() != EstadoPasantia.BORRADOR) {
            throw new EdicionRechazadaException(Motivo.TRAMITE_NO_EDITABLE);
        }
        if (actual.version() != version) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }

        UUID entidad = datos.entidad() == null ? null : registrarEntidad(datos.entidad());
        if (!actual.coincideCon(entidad, datos)) {
            actualizar(tramite, entidad, datos);
            auditoria.registrarAccionDeEstudiante(usuario, Accion.EDITAR_BORRADOR, tramite);
        }
        return consulta.buscar(usuario, tramite).orElseThrow();
    }

    private BorradorGuardado bloquear(UUID usuario, UUID tramite) {
        return jdbc.sql("""
                SELECT p.estado, p.version, p.entidad_id, p.tutor_empresarial, p.tutor_academico,
                       p.fecha_inicio, p.fecha_fin, p.horas
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                WHERE p.id = :tramite AND s.usuario_id = :usuario
                FOR UPDATE OF p
                """)
            .param("tramite", tramite)
            .param("usuario", usuario)
            .query((rs, fila) -> new BorradorGuardado(
                EstadoPasantia.valueOf(rs.getString("estado")),
                rs.getLong("version"),
                rs.getObject("entidad_id", UUID.class),
                rs.getString("tutor_empresarial"),
                rs.getString("tutor_academico"),
                rs.getObject("fecha_inicio", LocalDate.class),
                rs.getObject("fecha_fin", LocalDate.class),
                rs.getObject("horas", Integer.class)))
            .optional()
            .orElseThrow(TramiteNoEncontradoException::new);
    }

    /** Reutiliza la entidad con el mismo RUC sin modificarla; si no existe, la crea con los datos recibidos. */
    private UUID registrarEntidad(EntidadReceptora entidad) {
        jdbc.sql("""
                INSERT INTO entidad_receptora
                    (id, ruc, nombre, direccion, contacto_nombre, contacto_correo, contacto_telefono)
                VALUES (gen_random_uuid(), :ruc, :nombre, :direccion, :contactoNombre, :contactoCorreo,
                        :contactoTelefono)
                ON CONFLICT (ruc) DO NOTHING
                """)
            .param("ruc", entidad.ruc())
            .param("nombre", entidad.nombre())
            .param("direccion", entidad.direccion())
            .param("contactoNombre", entidad.contactoNombre())
            .param("contactoCorreo", entidad.contactoCorreo())
            .param("contactoTelefono", entidad.contactoTelefono())
            .update();
        return jdbc.sql("SELECT id FROM entidad_receptora WHERE ruc = :ruc")
            .param("ruc", entidad.ruc())
            .query(UUID.class)
            .single();
    }

    private void actualizar(UUID tramite, UUID entidad, DatosBorrador datos) {
        jdbc.sql("""
                UPDATE pasantia
                SET entidad_id = :entidad, tutor_empresarial = :tutorEmpresarial, tutor_academico = :tutorAcademico,
                    fecha_inicio = :fechaInicio, fecha_fin = :fechaFin, horas = :horas,
                    version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("entidad", entidad)
            .param("tutorEmpresarial", datos.tutorEmpresarial())
            .param("tutorAcademico", datos.tutorAcademico())
            .param("fechaInicio", datos.fechaInicio())
            .param("fechaFin", datos.fechaFin())
            .param("horas", datos.horas())
            .param("tramite", tramite)
            .update();
    }

    private record BorradorGuardado(
        EstadoPasantia estado,
        long version,
        UUID entidad,
        String tutorEmpresarial,
        String tutorAcademico,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        Integer horas
    ) {
        boolean coincideCon(UUID otraEntidad, DatosBorrador datos) {
            return Objects.equals(entidad, otraEntidad)
                && Objects.equals(tutorEmpresarial, datos.tutorEmpresarial())
                && Objects.equals(tutorAcademico, datos.tutorAcademico())
                && Objects.equals(fechaInicio, datos.fechaInicio())
                && Objects.equals(fechaFin, datos.fechaFin())
                && Objects.equals(horas, datos.horas());
        }
    }
}
