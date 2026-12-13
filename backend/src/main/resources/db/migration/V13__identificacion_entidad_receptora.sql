-- La entidad receptora se identifica por RUC (13 dígitos) o por cédula (10 dígitos) si es una persona natural sin RUC.
-- Los dígitos verificadores se validan en la aplicación (IdentificacionEcuatoriana); aquí solo la forma.
ALTER TABLE entidad_receptora RENAME COLUMN ruc TO identificacion;
ALTER TABLE entidad_receptora RENAME CONSTRAINT ux_entidad_receptora_ruc TO ux_entidad_receptora_identificacion;
ALTER TABLE entidad_receptora DROP CONSTRAINT ck_entidad_receptora_ruc;
ALTER TABLE entidad_receptora
    ADD CONSTRAINT ck_entidad_receptora_identificacion CHECK (identificacion ~ '^([0-9]{10}|[0-9]{13})$');
