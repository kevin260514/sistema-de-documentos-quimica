package ec.edu.uce.fq.pasantias.aval;

import java.util.List;

/** El nivel del estudiante como ordinal para la redacción del aval: "estudiante de octavo semestre". */
final class Semestre {

    // Apocopados ante "semestre": "primer", "tercer". Cubre los niveles que admite la ficha (1 a 12).
    private static final List<String> ORDINALES = List.of("primer", "segundo", "tercer", "cuarto", "quinto", "sexto",
        "séptimo", "octavo", "noveno", "décimo", "undécimo", "duodécimo");

    private Semestre() {}

    static String enPalabras(int nivel) {
        if (nivel < 1 || nivel > ORDINALES.size()) {
            throw new IllegalArgumentException("Nivel fuera de rango: " + nivel);
        }
        return ORDINALES.get(nivel - 1);
    }
}
