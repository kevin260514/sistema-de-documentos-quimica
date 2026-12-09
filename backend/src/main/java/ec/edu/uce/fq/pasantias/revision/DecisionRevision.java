package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;

/** Decisión de Secretaría sobre una solicitud: T02 (aprobar) o T03 (observar). Coincide con revision.decision. */
public enum DecisionRevision {
    APROBADO(EstadoPasantia.APROBADA, Accion.APROBAR_SOLICITUD),
    OBSERVADO(EstadoPasantia.OBSERVADA, Accion.OBSERVAR_SOLICITUD);

    private final EstadoPasantia destino;
    private final Accion accion;

    DecisionRevision(EstadoPasantia destino, Accion accion) {
        this.destino = destino;
        this.accion = accion;
    }

    public EstadoPasantia destino() {
        return destino;
    }

    public Accion accion() {
        return accion;
    }

    /** RN12: una observación sin comentario no le dice al estudiante qué corregir. */
    public boolean exigeComentario() {
        return this == OBSERVADO;
    }
}
