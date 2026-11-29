
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;

import java.time.Duration;

/**
 * Representa la configuracion validada
 * de seguridad de autenticacion.
 *
 * Los limites operativos deben mantenerse
 * sincronizados con las restricciones de PostgreSQL
 * establecidas mediante la migracion V4.
 */
public record AuthParameters(
    int intentosBloqueo,
    int bloqueoMinutos
) {

    public static final int MINIMO_INTENTOS = 3;

    public static final int MAXIMO_INTENTOS = 10;

    public static final int MINIMO_BLOQUEO_MINUTOS = 5;

    public static final int MAXIMO_BLOQUEO_MINUTOS = 60;

    public AuthParameters {

        if (intentosBloqueo < MINIMO_INTENTOS
                || intentosBloqueo > MAXIMO_INTENTOS) {

            throw new AuthConfigurationException(
                "INTENTOS_BLOQUEO fuera del rango permitido"
            );
        }

        if (bloqueoMinutos < MINIMO_BLOQUEO_MINUTOS
                || bloqueoMinutos > MAXIMO_BLOQUEO_MINUTOS) {

            throw new AuthConfigurationException(
                "BLOQUEO_MIN fuera del rango permitido"
            );
        }
    }

    public Duration duracionBloqueo() {

        return Duration.ofMinutes(bloqueoMinutos);
    }
}
