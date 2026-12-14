package ec.edu.uce.fq.pasantias.aval;

import ec.edu.uce.fq.pasantias.documento.pdf.ContenidoPdf;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Texto del aval a partir de la plantilla activa de mayor versión ({@code plantilla_documento} de tipo AVAL), para
 * que la Facultad cambie la redacción sin tocar el código. La plantilla tiene encabezado, cuerpo y cierre separados
 * por una línea {@code ---}; los párrafos del cuerpo se separan con una línea vacía y los campos se escriben
 * {@code {{campo}}}.
 */
@Component
class PlantillaAval {

    private static final Pattern CAMPO = Pattern.compile("\\{\\{(\\w+)}}");
    private static final Pattern SEPARADOR_SECCIONES = Pattern.compile("\\R---\\R");
    private static final Pattern LINEA_VACIA = Pattern.compile("\\R\\s*\\R");

    private final JdbcClient jdbc;

    PlantillaAval(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    ContenidoPdf componer(String titulo, Map<String, String> valores) {
        String plantilla = jdbc.sql("""
                SELECT contenido FROM plantilla_documento
                WHERE tipo = 'AVAL' AND activa
                ORDER BY version DESC
                LIMIT 1
                """)
            .query(String.class)
            .optional()
            .orElseThrow(() -> new IllegalStateException("No hay una plantilla activa para el aval."));
        return componer(plantilla, titulo, valores);
    }

    static ContenidoPdf componer(String plantilla, String titulo, Map<String, String> valores) {
        String[] secciones = SEPARADOR_SECCIONES.split(reemplazar(plantilla, valores).strip());
        if (secciones.length != 3) {
            throw new IllegalStateException("La plantilla del aval necesita encabezado, cuerpo y cierre.");
        }
        return new ContenidoPdf(titulo, lineas(secciones[0]), parrafos(secciones[1]), lineas(secciones[2]));
    }

    /** Un campo desconocido es un error de la plantilla: mejor fallar que emitir un aval incompleto. */
    private static String reemplazar(String plantilla, Map<String, String> valores) {
        Matcher campo = CAMPO.matcher(plantilla);
        StringBuilder texto = new StringBuilder();
        while (campo.find()) {
            String valor = valores.get(campo.group(1));
            if (valor == null) {
                throw new IllegalStateException("La plantilla del aval usa un campo desconocido: " + campo.group(1));
            }
            campo.appendReplacement(texto, Matcher.quoteReplacement(valor));
        }
        return campo.appendTail(texto).toString();
    }

    private static List<String> lineas(String seccion) {
        return seccion.lines().map(String::strip).filter(linea -> !linea.isEmpty()).toList();
    }

    private static List<String> parrafos(String seccion) {
        return Arrays.stream(LINEA_VACIA.split(seccion.strip())).map(String::strip).toList();
    }
}
