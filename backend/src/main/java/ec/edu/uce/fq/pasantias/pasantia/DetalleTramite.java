package ec.edu.uce.fq.pasantias.pasantia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Vista del trámite para su dueño. {@code version} se devuelve al guardar o enviar para detectar cambios
 * concurrentes. {@code faltantesParaEnviar} solo tiene elementos mientras el trámite es un borrador incompleto.
 */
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
    OffsetDateTime enviadaEn,
    OffsetDateTime actualizadoEn,
    List<String> faltantesParaEnviar
) {
    public DetalleTramite {
        faltantesParaEnviar = List.copyOf(faltantesParaEnviar);
    }

    DetalleTramite conFaltantes(List<String> faltantes) {
        return new DetalleTramite(id, estado, editable, version, periodo, entidad, tutorEmpresarial, tutorAcademico,
            fechaInicio, fechaFin, horas, enviadaEn, actualizadoEn, faltantes);
    }
}
