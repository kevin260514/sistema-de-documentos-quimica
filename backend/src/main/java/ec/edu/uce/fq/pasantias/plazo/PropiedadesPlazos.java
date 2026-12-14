package ec.edu.uce.fq.pasantias.plazo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Plazos para corregir un trámite observado (SPEC-020). La tarea la programa {@code app.plazos.cron}; con "-" queda
 * desactivada.
 *
 * @param diasCorreccion días naturales que tiene el estudiante para corregir y reenviar desde que se observa
 * @param diasAviso      días antes de vencer en que se le avisa
 * @param lote           trámites que se procesan en cada transacción
 */
@ConfigurationProperties(prefix = "app.plazos")
public record PropiedadesPlazos(
    @DefaultValue("15") int diasCorreccion,
    @DefaultValue("3") int diasAviso,
    @DefaultValue("100") int lote
) {
    public PropiedadesPlazos {
        if (diasCorreccion < 1 || diasAviso < 0 || lote < 1) {
            throw new IllegalArgumentException(
                "app.plazos: dias-correccion y lote deben ser al menos 1, y dias-aviso no puede ser negativo.");
        }
    }
}
