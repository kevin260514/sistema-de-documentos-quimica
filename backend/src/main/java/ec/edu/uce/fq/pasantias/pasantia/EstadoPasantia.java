package ec.edu.uce.fq.pasantias.pasantia;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Maquina de estados del tramite de pasantia.
 * Es la unica fuente de verdad: el frontend nunca decide transiciones.
 * Debe coincidir con el CHECK de la columna pasantia.estado (migracion V1).
 */
public enum EstadoPasantia {
    BORRADOR,
    ENVIADA,
    OBSERVADA,
    APROBADA,
    EVIDENCIAS_ENVIADAS,
    EVIDENCIAS_OBSERVADAS,
    EVIDENCIAS_APROBADAS,
    AVAL_PENDIENTE_FIRMA,
    FINALIZADA,
    VENCIDA,
    /** El estudiante desistió o Secretaría lo canceló (T17, SPEC-018). */
    CANCELADA;

    /** Estados a los que se puede llegar desde este. */
    public Set<EstadoPasantia> siguientes() {
        return switch (this) {
            case BORRADOR -> EnumSet.of(ENVIADA, CANCELADA);
            case ENVIADA -> EnumSet.of(APROBADA, OBSERVADA, CANCELADA);
            case OBSERVADA -> EnumSet.of(ENVIADA, VENCIDA, CANCELADA);
            case APROBADA -> EnumSet.of(EVIDENCIAS_ENVIADAS, CANCELADA);
            case EVIDENCIAS_ENVIADAS -> EnumSet.of(EVIDENCIAS_APROBADAS, EVIDENCIAS_OBSERVADAS);
            case EVIDENCIAS_OBSERVADAS -> EnumSet.of(EVIDENCIAS_ENVIADAS, VENCIDA, CANCELADA);
            case EVIDENCIAS_APROBADAS -> EnumSet.of(AVAL_PENDIENTE_FIRMA);
            // Si el subdecano rechaza el aval, vuelve al secretario (RN27).
            case AVAL_PENDIENTE_FIRMA -> EnumSet.of(FINALIZADA, EVIDENCIAS_APROBADAS);
            case FINALIZADA, VENCIDA, CANCELADA -> EnumSet.noneOf(EstadoPasantia.class);
        };
    }

    public boolean puedePasarA(EstadoPasantia destino) {
        return siguientes().contains(destino);
    }

    /** Lanza {@link TransicionInvalidaException} si la transicion no esta permitida. */
    public void validarTransicion(EstadoPasantia destino) {
        if (!puedePasarA(destino)) {
            throw new TransicionInvalidaException(this, destino);
        }
    }

    /** Etapa que el estudiante prepara o corrige en este estado (SPEC-014, SPEC-015). */
    public Optional<Etapa> etapaEditable() {
        return Arrays.stream(Etapa.values())
            .filter(etapa -> this == etapa.inicial() || this == etapa.observada())
            .findFirst();
    }

    /** Secretaría observó una etapa y el estudiante tiene un plazo para corregirla (SPEC-020). */
    public boolean esperaCorreccion() {
        return Arrays.stream(Etapa.values()).anyMatch(etapa -> this == etapa.observada());
    }

    /** Etapa que Secretaría puede aprobar u observar en este estado. */
    public Optional<Etapa> etapaEnRevision() {
        return Arrays.stream(Etapa.values()).filter(etapa -> this == etapa.enviada()).findFirst();
    }

    /**
     * T17: se cancela mientras nadie tiene pendiente decidir sobre el trámite. Con las evidencias en revisión o el aval
     * en firma, primero se resuelve eso.
     */
    public boolean admiteCancelacion() {
        return puedePasarA(CANCELADA);
    }

    public boolean esFinal() {
        return siguientes().isEmpty();
    }
}
