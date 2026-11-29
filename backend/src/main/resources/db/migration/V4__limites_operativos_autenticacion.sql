
-- ============================================================
-- V4: AUTHENTICATION OPERATIONAL LIMITS
-- ============================================================
--
-- Specification: SPEC-004
--
-- Purpose:
-- Restrict authentication parameters to operationally
-- acceptable values.
--
-- P09 - INTENTOS_BLOQUEO: 3 to 10 attempts.
-- P10 - BLOQUEO_MIN: 5 to 60 minutes.
--
-- Existing valid configurations are preserved.
-- Invalid configurations must be corrected before migration.
--
-- ============================================================


-- ============================================================
-- 1. VALIDATE EXISTING CONFIGURATION
-- ============================================================

DO $$
BEGIN

    IF NOT EXISTS (
        SELECT 1
        FROM parametro_sistema
        WHERE clave = 'INTENTOS_BLOQUEO'
    ) THEN

        RAISE EXCEPTION
            'Required authentication parameter INTENTOS_BLOQUEO is missing';

    END IF;


    IF NOT EXISTS (
        SELECT 1
        FROM parametro_sistema
        WHERE clave = 'BLOQUEO_MIN'
    ) THEN

        RAISE EXCEPTION
            'Required authentication parameter BLOQUEO_MIN is missing';

    END IF;


    IF EXISTS (
        SELECT 1
        FROM parametro_sistema
        WHERE clave = 'INTENTOS_BLOQUEO'
          AND NOT (
              CASE
                  WHEN valor IS NOT NULL
                       AND valor ~ '^[0-9]{1,5}$'
                  THEN valor::INTEGER BETWEEN 3 AND 10
                  ELSE FALSE
              END
          )
    ) THEN

        RAISE EXCEPTION
            'INTENTOS_BLOQUEO must be between 3 and 10';

    END IF;


    IF EXISTS (
        SELECT 1
        FROM parametro_sistema
        WHERE clave = 'BLOQUEO_MIN'
          AND NOT (
              CASE
                  WHEN valor IS NOT NULL
                       AND valor ~ '^[0-9]{1,9}$'
                  THEN valor::INTEGER BETWEEN 5 AND 60
                  ELSE FALSE
              END
          )
    ) THEN

        RAISE EXCEPTION
            'BLOQUEO_MIN must be between 5 and 60 minutes';

    END IF;

END;
$$;


-- ============================================================
-- 2. REMOVE PREVIOUS TECHNICAL CONSTRAINT
-- ============================================================

ALTER TABLE parametro_sistema
    DROP CONSTRAINT ck_parametro_sistema_auth_valor;


-- ============================================================
-- 3. ADD OPERATIONAL SECURITY CONSTRAINT
-- ============================================================

ALTER TABLE parametro_sistema
    ADD CONSTRAINT ck_parametro_sistema_auth_valor
    CHECK (
        CASE

            WHEN clave = 'INTENTOS_BLOQUEO' THEN
                CASE
                    WHEN valor IS NOT NULL
                         AND valor ~ '^[0-9]{1,5}$'
                    THEN valor::INTEGER BETWEEN 3 AND 10
                    ELSE FALSE
                END

            WHEN clave = 'BLOQUEO_MIN' THEN
                CASE
                    WHEN valor IS NOT NULL
                         AND valor ~ '^[0-9]{1,9}$'
                    THEN valor::INTEGER BETWEEN 5 AND 60
                    ELSE FALSE
                END

            ELSE TRUE

        END
    );


-- ============================================================
-- 4. DOCUMENT THE SECURITY CONSTRAINT
-- ============================================================

COMMENT ON CONSTRAINT ck_parametro_sistema_auth_valor
    ON parametro_sistema
    IS 'Authentication operational limits: P09 between 3 and 10 attempts; P10 between 5 and 60 minutes.';


-- ============================================================
-- END OF MIGRATION V4
-- ============================================================
