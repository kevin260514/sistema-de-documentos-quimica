
-- ============================================================
-- V6 - SESSION REVOCATION ON ACCOUNT LOCKOUT
-- SPEC-007: Authentication API
-- ============================================================

CREATE FUNCTION revocar_sesiones_por_bloqueo()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN

    IF NEW.bloqueado_hasta IS NOT NULL

        AND NEW.bloqueado_hasta > clock_timestamp()

        AND OLD.bloqueado_hasta
            IS DISTINCT FROM NEW.bloqueado_hasta

    THEN

        UPDATE refresh_token

        SET revocado_en = GREATEST(
                clock_timestamp(),
                emitido_en
            ),

            motivo_revocacion = 'ESTADO_USUARIO_INVALIDO'

        WHERE usuario_id = NEW.id

          AND revocado_en IS NULL;

    END IF;

    RETURN NEW;

END;
$$;


-- ============================================================
-- AUTOMATIC REVOCATION TRIGGER
-- ============================================================

CREATE TRIGGER tg_usuario_revocar_sesiones_bloqueo

    AFTER UPDATE OF bloqueado_hasta

    ON usuario

    FOR EACH ROW

    EXECUTE FUNCTION revocar_sesiones_por_bloqueo();


-- ============================================================
-- REVOKE EXISTING SESSIONS OF CURRENTLY LOCKED ACCOUNTS
-- ============================================================

UPDATE refresh_token AS rt

SET revocado_en = GREATEST(
        clock_timestamp(),
        rt.emitido_en
    ),

    motivo_revocacion = 'ESTADO_USUARIO_INVALIDO'

FROM usuario AS u

WHERE rt.usuario_id = u.id

  AND rt.revocado_en IS NULL

  AND u.bloqueado_hasta > clock_timestamp();


-- ============================================================
-- DATABASE DOCUMENTATION
-- ============================================================

COMMENT ON FUNCTION revocar_sesiones_por_bloqueo() IS
    'Permanently revokes existing sessions when an account is locked.';

COMMENT ON TRIGGER tg_usuario_revocar_sesiones_bloqueo
ON usuario IS
    'Ensures account unlocking cannot reactivate previously revoked sessions.';
