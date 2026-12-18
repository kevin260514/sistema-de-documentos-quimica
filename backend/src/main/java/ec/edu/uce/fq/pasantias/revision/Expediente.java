package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.aval.AvalEmitido;
import ec.edu.uce.fq.pasantias.documento.Requisito;
import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Lo que Secretaría necesita para decidir: el trámite, quién lo pide, sus documentos por etapa y su historial.
 * {@code etapaEnRevision} es la etapa que puede decidir ahora ({@code null} si ninguna); {@code evidencias} está
 * vacía mientras el trámite sigue en la etapa de solicitud; {@code avales} va del más reciente al más antiguo;
 * {@code alertas} señala documentos repetidos que conviene revisar antes de decidir (SPEC-021).
 */
public record Expediente(
    DetalleTramite tramite,
    Etapa etapaEnRevision,
    Estudiante estudiante,
    List<Requisito> documentos,
    List<Requisito> evidencias,
    List<RevisionRegistrada> revisiones,
    List<AvalEmitido> avales,
    List<Alerta> alertas
) {
    public record Estudiante(String nombres, String apellidos, String cedula, String correo, String carrera,
                             int nivel) {}

    public record RevisionRegistrada(String etapa, String decision, String comentario, OffsetDateTime fecha,
                                     String revisor) {}

    /** Una señal para revisar antes de decidir: el tipo, para su color, y la frase que la explica. */
    public record Alerta(Tipo tipo, String mensaje) {

        public enum Tipo { MISMO_ARCHIVO, ARCHIVO_DE_OTRO_ESTUDIANTE }
    }
}
