-- SPEC-018: cancelar un trámite (T17). CANCELADA es un estado final que libera al estudiante para un trámite nuevo.

ALTER TABLE pasantia DROP CONSTRAINT ck_pasantia_estado;
ALTER TABLE pasantia ADD CONSTRAINT ck_pasantia_estado CHECK (estado IN (
    'BORRADOR', 'ENVIADA', 'OBSERVADA', 'APROBADA',
    'EVIDENCIAS_ENVIADAS', 'EVIDENCIAS_OBSERVADAS', 'EVIDENCIAS_APROBADAS',
    'AVAL_PENDIENTE_FIRMA', 'FINALIZADA', 'VENCIDA', 'CANCELADA'));

-- Un borrador incompleto que nunca se envió también se puede cancelar.
ALTER TABLE pasantia DROP CONSTRAINT ck_pasantia_completa;
ALTER TABLE pasantia ADD CONSTRAINT ck_pasantia_completa CHECK (
    estado IN ('BORRADOR', 'CANCELADA') OR (
        entidad_id IS NOT NULL AND tutor_empresarial IS NOT NULL AND
        fecha_inicio IS NOT NULL AND fecha_fin IS NOT NULL AND horas IS NOT NULL));

ALTER TABLE pasantia DROP CONSTRAINT ck_pasantia_enviada;
ALTER TABLE pasantia
    ADD CONSTRAINT ck_pasantia_enviada CHECK (estado IN ('BORRADOR', 'CANCELADA') OR enviada_en IS NOT NULL) NOT VALID;

-- RN6: un trámite cancelado ya no cuenta como activo.
DROP INDEX ux_pasantia_una_activa;
CREATE UNIQUE INDEX ux_pasantia_una_activa
    ON pasantia (estudiante_id) WHERE estado NOT IN ('FINALIZADA', 'VENCIDA', 'CANCELADA');

-- Quién canceló, cuándo y por qué.
ALTER TABLE pasantia
    ADD COLUMN cancelada_en       TIMESTAMPTZ,
    ADD COLUMN cancelada_por      UUID REFERENCES usuario (id),
    ADD COLUMN motivo_cancelacion TEXT,
    ADD CONSTRAINT ck_pasantia_cancelada CHECK (
        (estado = 'CANCELADA') = (cancelada_en IS NOT NULL AND cancelada_por IS NOT NULL
                                  AND length(btrim(coalesce(motivo_cancelacion, ''))) > 0));
