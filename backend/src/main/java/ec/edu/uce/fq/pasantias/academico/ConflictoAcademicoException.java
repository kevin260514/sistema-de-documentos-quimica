package ec.edu.uce.fq.pasantias.academico;

/** El cambio choca con datos existentes: un nombre repetido o una cuenta que no es de estudiante. */
public class ConflictoAcademicoException extends RuntimeException {

    public ConflictoAcademicoException(String mensaje) {
        super(mensaje);
    }
}
