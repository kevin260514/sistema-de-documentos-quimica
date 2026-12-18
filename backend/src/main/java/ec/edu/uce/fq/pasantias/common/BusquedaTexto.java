package ec.edu.uce.fq.pasantias.common;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Búsqueda "contiene" sin distinguir mayúsculas ni tildes, para que "Jose" encuentre a "José". El texto buscado va
 * siempre como parámetro {@code :patron}; aquí solo se arma SQL con nombres de columnas fijos del código.
 */
public final class BusquedaTexto {

    // Letras que se igualan: se aplican igual a la columna y al texto buscado.
    private static final String CON_TILDE = "áéíóúüàèìòùñ";
    private static final String SIN_TILDE = "aeiouuaeioun";

    private BusquedaTexto() {}

    /**
     * Condición que se cumple si alguna de las expresiones contiene el patrón, o siempre si {@code :patron} es NULL.
     */
    public static String condicion(String... expresiones) {
        return Arrays.stream(expresiones)
            .map(expresion -> "translate(lower(coalesce(%s, '')), '%s', '%s') LIKE :patron ESCAPE '\\'"
                .formatted(expresion, CON_TILDE, SIN_TILDE))
            .collect(Collectors.joining(" OR ", "(CAST(:patron AS VARCHAR) IS NULL OR ", ")"));
    }

    /** Texto buscado como patrón LIKE, sin tildes y con los comodines escapados; null si no hay texto. */
    public static String patron(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String normalizado = texto.strip().toLowerCase(Locale.ROOT)
            .replaceAll("\\s+", " ")
            .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        StringBuilder sinTildes = new StringBuilder(normalizado.length());
        for (char letra : normalizado.toCharArray()) {
            int posicion = CON_TILDE.indexOf(letra);
            sinTildes.append(posicion < 0 ? letra : SIN_TILDE.charAt(posicion));
        }
        return "%" + sinTildes + "%";
    }
}
