
package ec.edu.uce.fq.pasantias.auth.refresh;

import ec.edu.uce.fq.pasantias.auth.exception.RefreshTokenConfigurationException;
import ec.edu.uce.fq.pasantias.config.AppProperties;

import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public final class RefreshTokenPropertiesValidator {

    private static final int EXPIRATION_HOURS = 8;

    public Duration validarYObtenerDuracion(
        AppProperties.RefreshToken properties
    ) {
        if (properties == null) {

            throw new RefreshTokenConfigurationException(
                "La configuracion de refresh tokens "
                    + "es obligatoria"
            );
        }

        if (properties.expirationHours() != EXPIRATION_HOURS) {

            throw new RefreshTokenConfigurationException(
                "REFRESH_TOKEN_EXPIRATION_HOURS "
                    + "debe ser igual a 8"
            );
        }

        return Duration.ofHours(
            properties.expirationHours()
        );
    }
}
