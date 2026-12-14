package ec.edu.uce.fq.pasantias.aval;

import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Un aval del trámite y cómo terminó: {@code resueltoEn} y {@code motivo} son {@code null} mientras está en firma. */
public record AvalEmitido(
    UUID id,
    String numero,
    EstadoAval estado,
    OffsetDateTime generadoEn,
    OffsetDateTime resueltoEn,
    String motivo
) {}
