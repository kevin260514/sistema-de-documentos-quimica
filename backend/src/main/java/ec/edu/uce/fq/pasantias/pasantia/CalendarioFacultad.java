package ec.edu.uce.fq.pasantias.pasantia;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * El calendario de la Facultad: "hoy" es el de Quito, no el del servidor, y las fechas se escriben como en sus
 * documentos ("17 de diciembre de 2026"). Lo comparten las reglas de envío y el aval.
 */
@Component
public class CalendarioFacultad {

    public static final ZoneId ZONA = ZoneId.of("America/Guayaquil");
    private static final DateTimeFormatter FECHA_LARGA =
        DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-EC"));

    private final Clock reloj;

    public CalendarioFacultad(Clock reloj) {
        this.reloj = reloj;
    }

    public LocalDate hoy() {
        return LocalDate.now(reloj.withZone(ZONA));
    }

    public static String fechaLarga(LocalDate fecha) {
        return FECHA_LARGA.format(fecha);
    }
}
