package ec.edu.uce.fq.pasantias.pasantia;

public class EdicionRechazadaException extends RuntimeException {

    public enum Motivo {
        TRAMITE_NO_EDITABLE("El trámite no admite cambios en su estado actual."),
        VERSION_DESACTUALIZADA("El trámite cambió desde otra sesión. Recarga para ver los datos actuales."),
        SOLICITUD_YA_REVISADA("Esta etapa del trámite ya fue revisada."),
        AVAL_NO_GENERABLE("Solo se genera el aval de un trámite con las evidencias aprobadas y sin aval en firma."),
        AVAL_NO_PENDIENTE("El trámite no tiene un aval pendiente de firma."),
        TRAMITE_NO_CANCELABLE("El trámite no se puede cancelar en su estado actual."),
        PLAZO_VENCIDO("Venció el plazo para corregir este trámite."),
        PASANTIA_EN_CURSO("La pasantía aún no termina: el aval se genera desde su fecha de fin.");

        private final String mensaje;

        Motivo(String mensaje) {
            this.mensaje = mensaje;
        }
    }

    private final Motivo motivo;

    public EdicionRechazadaException(Motivo motivo) {
        super(motivo.mensaje);
        this.motivo = motivo;
    }

    public Motivo getMotivo() {
        return motivo;
    }
}
