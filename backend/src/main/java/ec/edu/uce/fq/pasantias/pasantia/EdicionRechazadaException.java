package ec.edu.uce.fq.pasantias.pasantia;

public class EdicionRechazadaException extends RuntimeException {

    public enum Motivo {
        TRAMITE_NO_EDITABLE("El trámite ya no está en borrador y no admite cambios."),
        VERSION_DESACTUALIZADA("El trámite cambió desde otra sesión. Recarga para ver los datos actuales."),
        SOLICITUD_YA_REVISADA("La solicitud ya fue revisada.");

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
