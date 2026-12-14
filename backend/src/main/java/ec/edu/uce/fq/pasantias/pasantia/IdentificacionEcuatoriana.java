package ec.edu.uce.fq.pasantias.pasantia;

/**
 * Valida cédulas (10 dígitos) y RUC (13 dígitos) ecuatorianos.
 * <ul>
 *   <li>Cédula y RUC de persona natural: provincia, tercer dígito menor que 6 y dígito verificador módulo 10.</li>
 *   <li>RUC de sociedad (tercer dígito 9) o entidad pública (6): provincia y establecimiento. Su dígito verificador
 *       no se comprueba para no rechazar RUC reales que no sigan el algoritmo publicado informalmente.</li>
 * </ul>
 */
public final class IdentificacionEcuatoriana {

    private static final int PROVINCIA_EXTRANJEROS = 30;
    private static final int ULTIMA_PROVINCIA = 24;

    private IdentificacionEcuatoriana() {}

    public static boolean esValida(String identificacion) {
        if (identificacion == null || !identificacion.matches("[0-9]{10}|[0-9]{13}")
            || !provinciaValida(identificacion)) {
            return false;
        }
        int tipo = identificacion.charAt(2) - '0';
        if (identificacion.length() == 10) {
            return tipo < 6 && cedulaValida(identificacion);
        }
        return switch (tipo) {
            case 0, 1, 2, 3, 4, 5 -> cedulaValida(identificacion) && !identificacion.endsWith("000");
            case 6 -> !identificacion.endsWith("0000");
            case 9 -> !identificacion.endsWith("000");
            default -> false;
        };
    }

    private static boolean provinciaValida(String identificacion) {
        int provincia = Integer.parseInt(identificacion.substring(0, 2));
        return (provincia >= 1 && provincia <= ULTIMA_PROVINCIA) || provincia == PROVINCIA_EXTRANJEROS;
    }

    /** Módulo 10 sobre los nueve primeros dígitos con coeficientes 2, 1, 2, 1… */
    private static boolean cedulaValida(String identificacion) {
        int suma = 0;
        for (int i = 0; i < 9; i++) {
            int producto = (identificacion.charAt(i) - '0') * (i % 2 == 0 ? 2 : 1);
            suma += producto > 9 ? producto - 9 : producto;
        }
        int verificador = (10 - suma % 10) % 10;
        return verificador == identificacion.charAt(9) - '0';
    }
}
