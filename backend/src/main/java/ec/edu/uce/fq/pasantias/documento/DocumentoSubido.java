package ec.edu.uce.fq.pasantias.documento;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Versión de un documento del trámite. No expone la ruta de almacenamiento ni el hash. */
public record DocumentoSubido(UUID id, String nombreOriginal, long tamanoBytes, int version, OffsetDateTime subidoEn) {}
