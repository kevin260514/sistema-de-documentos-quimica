package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.documento.Requisito;
import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite;
import java.time.OffsetDateTime;
import java.util.List;

/** Lo que Secretaría necesita para decidir: el trámite, quién lo pide, sus documentos y su historial de revisiones. */
public record Expediente(
    DetalleTramite tramite,
    Estudiante estudiante,
    List<Requisito> documentos,
    List<RevisionRegistrada> revisiones
) {
    public record Estudiante(String nombres, String apellidos, String cedula, String correo, String carrera,
                             int nivel) {}

    public record RevisionRegistrada(String etapa, String decision, String comentario, OffsetDateTime fecha,
                                     String revisor) {}
}
