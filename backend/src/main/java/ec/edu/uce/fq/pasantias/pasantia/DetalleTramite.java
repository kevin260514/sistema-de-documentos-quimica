package ec.edu.uce.fq.pasantias.pasantia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Vista del trámite para su dueño.
 * <ul>
 *   <li>{@code editable}: el estudiante puede cambiar los datos de la solicitud (borrador u observada).</li>
 *   <li>{@code etapaEditable}: etapa cuyos documentos puede subir y enviar; {@code null} si ninguna.</li>
 *   <li>{@code version}: se devuelve al guardar o enviar para detectar cambios concurrentes.</li>
 *   <li>{@code observacion}: comentario vigente de Secretaría si el trámite está observado.</li>
 *   <li>{@code faltantesParaEnviar}: lo que impide enviar la etapa editable; vacío si no hay ninguna.</li>
 *   <li>{@code cancelable}: el estado admite cancelar el trámite (T17).</li>
 *   <li>{@code cancelacion}: motivo, fecha y origen de la cancelación; {@code null} si no está cancelado.</li>
 *   <li>{@code plazoCorreccion}: hasta cuándo corregir si está observado, o cuándo venció; si no, {@code null}.</li>
 * </ul>
 */
public record DetalleTramite(
    UUID id,
    String estado,
    boolean editable,
    Etapa etapaEditable,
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
    String observacion,
    List<String> faltantesParaEnviar,
    boolean cancelable,
    Cancelacion cancelacion,
    OffsetDateTime plazoCorreccion
) {
    public DetalleTramite {
        faltantesParaEnviar = List.copyOf(faltantesParaEnviar);
    }

    DetalleTramite conFaltantes(List<String> faltantes) {
        return new DetalleTramite(id, estado, editable, etapaEditable, version, periodo, entidad, tutorEmpresarial,
            tutorAcademico, fechaInicio, fechaFin, horas, enviadaEn, actualizadoEn, observacion, faltantes, cancelable,
            cancelacion, plazoCorreccion);
    }

    /** {@code porSecretaria}: la canceló Secretaría y no el propio estudiante. */
    public record Cancelacion(String motivo, OffsetDateTime canceladaEn, boolean porSecretaria) {}
}
