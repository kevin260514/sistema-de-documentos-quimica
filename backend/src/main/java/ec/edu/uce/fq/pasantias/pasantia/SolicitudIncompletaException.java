package ec.edu.uce.fq.pasantias.pasantia;

import java.util.List;

public class SolicitudIncompletaException extends RuntimeException {

    private final List<String> faltantes;

    private SolicitudIncompletaException(String mensaje, List<String> faltantes) {
        super(mensaje);
        this.faltantes = List.copyOf(faltantes);
    }

    static SolicitudIncompletaException alEnviar(Etapa etapa, List<String> faltantes) {
        String mensaje = switch (etapa) {
            case SOLICITUD -> "Completa el borrador antes de enviarlo a Secretaría.";
            case EVIDENCIAS -> "Completa las evidencias antes de enviarlas a Secretaría.";
        };
        return new SolicitudIncompletaException(mensaje, faltantes);
    }

    /** Un trámite que ya salió de BORRADOR no puede quedar sin datos obligatorios (ck_pasantia_completa). */
    static SolicitudIncompletaException alCorregir(List<String> faltantes) {
        return new SolicitudIncompletaException(
            "Estos datos son obligatorios al corregir la solicitud: " + String.join(", ", faltantes) + ".",
            faltantes);
    }

    public List<String> getFaltantes() {
        return faltantes;
    }
}
