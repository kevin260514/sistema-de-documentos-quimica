-- SPEC-015: evidencias de la pasantía (T06, T08, T09, T10).

-- Fecha del último envío de evidencias (T06 y T10); la bandeja de Secretaría ordena por ella.
ALTER TABLE pasantia ADD COLUMN evidencias_enviadas_en TIMESTAMPTZ;

-- NOT VALID: lo exige a los trámites que lleguen a estos estados desde ahora, sin revalidar datos anteriores.
ALTER TABLE pasantia
    ADD CONSTRAINT ck_pasantia_evidencias_enviadas CHECK (
        estado NOT IN ('EVIDENCIAS_ENVIADAS', 'EVIDENCIAS_OBSERVADAS', 'EVIDENCIAS_APROBADAS')
        OR evidencias_enviadas_en IS NOT NULL
    ) NOT VALID;

-- PROVISIONAL: lista pendiente de confirmar con la facultad. Se cambia con una migración nueva.
INSERT INTO tipo_documento (codigo, nombre, etapa, obligatorio, orden) VALUES
    ('INFORME_FINAL', 'Informe final de la pasantía', 'EVIDENCIAS', TRUE, 1),
    ('CERTIFICADO_ENTIDAD', 'Certificado de cumplimiento de la entidad receptora', 'EVIDENCIAS', TRUE, 2),
    ('REGISTRO_ASISTENCIA', 'Registro de asistencia', 'EVIDENCIAS', FALSE, 3);
