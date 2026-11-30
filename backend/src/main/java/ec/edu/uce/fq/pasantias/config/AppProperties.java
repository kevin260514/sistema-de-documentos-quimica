
package ec.edu.uce.fq.pasantias.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
    Jwt jwt,
    Storage storage
) {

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

    @Override
    public String toString() {

        return "AppProperties[REDACTED]";
    }
}
