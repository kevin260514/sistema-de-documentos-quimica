package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;

/**
 * Decisión de Secretaría sobre la etapa en revisión: T02/T03 para la solicitud y T08/T09 para las evidencias.
 * Coincide con revision.decision.
 */
public enum DecisionRevision {
    APROBADO,
    OBSERVADO;

    public EstadoPasantia destino(Etapa etapa) {
        return this == APROBADO ? etapa.aprobada() : etapa.observada();
    }

    public Accion accion(Etapa etapa) {
        return switch (etapa) {
            case SOLICITUD -> this == APROBADO ? Accion.APROBAR_SOLICITUD : Accion.OBSERVAR_SOLICITUD;
            case EVIDENCIAS -> this == APROBADO ? Accion.APROBAR_EVIDENCIAS : Accion.OBSERVAR_EVIDENCIAS;
        };
    }

    /** RN12: una observación sin comentario no le dice al estudiante qué corregir. */
    public boolean exigeComentario() {
        return this == OBSERVADO;
    }
}
