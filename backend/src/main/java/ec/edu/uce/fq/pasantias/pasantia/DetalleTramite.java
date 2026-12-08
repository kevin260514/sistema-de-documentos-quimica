package ec.edu.uce.fq.pasantias.pasantia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Vista del trámite para su dueño. {@code version} se devuelve al guardar para detectar ediciones concurrentes. */
public record DetalleTramite(
    UUID id,
    String estado,
    boolean editable,
    long version,
    String periodo,
    EntidadReceptora entidad,
    String tutorEmpresarial,
    String tutorAcademico,
    LocalDate fechaInicio,
    LocalDate fechaFin,
    Integer horas,
    OffsetDateTime actualizadoEn
) {}
