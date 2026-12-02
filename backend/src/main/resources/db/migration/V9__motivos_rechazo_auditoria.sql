ALTER TABLE auditoria
    ADD COLUMN motivo_rechazo VARCHAR(32),
    ADD CONSTRAINT ck_auditoria_motivo_rechazo CHECK (
        motivo_rechazo IN ('DATOS_INVALIDOS', 'CUENTA_PROTEGIDA', 'CUENTA_NO_ENCONTRADA', 'DATOS_DUPLICADOS')
    );

CREATE INDEX ix_auditoria_usuarios_rechazos
    ON auditoria (fecha DESC, id DESC)
    WHERE entidad = 'USUARIO' AND rol_efectivo = 'ADMIN' AND motivo_rechazo IS NOT NULL;
