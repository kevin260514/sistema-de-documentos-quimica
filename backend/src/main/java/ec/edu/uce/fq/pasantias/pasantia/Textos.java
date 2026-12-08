package ec.edu.uce.fq.pasantias.pasantia;

final class Textos {

    private Textos() {}

    /** Recorta espacios y convierte el texto vacío en {@code null}. */
    static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String recortado = texto.strip();
        return recortado.isEmpty() ? null : recortado;
    }
}
