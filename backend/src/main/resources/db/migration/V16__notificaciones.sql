-- SPEC-017: avisos en el sistema y por correo en cada cambio de estado del trámite (RN31).

ALTER TABLE notificacion
    ADD COLUMN asunto            VARCHAR(150) NOT NULL DEFAULT 'Aviso',
    -- Rol con el que el destinatario abre el trámite (ESTUDIANTE, SECRETARIO o SUBDECANO).
    ADD COLUMN rol_destinatario  VARCHAR(20),
    ADD COLUMN leida_en          TIMESTAMPTZ,
    -- Bandeja de salida del correo: la tarea de envío toma las filas PENDIENTE.
    ADD COLUMN correo_estado     VARCHAR(10)  NOT NULL DEFAULT 'PENDIENTE',
    ADD COLUMN correo_intentos   SMALLINT     NOT NULL DEFAULT 0,
    ADD COLUMN correo_enviado_en TIMESTAMPTZ,
    ADD CONSTRAINT ck_notificacion_correo_estado CHECK (correo_estado IN ('PENDIENTE', 'ENVIADO', 'FALLIDO')),
    ADD CONSTRAINT ck_notificacion_correo_intentos CHECK (correo_intentos >= 0),
    ADD CONSTRAINT ck_notificacion_rol CHECK (rol_destinatario IN ('ESTUDIANTE', 'SECRETARIO', 'SUBDECANO')),
    ADD CONSTRAINT ck_notificacion_leida CHECK (leida = (leida_en IS NOT NULL)) NOT VALID;

-- Lo que la tarea de envío recorre en cada pasada.
CREATE INDEX ix_notificacion_correo_pendiente ON notificacion (creada_en) WHERE correo_estado = 'PENDIENTE';
-- La lista de avisos de cada usuario, del más reciente al más antiguo.
CREATE INDEX ix_notificacion_usuario_fecha ON notificacion (usuario_id, creada_en DESC);
