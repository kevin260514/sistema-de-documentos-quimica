

package ec.edu.uce.fq.pasantias.persistence;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.security.SecureRandom;
import java.util.Base64;

@SpringBootTest
@Transactional
public abstract class JpaIntegrationTestSupport {

    private static final String POSTGRES_IMAGE =
        "postgres:16-alpine";

    private static final String TEST_JWT_SECRET =
        generarSecretoJwtPruebas();

    private static final PostgreSQLContainer POSTGRES =
        new PostgreSQLContainer(POSTGRES_IMAGE)
            .withDatabaseName("pasantias_jpa_test")
            .withUsername("test_user")
            .withPassword("test_password");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarPropiedades(
        DynamicPropertyRegistry registry
    ) {

        registry.add(
            "spring.datasource.url",
            POSTGRES::getJdbcUrl
        );

        registry.add(
            "spring.datasource.username",
            POSTGRES::getUsername
        );

        registry.add(
            "spring.datasource.password",
            POSTGRES::getPassword
        );

        registry.add(
            "spring.jpa.hibernate.ddl-auto",
            () -> "validate"
        );

        registry.add(
            "spring.flyway.enabled",
            () -> true
        );

        registry.add(
            "spring.flyway.url",
            POSTGRES::getJdbcUrl
        );

        registry.add(
            "spring.flyway.user",
            POSTGRES::getUsername
        );

        registry.add(
            "spring.flyway.password",
            POSTGRES::getPassword
        );

        registry.add(
            "app.jwt.secret",
            () -> TEST_JWT_SECRET
        );

        registry.add(
            "app.jwt.expiracion-minutos",
            () -> 15
        );

        registry.add(
            "app.jwt.issuer",
            () -> "pasantias-fq-test"
        );

        registry.add(
            "app.jwt.audience",
            () -> "pasantias-fq-api-test"
        );

        // Sin tareas programadas: las pruebas de avisos y de plazos las invocan directamente.
        registry.add(
            "app.notificaciones.envio-cron",
            () -> "-"
        );
        registry.add(
            "app.plazos.cron",
            () -> "-"
        );
    }

    private static String generarSecretoJwtPruebas() {

        byte[] keyBytes = new byte[32];

        new SecureRandom().nextBytes(keyBytes);

        return Base64.getEncoder()
            .encodeToString(keyBytes);
    }
}
