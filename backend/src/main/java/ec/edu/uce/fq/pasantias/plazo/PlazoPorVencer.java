package ec.edu.uce.fq.pasantias.plazo;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Al trámite observado le quedan pocos días para corregirse (SPEC-020). */
public record PlazoPorVencer(UUID tramite, OffsetDateTime plazo) {}
