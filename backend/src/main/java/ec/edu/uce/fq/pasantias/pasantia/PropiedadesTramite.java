package ec.edu.uce.fq.pasantias.pasantia;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Límites del trámite que no dependen de una regla institucional (SPEC-021).
 *
 * @param maxHorasDiarias horas de pasantía por día de calendario por encima de las cuales las horas declaradas son
 *                        imposibles. No exige un mínimo: quien estudia a la vez hace menos horas al día.
 */
@ConfigurationProperties(prefix = "app.tramite")
public record PropiedadesTramite(@DefaultValue("8") int maxHorasDiarias) {

    public PropiedadesTramite {
        if (maxHorasDiarias < 1 || maxHorasDiarias > 24) {
            throw new IllegalArgumentException("app.tramite.max-horas-diarias debe estar entre 1 y 24.");
        }
    }
}
