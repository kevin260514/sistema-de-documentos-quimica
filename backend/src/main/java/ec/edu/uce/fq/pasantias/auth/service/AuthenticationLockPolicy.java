
package ec.edu.uce.fq.pasantias.auth.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Configura los limites operativos de espera
 * para los bloqueos de autenticacion.
 *
 * La configuracion se aplica exclusivamente
 * a la transaccion activa de PostgreSQL.
 */
@Component
public class AuthenticationLockPolicy {

    public static final int LOCK_TIMEOUT_MS = 5000;

    public static final int TRANSACTION_TIMEOUT_SECONDS = 15;

    private final JdbcTemplate jdbcTemplate;

    public AuthenticationLockPolicy(
        JdbcTemplate jdbcTemplate
    ) {

        this.jdbcTemplate = Objects.requireNonNull(
            jdbcTemplate,
            "jdbcTemplate"
        );
    }

    @Transactional(
        propagation = Propagation.MANDATORY
    )
    public void aplicar() {

        jdbcTemplate.queryForObject(
            """
            SELECT set_config(
                'lock_timeout',
                ?,
                true
            )
            """,
            String.class,
            LOCK_TIMEOUT_MS + "ms"
        );
    }
}
