package ec.edu.uce.fq.pasantias.pasantia;

public class EdicionRechazadaException extends RuntimeException {

    public enum Motivo {
        TRAMITE_NO_EDITABLE("El trámite no admite cambios en su estado actual."),
        VERSION_DESACTUALIZADA("El trámite cambió desde otra sesión. Recarga para ver los datos actuales."),
        SOLICITUD_YA_REVISADA("Esta etapa del trámite ya fue revisada.");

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
