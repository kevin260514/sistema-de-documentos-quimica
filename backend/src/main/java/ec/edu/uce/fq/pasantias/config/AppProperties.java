
package ec.edu.uce.fq.pasantias.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app")
public record AppProperties(

    Jwt jwt,

    Storage storage,

    @DefaultValue
    RefreshToken refreshToken

) {

    @ConstructorBinding
    public AppProperties {
    }

    public record Jwt(

        String secret,

        int expiracionMinutos,

        String issuer,

        String audience

    ) {

        @Override
        public String toString() {
            return "Jwt[REDACTED]";
        }
    }

    public record Storage(

        String path,

        int maxArchivoMb

    ) {
    }

    public record RefreshToken(

        @DefaultValue("8")
        int expirationHours

    ) {
    }

    /**
     * Constructor de compatibilidad con los
     * componentes y pruebas existentes.
     */
    public AppProperties(
        Jwt jwt,
        Storage storage
    ) {
        this(
            jwt,
            storage,
            new RefreshToken(8)
        );
    }

    @Override
    public String toString() {
        return "AppProperties[REDACTED]";
    }
}
