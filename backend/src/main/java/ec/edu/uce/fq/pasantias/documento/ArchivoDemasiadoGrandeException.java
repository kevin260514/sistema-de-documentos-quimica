package ec.edu.uce.fq.pasantias.documento;

public class ArchivoDemasiadoGrandeException extends RuntimeException {

    public ArchivoDemasiadoGrandeException(int maximoMb) {
        super("El archivo supera el máximo de " + maximoMb + " MB.");
    }
}
