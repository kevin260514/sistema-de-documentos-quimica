-- SPEC-008: a committed role change invalidates every existing session family.
ALTER TABLE refresh_token
    DROP CONSTRAINT ck_refresh_token_motivo_revocacion,
    ADD CONSTRAINT ck_refresh_token_motivo_revocacion CHECK (
        motivo_revocacion IN (
            'ROTACION', 'REUTILIZACION', 'CIERRE_SESION', 'CIERRE_GLOBAL',
            'CAMBIO_PASSWORD', 'CAMBIO_ROLES', 'USUARIO_DESACTIVADO',
            'ESTADO_USUARIO_INVALIDO', 'ADMINISTRATIVA', 'LEGADO', 'MIGRACION'
        )
    );

CREATE FUNCTION revocar_sesiones_por_cambio_rol()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    usuario_anterior UUID;
    usuario_nuevo UUID;
BEGIN
    IF TG_OP = 'UPDATE'
        AND OLD.usuario_id = NEW.usuario_id
        AND OLD.rol = NEW.rol THEN
        RETURN NULL;
    END IF;

    IF TG_OP <> 'INSERT' THEN
        usuario_anterior := OLD.usuario_id;
    END IF;
    IF TG_OP <> 'DELETE' THEN
        usuario_nuevo := NEW.usuario_id;
    END IF;

    -- Login and refresh lock the account before reading roles or writing tokens.
    -- NO KEY UPDATE also permits the key-share locks from usuario_rol's FK.
    PERFORM id
    FROM usuario
    WHERE id IN (usuario_anterior, usuario_nuevo)
    ORDER BY id
    FOR NO KEY UPDATE;

    UPDATE refresh_token
    SET revocado_en = GREATEST(clock_timestamp(), emitido_en),
        motivo_revocacion = 'CAMBIO_ROLES'
    WHERE usuario_id IN (usuario_anterior, usuario_nuevo)
      AND revocado_en IS NULL;

    RETURN NULL;
END;
$$;

CREATE TRIGGER tg_usuario_rol_revocar_sesiones
    AFTER INSERT OR UPDATE OR DELETE ON usuario_rol
    FOR EACH ROW EXECUTE FUNCTION revocar_sesiones_por_cambio_rol();

COMMENT ON TRIGGER tg_usuario_rol_revocar_sesiones ON usuario_rol IS
    'Revokes active sessions in the same transaction as a role change.';
