package ec.edu.uce.fq.pasantias.documento;

/** Documento o tipo de documento inexistente, inactivo o ajeno; todos se responden igual. */
public class DocumentoNoEncontradoException extends RuntimeException {

    public DocumentoNoEncontradoException() {
        super("No encontramos ese documento.");
    }
}
