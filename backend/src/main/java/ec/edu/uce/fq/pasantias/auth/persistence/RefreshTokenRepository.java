
package ec.edu.uce.fq.pasantias.auth.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findByUsuario_Id(UUID usuarioId);

    List<RefreshToken> findByUsuario_IdAndRevocadoEnIsNotNull(
        UUID usuarioId
    );

    List<RefreshToken> findByExpiraEnLessThanEqual(
        Instant instanteActual
    );

    @Query("""
        SELECT t
        FROM RefreshToken t
        WHERE t.usuario.id = :usuarioId
          AND t.revocadoEn IS NULL
          AND t.emitidoEn <= :instanteActual
          AND t.expiraEn > :instanteActual
        """)
    List<RefreshToken> findTokensVigentes(
        @Param("usuarioId") UUID usuarioId,
        @Param("instanteActual") Instant instanteActual
    );

    @Modifying(
        flushAutomatically = true,
        clearAutomatically = true
    )
    @Query("""
        UPDATE RefreshToken t
        SET t.revocadoEn =
            CASE
                WHEN t.emitidoEn > :fechaRevocacion
                    THEN t.emitidoEn
                ELSE :fechaRevocacion
            END
        WHERE t.usuario.id = :usuarioId
          AND t.revocadoEn IS NULL
        """)
    int revocarTokensPorUsuario(
        @Param("usuarioId") UUID usuarioId,
        @Param("fechaRevocacion") Instant fechaRevocacion
    );
}
