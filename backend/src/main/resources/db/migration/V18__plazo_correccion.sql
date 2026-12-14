-- SPEC-020: plazo para corregir un trámite observado (T05, T11).
-- El plazo se fija al observar y no cambia aunque cambie la configuración. Se conserva en VENCIDA para mostrar
-- cuándo venció, y se borra al reenviar.

ALTER TABLE pasantia
    ADD COLUMN plazo_correccion TIMESTAMPTZ,
    ADD COLUMN plazo_avisado_en TIMESTAMPTZ;

COMMENT ON COLUMN pasantia.plazo_correccion IS
    'Hasta cuándo puede el estudiante corregir y reenviar la etapa observada; después el trámite vence.';
COMMENT ON COLUMN pasantia.plazo_avisado_en IS
    'Cuándo se avisó al estudiante que el plazo está por vencer; NULL si aún no se avisa.';

-- Trámites observados antes de esta versión: 15 días desde la última observación de su etapa, o desde hoy si no
-- la hay. Nunca vencen al desplegar: como mínimo tienen el plazo de aviso por delante.
UPDATE pasantia p
SET plazo_correccion = greatest(
    coalesce(
        (SELECT max(r.fecha) FROM revision r
         WHERE r.pasantia_id = p.id AND r.decision = 'OBSERVADO'
           AND r.etapa = CASE p.estado WHEN 'OBSERVADA' THEN 'SOLICITUD' ELSE 'EVIDENCIAS' END),
        now()) + interval '15 days',
    now() + interval '3 days')
WHERE p.estado IN ('OBSERVADA', 'EVIDENCIAS_OBSERVADAS');

-- El plazo existe mientras se corrige y se conserva si vence; en cualquier otro estado no hay plazo.
ALTER TABLE pasantia
    ADD CONSTRAINT ck_pasantia_plazo_correccion
        CHECK (CASE
                   WHEN estado IN ('OBSERVADA', 'EVIDENCIAS_OBSERVADAS') THEN plazo_correccion IS NOT NULL
                   WHEN estado = 'VENCIDA' THEN true
                   ELSE plazo_correccion IS NULL AND plazo_avisado_en IS NULL
               END);

-- La tarea de vencimientos solo mira los trámites observados.
CREATE INDEX ix_pasantia_plazo_correccion ON pasantia (plazo_correccion)
    WHERE estado IN ('OBSERVADA', 'EVIDENCIAS_OBSERVADAS');
