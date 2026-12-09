package ec.edu.uce.fq.pasantias.pasantia;

import java.util.List;

public class SolicitudIncompletaException extends RuntimeException {

    private final List<String> faltantes;

    public SolicitudIncompletaException(List<String> faltantes) {
        super("Completa el borrador antes de enviarlo a Secretaría.");
        this.faltantes = List.copyOf(faltantes);
    }

    public List<String> getFaltantes() {
        return faltantes;
    }
}
