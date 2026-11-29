-- =====================================================================
-- V2: migracion de identificadores BIGINT a UUID
-- Sistema de Gestion de Pasantias - Facultad de Quimica, UCE
-- SPEC-001 | PostgreSQL 16 | Flyway (ejecucion transaccional)
-- Los UUID de registros nuevos se generan en la aplicacion.
-- No modificar V1. Ejecutar primero en una base de pruebas aislada.
-- =====================================================================

-- 0. Bloqueo de tablas durante la migracion para impedir escrituras concurrentes
LOCK TABLE auditoria, aval, carrera, documento, entidad_receptora,
    estudiante, firma, notificacion, pasantia, periodo_academico,
    plantilla_documento, revision, usuario, usuario_rol
    IN ACCESS EXCLUSIVE MODE;

-- 1. Generacion de UUID para usuario

ALTER TABLE usuario
    ADD COLUMN id_uuid UUID;

UPDATE usuario
SET id_uuid = gen_random_uuid();

ALTER TABLE usuario
    ALTER COLUMN id_uuid SET NOT NULL;

ALTER TABLE usuario
    ADD CONSTRAINT ux_usuario_id_uuid UNIQUE (id_uuid);
-- 2. Generacion de UUID para las demas entidades

DO $$
DECLARE
    nombre_tabla TEXT;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'carrera',
        'periodo_academico',
        'entidad_receptora',
        'pasantia',
        'documento',
        'revision',
        'aval',
        'firma',
        'plantilla_documento',
        'notificacion',
        'auditoria'
    ]
    LOOP
        EXECUTE format(
            'ALTER TABLE %I ADD COLUMN id_uuid UUID',
            nombre_tabla
        );

        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN id_uuid SET DEFAULT gen_random_uuid()',
            nombre_tabla
        );
    END LOOP;
END;
$$;
-- 3. Deshabilitacion temporal de triggers de inmutabilidad

ALTER TABLE auditoria
    DISABLE TRIGGER tg_auditoria_inmutable;

ALTER TABLE revision
    DISABLE TRIGGER tg_revision_inmutable;

ALTER TABLE documento
    DISABLE TRIGGER tg_documento_inmutable;

ALTER TABLE firma
    DISABLE TRIGGER tg_firma_inmutable;
-- 4. Completar identificadores UUID y garantizar integridad

DO $$
DECLARE
    nombre_tabla TEXT;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'carrera',
        'periodo_academico',
        'entidad_receptora',
        'pasantia',
        'documento',
        'revision',
        'aval',
        'firma',
        'plantilla_documento',
        'notificacion',
        'auditoria'
    ]
    LOOP
        EXECUTE format(
            'UPDATE %I SET id_uuid = gen_random_uuid()
             WHERE id_uuid IS NULL',
            nombre_tabla
        );

        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN id_uuid SET NOT NULL',
            nombre_tabla
        );

        EXECUTE format(
            'ALTER TABLE %I ADD CONSTRAINT %I UNIQUE (id_uuid)',
            nombre_tabla,
            'ux_' || nombre_tabla || '_id_uuid'
        );

        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN id_uuid DROP DEFAULT',
            nombre_tabla
        );
    END LOOP;
END;
$$;
-- 5. Generacion del identificador propio de estudiante

ALTER TABLE estudiante
    ADD COLUMN id_uuid UUID;

UPDATE estudiante
SET id_uuid = gen_random_uuid()
WHERE id_uuid IS NULL;

ALTER TABLE estudiante
    ALTER COLUMN id_uuid SET NOT NULL;

ALTER TABLE estudiante
    ADD CONSTRAINT ux_estudiante_id_uuid
    UNIQUE (id_uuid);
-- 6. Migracion de llaves foraneas de identidad

-- 6.1 Relacion usuario_rol -> usuario

ALTER TABLE usuario_rol
    ADD COLUMN usuario_id_uuid UUID;

UPDATE usuario_rol AS ur
SET usuario_id_uuid = u.id_uuid
FROM usuario AS u
WHERE ur.usuario_id = u.id;

ALTER TABLE usuario_rol
    ALTER COLUMN usuario_id_uuid SET NOT NULL;


-- 6.2 Relacion estudiante -> usuario

ALTER TABLE estudiante
    ADD COLUMN usuario_id_uuid UUID;

UPDATE estudiante AS e
SET usuario_id_uuid = u.id_uuid
FROM usuario AS u
WHERE e.usuario_id = u.id;

ALTER TABLE estudiante
    ALTER COLUMN usuario_id_uuid SET NOT NULL;


-- 6.3 Relacion estudiante -> carrera

ALTER TABLE estudiante
    ADD COLUMN carrera_id_uuid UUID;

UPDATE estudiante AS e
SET carrera_id_uuid = c.id_uuid
FROM carrera AS c
WHERE e.carrera_id = c.id;

ALTER TABLE estudiante
    ALTER COLUMN carrera_id_uuid SET NOT NULL;
-- 7. Migracion de llaves foraneas de pasantia

-- 7.1 Relacion pasantia -> estudiante

ALTER TABLE pasantia
    ADD COLUMN estudiante_id_uuid UUID;

UPDATE pasantia AS p
SET estudiante_id_uuid = e.id_uuid
FROM estudiante AS e
WHERE p.estudiante_id = e.usuario_id;

ALTER TABLE pasantia
    ALTER COLUMN estudiante_id_uuid SET NOT NULL;


-- 7.2 Relacion pasantia -> periodo_academico

ALTER TABLE pasantia
    ADD COLUMN periodo_id_uuid UUID;

UPDATE pasantia AS p
SET periodo_id_uuid = pa.id_uuid
FROM periodo_academico AS pa
WHERE p.periodo_id = pa.id;

ALTER TABLE pasantia
    ALTER COLUMN periodo_id_uuid SET NOT NULL;


-- 7.3 Relacion pasantia -> entidad_receptora

ALTER TABLE pasantia
    ADD COLUMN entidad_id_uuid UUID;

UPDATE pasantia AS p
SET entidad_id_uuid = er.id_uuid
FROM entidad_receptora AS er
WHERE p.entidad_id = er.id;

-- 8. Migracion de llaves foraneas de documentos y revisiones

-- 8.1 Relacion documento -> pasantia

ALTER TABLE documento
    ADD COLUMN pasantia_id_uuid UUID;

UPDATE documento AS d
SET pasantia_id_uuid = p.id_uuid
FROM pasantia AS p
WHERE d.pasantia_id = p.id;

ALTER TABLE documento
    ALTER COLUMN pasantia_id_uuid SET NOT NULL;


-- 8.2 Relacion documento -> usuario

ALTER TABLE documento
    ADD COLUMN subido_por_uuid UUID;

UPDATE documento AS d
SET subido_por_uuid = u.id_uuid
FROM usuario AS u
WHERE d.subido_por = u.id;

ALTER TABLE documento
    ALTER COLUMN subido_por_uuid SET NOT NULL;


-- 8.3 Relacion revision -> pasantia

ALTER TABLE revision
    ADD COLUMN pasantia_id_uuid UUID;

UPDATE revision AS r
SET pasantia_id_uuid = p.id_uuid
FROM pasantia AS p
WHERE r.pasantia_id = p.id;

ALTER TABLE revision
    ALTER COLUMN pasantia_id_uuid SET NOT NULL;


-- 8.4 Relacion revision -> usuario

ALTER TABLE revision
    ADD COLUMN revisor_id_uuid UUID;

UPDATE revision AS r
SET revisor_id_uuid = u.id_uuid
FROM usuario AS u
WHERE r.revisor_id = u.id;

ALTER TABLE revision
    ALTER COLUMN revisor_id_uuid SET NOT NULL;
-- 9. Migracion de llaves foraneas de avales y firmas

-- 9.1 Relacion aval -> pasantia

ALTER TABLE aval
    ADD COLUMN pasantia_id_uuid UUID;

UPDATE aval AS a
SET pasantia_id_uuid = p.id_uuid
FROM pasantia AS p
WHERE a.pasantia_id = p.id;

ALTER TABLE aval
    ALTER COLUMN pasantia_id_uuid SET NOT NULL;


-- 9.2 Relacion aval -> usuario

ALTER TABLE aval
    ADD COLUMN creado_por_uuid UUID;

UPDATE aval AS a
SET creado_por_uuid = u.id_uuid
FROM usuario AS u
WHERE a.creado_por = u.id;

ALTER TABLE aval
    ALTER COLUMN creado_por_uuid SET NOT NULL;


-- 9.3 Relacion firma -> aval

ALTER TABLE firma
    ADD COLUMN aval_id_uuid UUID;

UPDATE firma AS f
SET aval_id_uuid = a.id_uuid
FROM aval AS a
WHERE f.aval_id = a.id;

ALTER TABLE firma
    ALTER COLUMN aval_id_uuid SET NOT NULL;


-- 9.4 Relacion firma -> usuario

ALTER TABLE firma
    ADD COLUMN firmante_id_uuid UUID;

UPDATE firma AS f
SET firmante_id_uuid = u.id_uuid
FROM usuario AS u
WHERE f.firmante_id = u.id;

ALTER TABLE firma
    ALTER COLUMN firmante_id_uuid SET NOT NULL;

-- 10. Migracion de llaves foraneas de notificaciones y auditoria

-- 10.1 Relacion notificacion -> usuario

ALTER TABLE notificacion
    ADD COLUMN usuario_id_uuid UUID;

UPDATE notificacion AS n
SET usuario_id_uuid = u.id_uuid
FROM usuario AS u
WHERE n.usuario_id = u.id;

ALTER TABLE notificacion
    ALTER COLUMN usuario_id_uuid SET NOT NULL;


-- 10.2 Relacion notificacion -> pasantia

ALTER TABLE notificacion
    ADD COLUMN pasantia_id_uuid UUID;

UPDATE notificacion AS n
SET pasantia_id_uuid = p.id_uuid
FROM pasantia AS p
WHERE n.pasantia_id = p.id;


-- 10.3 Relacion auditoria -> usuario

ALTER TABLE auditoria
    ADD COLUMN usuario_id_uuid UUID;

UPDATE auditoria AS a
SET usuario_id_uuid = u.id_uuid
FROM usuario AS u
WHERE a.usuario_id = u.id;
-- 10.4 Validacion de referencias opcionales
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pasantia
               WHERE (entidad_id IS NULL) <> (entidad_id_uuid IS NULL))
       OR EXISTS (SELECT 1 FROM notificacion
                  WHERE (pasantia_id IS NULL) <> (pasantia_id_uuid IS NULL))
       OR EXISTS (SELECT 1 FROM auditoria
                  WHERE (usuario_id IS NULL) <> (usuario_id_uuid IS NULL)) THEN
        RAISE EXCEPTION 'Referencias opcionales sin correspondencia UUID';
    END IF;
END;
$$;

-- 10.5 Conservacion del mapeo historico de identificadores
-- Tabla tecnica: no tiene FK a las entidades para conservar la correspondencia
-- incluso si se elimina una entidad en el futuro.
CREATE TABLE migracion_uuid_mapeo (
    entidad VARCHAR(60) NOT NULL,
    id_bigint BIGINT NOT NULL,
    id_uuid UUID NOT NULL,
    CONSTRAINT migracion_uuid_mapeo_pkey PRIMARY KEY (entidad, id_bigint),
    CONSTRAINT ux_migracion_uuid_mapeo UNIQUE (entidad, id_uuid)
);

DO $$
DECLARE
    nombre_tabla TEXT;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'usuario', 'carrera', 'periodo_academico', 'entidad_receptora',
        'pasantia', 'documento', 'revision', 'aval', 'firma',
        'plantilla_documento', 'notificacion', 'auditoria'
    ]
    LOOP
        EXECUTE format(
            'INSERT INTO migracion_uuid_mapeo (entidad, id_bigint, id_uuid)
             SELECT %L, id, id_uuid FROM %I',
            nombre_tabla, nombre_tabla
        );
    END LOOP;
END;
$$;

INSERT INTO migracion_uuid_mapeo (entidad, id_bigint, id_uuid)
SELECT 'estudiante', usuario_id, id_uuid FROM estudiante;

-- Impedir cambios ordinarios en el mapeo, reutilizando la funcion de V1.
CREATE TRIGGER tg_migracion_uuid_mapeo_inmutable
    BEFORE INSERT OR UPDATE OR DELETE ON migracion_uuid_mapeo
    FOR EACH ROW EXECUTE FUNCTION bloquear_modificacion();

-- 11. Migracion de referencias polimorficas de auditoria
ALTER TABLE auditoria ADD COLUMN entidad_id_uuid UUID;

UPDATE auditoria AS a
SET entidad_id_uuid = m.id_uuid
FROM migracion_uuid_mapeo AS m
WHERE lower(btrim(a.entidad)) = m.entidad
  AND a.entidad_id = m.id_bigint;

-- Fallar de forma segura si hay una referencia sin correspondencia.
-- No inventar UUID ni eliminar referencias historicas desconocidas.
DO $$
DECLARE
    pendientes BIGINT;
BEGIN
    SELECT count(*) INTO pendientes
    FROM auditoria
    WHERE entidad_id IS NOT NULL AND entidad_id_uuid IS NULL;

    IF pendientes > 0 THEN
        RAISE EXCEPTION 'Existen % referencias de auditoria sin correspondencia UUID', pendientes;
    END IF;
END;
$$;

-- 12. Eliminacion de llaves foraneas originales

ALTER TABLE usuario_rol
    DROP CONSTRAINT usuario_rol_usuario_id_fkey;

ALTER TABLE estudiante
    DROP CONSTRAINT estudiante_usuario_id_fkey,
    DROP CONSTRAINT estudiante_carrera_id_fkey;

ALTER TABLE pasantia
    DROP CONSTRAINT pasantia_estudiante_id_fkey,
    DROP CONSTRAINT pasantia_periodo_id_fkey,
    DROP CONSTRAINT pasantia_entidad_id_fkey;

ALTER TABLE documento
    DROP CONSTRAINT documento_pasantia_id_fkey,
    DROP CONSTRAINT documento_subido_por_fkey;

ALTER TABLE revision
    DROP CONSTRAINT revision_pasantia_id_fkey,
    DROP CONSTRAINT revision_revisor_id_fkey;

ALTER TABLE aval
    DROP CONSTRAINT aval_pasantia_id_fkey,
    DROP CONSTRAINT aval_creado_por_fkey;

ALTER TABLE firma
    DROP CONSTRAINT firma_aval_id_fkey,
    DROP CONSTRAINT firma_firmante_id_fkey;

ALTER TABLE notificacion
    DROP CONSTRAINT notificacion_usuario_id_fkey,
    DROP CONSTRAINT notificacion_pasantia_id_fkey;

ALTER TABLE auditoria
    DROP CONSTRAINT auditoria_usuario_id_fkey;
-- 13. Eliminacion de claves primarias originales

ALTER TABLE usuario
    DROP CONSTRAINT usuario_pkey;

ALTER TABLE usuario_rol
    DROP CONSTRAINT usuario_rol_pkey;

ALTER TABLE carrera
    DROP CONSTRAINT carrera_pkey;

ALTER TABLE periodo_academico
    DROP CONSTRAINT periodo_academico_pkey;

ALTER TABLE entidad_receptora
    DROP CONSTRAINT entidad_receptora_pkey;

ALTER TABLE estudiante
    DROP CONSTRAINT estudiante_pkey;

ALTER TABLE pasantia
    DROP CONSTRAINT pasantia_pkey;

ALTER TABLE documento
    DROP CONSTRAINT documento_pkey;

ALTER TABLE revision
    DROP CONSTRAINT revision_pkey;

ALTER TABLE aval
    DROP CONSTRAINT aval_pkey;

ALTER TABLE firma
    DROP CONSTRAINT firma_pkey;

ALTER TABLE plantilla_documento
    DROP CONSTRAINT plantilla_documento_pkey;

ALTER TABLE notificacion
    DROP CONSTRAINT notificacion_pkey;

ALTER TABLE auditoria
    DROP CONSTRAINT auditoria_pkey;
-- 14. Sustitucion de identificadores originales

DO $$
DECLARE
    nombre_tabla TEXT;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'usuario',
        'carrera',
        'periodo_academico',
        'entidad_receptora',
        'pasantia',
        'documento',
        'revision',
        'aval',
        'firma',
        'plantilla_documento',
        'notificacion',
        'auditoria'
    ]
    LOOP
        EXECUTE format(
            'ALTER TABLE %I DROP COLUMN id',
            nombre_tabla
        );

        EXECUTE format(
            'ALTER TABLE %I RENAME COLUMN id_uuid TO id',
            nombre_tabla
        );
    END LOOP;
END;
$$;

-- 14.1 Identificador propio de estudiante

ALTER TABLE estudiante
    RENAME COLUMN id_uuid TO id;
-- 15. Sustitucion de columnas de llaves foraneas

ALTER TABLE usuario_rol
    DROP COLUMN usuario_id;

ALTER TABLE usuario_rol
    RENAME COLUMN usuario_id_uuid TO usuario_id;


ALTER TABLE estudiante
    DROP COLUMN usuario_id,
    DROP COLUMN carrera_id;

ALTER TABLE estudiante
    RENAME COLUMN usuario_id_uuid TO usuario_id;

ALTER TABLE estudiante
    RENAME COLUMN carrera_id_uuid TO carrera_id;


ALTER TABLE pasantia
    DROP COLUMN estudiante_id,
    DROP COLUMN periodo_id,
    DROP COLUMN entidad_id;

ALTER TABLE pasantia
    RENAME COLUMN estudiante_id_uuid TO estudiante_id;

ALTER TABLE pasantia
    RENAME COLUMN periodo_id_uuid TO periodo_id;

ALTER TABLE pasantia
    RENAME COLUMN entidad_id_uuid TO entidad_id;


ALTER TABLE documento
    DROP COLUMN pasantia_id,
    DROP COLUMN subido_por;

ALTER TABLE documento
    RENAME COLUMN pasantia_id_uuid TO pasantia_id;

ALTER TABLE documento
    RENAME COLUMN subido_por_uuid TO subido_por;


ALTER TABLE revision
    DROP COLUMN pasantia_id,
    DROP COLUMN revisor_id;

ALTER TABLE revision
    RENAME COLUMN pasantia_id_uuid TO pasantia_id;

ALTER TABLE revision
    RENAME COLUMN revisor_id_uuid TO revisor_id;


ALTER TABLE aval
    DROP COLUMN pasantia_id,
    DROP COLUMN creado_por;

ALTER TABLE aval
    RENAME COLUMN pasantia_id_uuid TO pasantia_id;

ALTER TABLE aval
    RENAME COLUMN creado_por_uuid TO creado_por;


ALTER TABLE firma
    DROP COLUMN aval_id,
    DROP COLUMN firmante_id;

ALTER TABLE firma
    RENAME COLUMN aval_id_uuid TO aval_id;

ALTER TABLE firma
    RENAME COLUMN firmante_id_uuid TO firmante_id;


ALTER TABLE notificacion
    DROP COLUMN usuario_id,
    DROP COLUMN pasantia_id;

ALTER TABLE notificacion
    RENAME COLUMN usuario_id_uuid TO usuario_id;

ALTER TABLE notificacion
    RENAME COLUMN pasantia_id_uuid TO pasantia_id;


ALTER TABLE auditoria
    DROP COLUMN usuario_id,
    DROP COLUMN entidad_id;

ALTER TABLE auditoria
    RENAME COLUMN usuario_id_uuid TO usuario_id;

ALTER TABLE auditoria
    RENAME COLUMN entidad_id_uuid TO entidad_id;
-- 16. Reconstruccion de claves primarias con UUID

DO $$
DECLARE
    nombre_tabla TEXT;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'usuario',
        'carrera',
        'periodo_academico',
        'entidad_receptora',
        'estudiante',
        'pasantia',
        'documento',
        'revision',
        'aval',
        'firma',
        'plantilla_documento',
        'notificacion',
        'auditoria'
    ]
    LOOP
        EXECUTE format(
            'ALTER TABLE %I DROP CONSTRAINT %I',
            nombre_tabla,
            'ux_' || nombre_tabla || '_id_uuid'
        );

        EXECUTE format(
            'ALTER TABLE %I ADD CONSTRAINT %I PRIMARY KEY (id)',
            nombre_tabla,
            nombre_tabla || '_pkey'
        );
    END LOOP;
END;
$$;

-- 16.1 Reconstruccion de clave primaria compuesta

ALTER TABLE usuario_rol
    ADD CONSTRAINT usuario_rol_pkey
    PRIMARY KEY (usuario_id, rol);

-- 16.2 Un usuario solo puede tener un perfil estudiantil

ALTER TABLE estudiante
    ADD CONSTRAINT ux_estudiante_usuario
    UNIQUE (usuario_id);

-- 17. Reconstruccion de llaves foraneas con UUID

ALTER TABLE usuario_rol
    ADD CONSTRAINT usuario_rol_usuario_id_fkey
    FOREIGN KEY (usuario_id) REFERENCES usuario(id);

ALTER TABLE estudiante
    ADD CONSTRAINT estudiante_usuario_id_fkey
    FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    ADD CONSTRAINT estudiante_carrera_id_fkey
    FOREIGN KEY (carrera_id) REFERENCES carrera(id);

ALTER TABLE pasantia
    ADD CONSTRAINT pasantia_estudiante_id_fkey
    FOREIGN KEY (estudiante_id) REFERENCES estudiante(id),
    ADD CONSTRAINT pasantia_periodo_id_fkey
    FOREIGN KEY (periodo_id) REFERENCES periodo_academico(id),
    ADD CONSTRAINT pasantia_entidad_id_fkey
    FOREIGN KEY (entidad_id) REFERENCES entidad_receptora(id);

ALTER TABLE documento
    ADD CONSTRAINT documento_pasantia_id_fkey
    FOREIGN KEY (pasantia_id) REFERENCES pasantia(id),
    ADD CONSTRAINT documento_subido_por_fkey
    FOREIGN KEY (subido_por) REFERENCES usuario(id);

ALTER TABLE revision
    ADD CONSTRAINT revision_pasantia_id_fkey
    FOREIGN KEY (pasantia_id) REFERENCES pasantia(id),
    ADD CONSTRAINT revision_revisor_id_fkey
    FOREIGN KEY (revisor_id) REFERENCES usuario(id);

ALTER TABLE aval
    ADD CONSTRAINT aval_pasantia_id_fkey
    FOREIGN KEY (pasantia_id) REFERENCES pasantia(id),
    ADD CONSTRAINT aval_creado_por_fkey
    FOREIGN KEY (creado_por) REFERENCES usuario(id);

ALTER TABLE firma
    ADD CONSTRAINT firma_aval_id_fkey
    FOREIGN KEY (aval_id) REFERENCES aval(id),
    ADD CONSTRAINT firma_firmante_id_fkey
    FOREIGN KEY (firmante_id) REFERENCES usuario(id);

ALTER TABLE notificacion
    ADD CONSTRAINT notificacion_usuario_id_fkey
    FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    ADD CONSTRAINT notificacion_pasantia_id_fkey
    FOREIGN KEY (pasantia_id) REFERENCES pasantia(id);

ALTER TABLE auditoria
    ADD CONSTRAINT auditoria_usuario_id_fkey
    FOREIGN KEY (usuario_id) REFERENCES usuario(id);

-- 18. Restauracion de restricciones e indices

-- 18.1 Restricciones de pasantia

ALTER TABLE pasantia
    ADD CONSTRAINT ck_pasantia_completa CHECK (
        estado = 'BORRADOR' OR (
            entidad_id IS NOT NULL AND
            tutor_empresarial IS NOT NULL AND
            fecha_inicio IS NOT NULL AND
            fecha_fin IS NOT NULL AND
            horas IS NOT NULL
        )
    );

CREATE UNIQUE INDEX ux_pasantia_una_activa
    ON pasantia (estudiante_id)
    WHERE estado NOT IN ('FINALIZADA', 'VENCIDA');

CREATE INDEX ix_pasantia_periodo
    ON pasantia (periodo_id);


-- 18.2 Restricciones de documentos

ALTER TABLE documento
    ADD CONSTRAINT ux_documento_version
    UNIQUE (pasantia_id, tipo, version);

CREATE INDEX ix_documento_pasantia
    ON documento (pasantia_id);


-- 18.3 Indices de revisiones

CREATE INDEX ix_revision_pasantia
    ON revision (pasantia_id);


-- 18.4 Restricciones de avales

CREATE UNIQUE INDEX ux_aval_uno_vigente
    ON aval (pasantia_id)
    WHERE estado IN ('PENDIENTE_FIRMA', 'FIRMADO');


-- 18.5 Indices de firmas

CREATE INDEX ix_firma_aval
    ON firma (aval_id);


-- 18.6 Indices de notificaciones

CREATE INDEX ix_notificacion_usuario
    ON notificacion (usuario_id, leida);


-- 18.7 Indices de auditoria

CREATE INDEX ix_auditoria_entidad
    ON auditoria (entidad, entidad_id);
-- 19. Restablecimiento de triggers de inmutabilidad

ALTER TABLE auditoria
    ENABLE TRIGGER tg_auditoria_inmutable;

ALTER TABLE revision
    ENABLE TRIGGER tg_revision_inmutable;

ALTER TABLE documento
    ENABLE TRIGGER tg_documento_inmutable;

ALTER TABLE firma
    ENABLE TRIGGER tg_firma_inmutable;

-- 20. Verificacion final de correspondencias de identificadores
DO $$
DECLARE
    nombre_tabla TEXT;
    diferencias BOOLEAN;
BEGIN
    FOREACH nombre_tabla IN ARRAY ARRAY[
        'usuario', 'carrera', 'periodo_academico', 'entidad_receptora',
        'estudiante', 'pasantia', 'documento', 'revision', 'aval', 'firma',
        'plantilla_documento', 'notificacion', 'auditoria'
    ]
    LOOP
        EXECUTE format(
            'SELECT EXISTS (
                 SELECT 1 FROM %I t
                 FULL JOIN (SELECT id_uuid FROM migracion_uuid_mapeo
                            WHERE entidad = %L) m ON t.id = m.id_uuid
                 WHERE t.id IS NULL OR m.id_uuid IS NULL
             )', nombre_tabla, nombre_tabla
        ) INTO diferencias;
        IF diferencias THEN
            RAISE EXCEPTION 'Mapeo UUID incompleto para %', nombre_tabla;
        END IF;
    END LOOP;
END;
$$;
