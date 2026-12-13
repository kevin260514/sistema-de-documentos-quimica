package ec.edu.uce.fq.pasantias.pasantia;

import java.util.List;

public class SolicitudIncompletaException extends RuntimeException {

    private final List<String> faltantes;

    public SolicitudIncompletaException(List<String> faltantes) {
        this("Completa el borrador antes de enviarlo a Secretaría.", faltantes);
    }

    private SolicitudIncompletaException(String mensaje, List<String> faltantes) {
        super(mensaje);
        this.faltantes = List.copyOf(faltantes);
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
