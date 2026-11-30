
-- ============================================================
-- SPEC-006: REFRESH TOKEN AND SESSION MANAGEMENT
-- ============================================================

-- ============================================================
-- 1. EXTEND REFRESH TOKEN TABLE
-- ============================================================

ALTER TABLE refresh_token
    ADD COLUMN familia_id UUID,
    ADD COLUMN rotado_desde_id UUID,
    ADD COLUMN motivo_revocacion VARCHAR(40);


-- ============================================================
-- 2. MIGRATE EXISTING RECORDS
-- ============================================================

-- Each legacy token represents an independent session.

UPDATE refresh_token
SET familia_id = id
WHERE familia_id IS NULL;


-- Preserve existing revocation history.

UPDATE refresh_token
SET motivo_revocacion = 'LEGADO'
WHERE revocado_en IS NOT NULL;


-- Invalidate legacy sessions that do not have rotation history.

UPDATE refresh_token
SET revocado_en = GREATEST(
        clock_timestamp(),
        emitido_en
    ),
    motivo_revocacion = 'MIGRACION'
WHERE revocado_en IS NULL;


ALTER TABLE refresh_token
    ALTER COLUMN familia_id SET NOT NULL;


-- ============================================================
-- 3. SESSION FAMILY CONSTRAINTS
-- ============================================================

ALTER TABLE refresh_token
    ADD CONSTRAINT ux_refresh_token_identidad_familia
        UNIQUE (
            id,
            familia_id,
            usuario_id,
            expira_en
        );


ALTER TABLE refresh_token
    ADD CONSTRAINT fk_refresh_token_predecesor
        FOREIGN KEY (
            rotado_desde_id,
            familia_id,
            usuario_id,
            expira_en
        )
        REFERENCES refresh_token (
            id,
            familia_id,
            usuario_id,
            expira_en
        );


-- A refresh token cannot be its own predecessor.

ALTER TABLE refresh_token
    ADD CONSTRAINT ck_refresh_token_predecesor
        CHECK (
            rotado_desde_id IS NULL
            OR rotado_desde_id <> id
        );


-- Each predecessor may have only one successor.

ALTER TABLE refresh_token
    ADD CONSTRAINT ux_refresh_token_predecesor
        UNIQUE (rotado_desde_id);


-- ============================================================
-- 4. REVOCATION REASONS
-- ============================================================

ALTER TABLE refresh_token
    ADD CONSTRAINT ck_refresh_token_motivo_revocacion
        CHECK (
            motivo_revocacion IS NULL
            OR motivo_revocacion IN (
                'ROTACION',
                'REUTILIZACION',
                'CIERRE_SESION',
                'CIERRE_GLOBAL',
                'CAMBIO_PASSWORD',
                'USUARIO_DESACTIVADO',
                'ESTADO_USUARIO_INVALIDO',
                'ADMINISTRATIVA',
                'LEGADO',
                'MIGRACION'
            )
        );


-- Revocation timestamp and reason must be consistent.

ALTER TABLE refresh_token
    ADD CONSTRAINT ck_refresh_token_estado_revocacion
        CHECK (
            (
                revocado_en IS NULL
                AND motivo_revocacion IS NULL
            )
            OR
            (
                revocado_en IS NOT NULL
                AND motivo_revocacion IS NOT NULL
            )
        );


-- ============================================================
-- 5. SESSION FAMILY INDEXES
-- ============================================================

-- Support family-based session queries.

CREATE INDEX ix_refresh_token_familia
    ON refresh_token (familia_id);


-- Support user and family queries.

CREATE INDEX ix_refresh_token_usuario_familia
    ON refresh_token (
        usuario_id,
        familia_id
    );


-- Each family must have at most one root token.

CREATE UNIQUE INDEX ux_refresh_token_raiz_familia
    ON refresh_token (familia_id)
    WHERE rotado_desde_id IS NULL;


-- Prevent multiple non-revoked tokens in the same family.

CREATE UNIQUE INDEX ux_refresh_token_activo_familia
    ON refresh_token (familia_id)
    WHERE revocado_en IS NULL;


-- ============================================================
-- 6. SESSION INTEGRITY FUNCTION
-- ============================================================

CREATE FUNCTION validar_integridad_refresh_token()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    predecesor refresh_token%ROWTYPE;
BEGIN

    -- ========================================================
    -- INSERT VALIDATION
    -- ========================================================

    IF TG_OP = 'INSERT' THEN

        -- Compatibility with existing root-token constructors.

        IF NEW.familia_id IS NULL THEN

            IF NEW.rotado_desde_id IS NOT NULL THEN
                RAISE EXCEPTION
                    'A rotated token requires a session family'
                    USING ERRCODE = '23514';
            END IF;

            NEW.familia_id := NEW.id;

        END IF;


        -- New tokens cannot exceed eight hours of validity.

        IF NEW.expira_en >
            NEW.emitido_en + INTERVAL '8 hours'
        THEN

            RAISE EXCEPTION
                'Refresh token lifetime exceeds permitted limit'
                USING ERRCODE = '23514';

        END IF;


        -- Validate predecessor state and rotation continuity.

        IF NEW.rotado_desde_id IS NOT NULL THEN

            SELECT *
            INTO predecesor
            FROM refresh_token
            WHERE id = NEW.rotado_desde_id
            FOR UPDATE;


            IF NOT FOUND THEN

                RAISE EXCEPTION
                    'Refresh token predecessor does not exist'
                    USING ERRCODE = '23503';

            END IF;


            IF predecesor.usuario_id <> NEW.usuario_id
                OR predecesor.familia_id <> NEW.familia_id
                OR predecesor.expira_en <> NEW.expira_en
            THEN

                RAISE EXCEPTION
                    'Invalid refresh token family relationship'
                    USING ERRCODE = '23514';

            END IF;


            IF predecesor.revocado_en IS NULL
                OR predecesor.motivo_revocacion
                    IS DISTINCT FROM 'ROTACION'
            THEN

                RAISE EXCEPTION
                    'Refresh token predecessor was not rotated'
                    USING ERRCODE = '23514';

            END IF;


            IF NEW.emitido_en < predecesor.revocado_en THEN

                RAISE EXCEPTION
                    'Invalid refresh token rotation timestamp'
                    USING ERRCODE = '23514';

            END IF;

        END IF;

    END IF;


    -- ========================================================
    -- UPDATE VALIDATION
    -- ========================================================

    IF TG_OP = 'UPDATE' THEN

        -- Session identity and token data are immutable.

        IF OLD.id IS DISTINCT FROM NEW.id
            OR OLD.usuario_id IS DISTINCT FROM NEW.usuario_id
            OR OLD.token_hash IS DISTINCT FROM NEW.token_hash
            OR OLD.familia_id IS DISTINCT FROM NEW.familia_id
            OR OLD.rotado_desde_id
                IS DISTINCT FROM NEW.rotado_desde_id
            OR OLD.emitido_en IS DISTINCT FROM NEW.emitido_en
            OR OLD.expira_en IS DISTINCT FROM NEW.expira_en
            OR OLD.ip IS DISTINCT FROM NEW.ip
        THEN

            RAISE EXCEPTION
                'Refresh token identity is immutable'
                USING ERRCODE = '23514';

        END IF;


        -- Revoked tokens cannot be restored or rewritten.

        IF OLD.revocado_en IS NOT NULL THEN

            IF OLD.revocado_en
                    IS DISTINCT FROM NEW.revocado_en
                OR OLD.motivo_revocacion
                    IS DISTINCT FROM NEW.motivo_revocacion
            THEN

                RAISE EXCEPTION
                    'Refresh token revocation is immutable'
                    USING ERRCODE = '23514';

            END IF;

        END IF;

    END IF;


    -- Compatibility with existing revocation operations.
    -- New application services must supply explicit reasons.

    IF NEW.revocado_en IS NOT NULL
        AND NEW.motivo_revocacion IS NULL
    THEN

        NEW.motivo_revocacion := 'ADMINISTRATIVA';

    END IF;


    RETURN NEW;

END;
$$;


-- ============================================================
-- 7. SESSION INTEGRITY TRIGGER
-- ============================================================

CREATE TRIGGER tg_refresh_token_integridad
    BEFORE INSERT OR UPDATE
    ON refresh_token
    FOR EACH ROW
    EXECUTE FUNCTION validar_integridad_refresh_token();


-- ============================================================
-- 8. EXTEND AUTOMATIC USER SESSION REVOCATION
-- ============================================================

CREATE OR REPLACE FUNCTION revocar_sesiones_usuario()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    motivo VARCHAR(40);
BEGIN

    motivo := NULL;


    IF OLD.activo = TRUE
        AND NEW.activo = FALSE
    THEN

        motivo := 'USUARIO_DESACTIVADO';


    ELSIF OLD.password_hash
        IS DISTINCT FROM NEW.password_hash
    THEN

        motivo := 'CAMBIO_PASSWORD';

    END IF;


    IF motivo IS NOT NULL THEN

        UPDATE refresh_token
        SET revocado_en = GREATEST(
                clock_timestamp(),
                emitido_en
            ),
            motivo_revocacion = motivo
        WHERE usuario_id = NEW.id
          AND revocado_en IS NULL;

    END IF;


    RETURN NEW;

END;
$$;


-- The trigger created in V3 remains unchanged.
-- PostgreSQL uses the updated function implementation.


-- ============================================================
-- 9. DATABASE DOCUMENTATION
-- ============================================================

COMMENT ON COLUMN refresh_token.familia_id IS
    'Immutable identifier shared by all tokens in a session family.';


COMMENT ON COLUMN refresh_token.rotado_desde_id IS
    'Previous refresh token identifier in the rotation chain.';


COMMENT ON COLUMN refresh_token.motivo_revocacion IS
    'Reason for permanent refresh token revocation.';


COMMENT ON FUNCTION validar_integridad_refresh_token() IS
    'Enforces refresh token identity, lifetime and rotation integrity.';


COMMENT ON FUNCTION revocar_sesiones_usuario() IS
    'Revokes user refresh tokens after account deactivation or password change and records the reason.';


COMMENT ON INDEX ux_refresh_token_raiz_familia IS
    'Prevents multiple root tokens in the same session family.';


COMMENT ON INDEX ux_refresh_token_activo_familia IS
    'Allows at most one non-revoked refresh token per session family.';


-- ============================================================
-- END OF MIGRATION V5
-- ============================================================
