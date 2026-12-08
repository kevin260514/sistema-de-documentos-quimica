-- SPEC-009: el RUC identifica a la entidad receptora que el estudiante registra en su borrador.
-- Varias filas con RUC nulo siguen permitidas (entidades heredadas sin RUC).
ALTER TABLE entidad_receptora
    ADD CONSTRAINT ux_entidad_receptora_ruc UNIQUE (ruc),
    ADD CONSTRAINT ck_entidad_receptora_ruc CHECK (ruc ~ '^[0-9]{13}$');
