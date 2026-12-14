package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarda los datos del trámite editable de su dueño, rechazando versiones desactualizadas (SPEC-009). Un borrador
 * admite datos incompletos; un trámite observado debe conservar los obligatorios (SPEC-014).
 */
@Service
public class EditarBorrador {

    private final JdbcClient jdbc;
    private final BloqueoTramiteEditable bloqueo;
    private final ConsultaDetalleTramite consulta;
    private final AuditoriaTramites auditoria;

    public EditarBorrador(JdbcClient jdbc, BloqueoTramiteEditable bloqueo, ConsultaDetalleTramite consulta,
                          AuditoriaTramites auditoria) {
        this.jdbc = jdbc;
        this.bloqueo = bloqueo;
        this.consulta = consulta;
        this.auditoria = auditoria;
    }

    @Transactional
    public DetalleTramite ejecutar(UUID usuario, UUID tramite, long version, DatosBorrador datos) {
        EstadoPasantia estado = bloqueo.bloquear(usuario, tramite, Etapa.SOLICITUD, version);
        exigirDatosObligatorios(estado, datos);
        BorradorGuardado actual = leerDatos(tramite);

        UUID entidad = datos.entidad() == null ? null : registrarEntidad(datos.entidad());
        if (!actual.coincideCon(entidad, datos)) {
            actualizar(tramite, entidad, datos);
            auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, Accion.EDITAR_BORRADOR, tramite);
        }
        return consulta.buscar(usuario, tramite).orElseThrow();
    }

    private static void exigirDatosObligatorios(EstadoPasantia estado, DatosBorrador datos) {
        if (estado == EstadoPasantia.BORRADOR) {
            return;
        }
        List<String> faltantes = RequisitosEnvio.datosFaltantes(datos);
        if (!faltantes.isEmpty()) {
            throw SolicitudIncompletaException.alCorregir(faltantes);
        }
    }

    private BorradorGuardado leerDatos(UUID tramite) {
        return jdbc.sql("""
                SELECT entidad_id, tutor_empresarial, tutor_academico, fecha_inicio, fecha_fin, horas
                FROM pasantia
                WHERE id = :tramite
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new BorradorGuardado(
                rs.getObject("entidad_id", UUID.class),
                rs.getString("tutor_empresarial"),
                rs.getString("tutor_academico"),
                rs.getObject("fecha_inicio", LocalDate.class),
                rs.getObject("fecha_fin", LocalDate.class),
                rs.getObject("horas", Integer.class)))
            .single();
    }

    /** Reutiliza la entidad con la misma identificación sin modificarla; si no existe, la crea con estos datos. */
    private UUID registrarEntidad(EntidadReceptora entidad) {
        jdbc.sql("""
                INSERT INTO entidad_receptora
                    (id, identificacion, nombre, direccion, contacto_nombre, contacto_correo, contacto_telefono)
                VALUES (gen_random_uuid(), :identificacion, :nombre, :direccion, :contactoNombre, :contactoCorreo,
                        :contactoTelefono)
                ON CONFLICT (identificacion) DO NOTHING
                """)
            .param("identificacion", entidad.identificacion())
            .param("nombre", entidad.nombre())
            .param("direccion", entidad.direccion())
            .param("contactoNombre", entidad.contactoNombre())
            .param("contactoCorreo", entidad.contactoCorreo())
            .param("contactoTelefono", entidad.contactoTelefono())
            .update();
        return jdbc.sql("SELECT id FROM entidad_receptora WHERE identificacion = :identificacion")
            .param("identificacion", entidad.identificacion())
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
