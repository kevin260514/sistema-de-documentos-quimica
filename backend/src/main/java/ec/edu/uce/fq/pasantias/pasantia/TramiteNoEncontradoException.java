package ec.edu.uce.fq.pasantias.pasantia;

/** El trámite no existe o pertenece a otro estudiante; ambos casos se responden igual (RN3). */
public class TramiteNoEncontradoException extends RuntimeException {

    public TramiteNoEncontradoException() {
        super("No encontramos ese trámite.");
    }
}
