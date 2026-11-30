
package ec.edu.uce.fq.pasantias.auth.persistence;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, UUID> {

    // Consultas generales

    Optional<RefreshToken> findByTokenHash(
        String tokenHash
    );

    List<RefreshToken> findByUsuario_Id(
        UUID usuarioId
    );

    List<RefreshToken> findByUsuario_IdAndRevocadoEnIsNotNull(
        UUID usuarioId
    );

    List<RefreshToken> findByExpiraEnLessThanEqual(
        Instant instanteActual
    );

    // Identificacion del propietario

    @Query("""
        SELECT t.usuario.id
        FROM RefreshToken t
        WHERE t.tokenHash = :tokenHash
        """)
    Optional<UUID> findUsuarioIdByTokenHash(
        @Param("tokenHash") String tokenHash
    );

    // Consultas con bloqueo pesimista

    /**
     * Debe ejecutarse dentro de una transaccion activa,
     * despues de adquirir el bloqueo del usuario.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t
        FROM RefreshToken t
        WHERE t.tokenHash = :tokenHash
        """)
    Optional<RefreshToken> findByTokenHashForUpdate(
        @Param("tokenHash") String tokenHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t
        FROM RefreshToken t
        WHERE t.id = :id
        """)
    Optional<RefreshToken> findByIdForUpdate(
        @Param("id") UUID id
    );

    // Consultas por familia

    List<RefreshToken> findByFamiliaIdOrderByEmitidoEnAsc(
        UUID familiaId
    );

    List<RefreshToken>
        findByUsuario_IdAndFamiliaIdOrderByEmitidoEnAsc(
            UUID usuarioId,
            UUID familiaId
        );

    Optional<RefreshToken> findByRotadoDesdeId(
        UUID rotadoDesdeId
    );

    boolean existsByRotadoDesdeId(
        UUID rotadoDesdeId
    );

    boolean existsByTokenHash(
        String tokenHash
    );

    // Consultas de tokens vigentes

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

    @Query("""
        SELECT t
        FROM RefreshToken t
        WHERE t.usuario.id = :usuarioId
          AND t.familiaId = :familiaId
          AND t.revocadoEn IS NULL
          AND t.emitidoEn <= :instanteActual
          AND t.expiraEn > :instanteActual
        """)
    Optional<RefreshToken> findTokenVigentePorFamilia(
        @Param("usuarioId") UUID usuarioId,
        @Param("familiaId") UUID familiaId,
        @Param("instanteActual") Instant instanteActual
    );

    @Query("""
        SELECT COUNT(t)
        FROM RefreshToken t
        WHERE t.usuario.id = :usuarioId
          AND t.revocadoEn IS NULL
          AND t.emitidoEn <= :instanteActual
          AND t.expiraEn > :instanteActual
        """)
    long contarTokensVigentes(
        @Param("usuarioId") UUID usuarioId,
        @Param("instanteActual") Instant instanteActual
    );

    // Revocacion por familia

    /**
     * Revoca los tokens no revocados de una familia
     * perteneciente al usuario indicado.
     *
     * No modifica el historial de revocacion existente.
     */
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
            END,
            t.motivoRevocacion = :motivo
        WHERE t.usuario.id = :usuarioId
          AND t.familiaId = :familiaId
          AND t.revocadoEn IS NULL
        """)
    int revocarTokensPorFamilia(
        @Param("usuarioId") UUID usuarioId,
        @Param("familiaId") UUID familiaId,
        @Param("fechaRevocacion") Instant fechaRevocacion,
        @Param("motivo") RefreshTokenRevocationReason motivo
    );

    // Revocacion global con motivo explicito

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
            END,
            t.motivoRevocacion = :motivo
        WHERE t.usuario.id = :usuarioId
          AND t.revocadoEn IS NULL
        """)
    int revocarTokensPorUsuarioConMotivo(
        @Param("usuarioId") UUID usuarioId,
        @Param("fechaRevocacion") Instant fechaRevocacion,
        @Param("motivo") RefreshTokenRevocationReason motivo
    );

    // Compatibilidad con las operaciones anteriores

    default int revocarTokensPorUsuario(
        UUID usuarioId,
        Instant fechaRevocacion
    ) {
        return revocarTokensPorUsuarioConMotivo(
            usuarioId,
            fechaRevocacion,
            RefreshTokenRevocationReason.ADMINISTRATIVA
        );
    }
}
