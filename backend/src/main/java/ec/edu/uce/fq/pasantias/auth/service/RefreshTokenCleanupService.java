package ec.edu.uce.fq.pasantias.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenCleanupService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger(RefreshTokenCleanupService.class);

    private static final String DELETE_EXPIRED_TOKENS = """
        DELETE FROM refresh_token
        WHERE expira_en <= CURRENT_TIMESTAMP
        """;

    private final JdbcTemplate jdbcTemplate;

    public RefreshTokenCleanupService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(
        cron = "${app.refresh-token.cleanup-cron:0 0 3 * * *}",
        zone = "${app.refresh-token.cleanup-zone:America/Guayaquil}"
    )
    @Transactional(timeout = 30)
    public void limpiarTokensExpirados() {

        int eliminados = jdbcTemplate.update(
            DELETE_EXPIRED_TOKENS
        );

        LOGGER.info(
            "Refresh token cleanup completed. Deleted records: {}",
            eliminados
        );
    }
}