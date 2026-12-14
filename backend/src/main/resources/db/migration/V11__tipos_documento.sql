-- SPEC-010: documentos que se piden en cada etapa del trámite, configurables sin cambiar código.
CREATE TABLE tipo_documento (
    codigo      VARCHAR(50)  PRIMARY KEY,
    nombre      VARCHAR(150) NOT NULL,
    etapa       VARCHAR(12)  NOT NULL,
    obligatorio BOOLEAN      NOT NULL,
    orden       SMALLINT     NOT NULL,
    activo      BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_tipo_documento_codigo CHECK (codigo ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT ck_tipo_documento_etapa CHECK (etapa IN ('SOLICITUD', 'EVIDENCIAS'))
);

-- PROVISIONAL: lista pendiente de confirmar con la facultad. Se cambia con una migración nueva.
INSERT INTO tipo_documento (codigo, nombre, etapa, obligatorio, orden) VALUES
    ('CARTA_ACEPTACION', 'Carta de aceptación de la entidad receptora', 'SOLICITUD', TRUE, 1),
    ('PLAN_ACTIVIDADES', 'Plan de actividades de la pasantía', 'SOLICITUD', TRUE, 2),
    ('DOCUMENTO_ADICIONAL', 'Documento adicional', 'SOLICITUD', FALSE, 3);

-- NOT VALID: no revalida filas anteriores a este catálogo; sí exige el catálogo a las nuevas.
ALTER TABLE documento
    ADD CONSTRAINT fk_documento_tipo FOREIGN KEY (tipo) REFERENCES tipo_documento (codigo) NOT VALID;
