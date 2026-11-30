
package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenPropertiesValidator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class RefreshTokenConfig {

    @Bean("refreshTokenDuration")
    public Duration refreshTokenDuration(
        AppProperties properties,
        RefreshTokenPropertiesValidator validator
    ) {
        return validator.validarYObtenerDuracion(
            properties.refreshToken()
        );
    }
}
