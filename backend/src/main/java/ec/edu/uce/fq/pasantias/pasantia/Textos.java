package ec.edu.uce.fq.pasantias.pasantia;

/** Normalización común de los textos que escriben los usuarios. */
public final class Textos {

    private Textos() {}

    /** Recorta espacios y convierte el texto vacío en {@code null}. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String recortado = texto.strip();
        return recortado.isEmpty() ? null : recortado;
    }
}
