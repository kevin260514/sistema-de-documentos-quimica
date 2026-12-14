package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.jwt.JwtClaimsValidator;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPropertiesValidator;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtStrictClaimsConverter;
import ec.edu.uce.fq.pasantias.auth.jwt.SessionAccessValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    @Bean
    SecretKey jwtSecretKey(
        AppProperties appProperties,
        JwtPropertiesValidator propertiesValidator
    ) {

        return propertiesValidator.validarYConstruirClave(
            appProperties.jwt()
        );
    }

    @Bean
    JwtEncoder jwtEncoder(
        @Qualifier("jwtSecretKey")
        SecretKey secretKey
    ) {

        return NimbusJwtEncoder
            .withSecretKey(secretKey)
            .algorithm(MacAlgorithm.HS256)
            .build();
    }

    @Bean
    JwtClaimsValidator jwtClaimsValidator(
        AppProperties appProperties,
        Clock clock
    ) {

        return new JwtClaimsValidator(
            appProperties.jwt(),
            clock
        );
    }

    @Bean
    JwtStrictClaimsConverter jwtStrictClaimsConverter() {

        return new JwtStrictClaimsConverter();
    }

    @Bean(name = "jwtDecoder")
    JwtDecoder sessionAwareJwtDecoder(
        @Qualifier("jwtSecretKey") SecretKey secretKey,
        JwtClaimsValidator claimsValidator,
        JwtStrictClaimsConverter claimsConverter,
        SessionAccessValidator sessionValidator
    ) {
        NimbusJwtDecoder decoder = jwtDecoder(
            secretKey, claimsValidator, claimsConverter
        );
        decoder.setJwtValidator(jwt -> {
            OAuth2TokenValidatorResult result = claimsValidator.validate(jwt);
            return result.hasErrors() ? result : sessionValidator.validate(jwt);
        });
        return decoder;
    }

    // Cryptographic decoder factory, not a Spring bean.
    NimbusJwtDecoder jwtDecoder(
        @Qualifier("jwtSecretKey")
        SecretKey secretKey,
        JwtClaimsValidator claimsValidator,
        JwtStrictClaimsConverter claimsConverter
    ) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
            .withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .validateType(false)
            .build();

        decoder.setClaimSetConverter(
            claimsConverter
        );

        decoder.setJwtValidator(
            claimsValidator
        );

        return decoder;
    }
}
