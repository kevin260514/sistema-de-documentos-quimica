-- Existing rows predate the capture of the effective actor role.
ALTER TABLE auditoria ADD COLUMN rol_efectivo VARCHAR(20);

COMMENT ON COLUMN auditoria.rol_efectivo IS
    'Effective role recorded when the event occurred, when available.';
