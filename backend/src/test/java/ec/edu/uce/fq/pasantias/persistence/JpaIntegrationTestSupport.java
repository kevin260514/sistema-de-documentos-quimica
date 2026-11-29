
package ec.edu.uce.fq.pasantias.persistence;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Transactional
public abstract class JpaIntegrationTestSupport {

    private static final String POSTGRES_IMAGE =
        "postgres:16-alpine";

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
            "JWT_SECRET",
            () -> "clave-exclusiva-pruebas-integracion-jpa-2026"
        );
    }
}
