-- SPEC-016: aval de la pasantía (T12, T13 y T14; A01, A02 y A03).

-- Numeración anual de avales (AVAL-FQ-2026-001). La fila del año se bloquea al incrementarla, de modo que dos
-- avales simultáneos no repiten número, y un rollback devuelve el número sin dejar huecos.
CREATE TABLE contador_aval (
    anio   SMALLINT PRIMARY KEY,
    ultimo INTEGER  NOT NULL,
    CONSTRAINT ck_contador_aval_ultimo CHECK (ultimo > 0)
);

-- Quién firmó, rechazó o anuló el aval, y cuándo.
ALTER TABLE aval
    ADD COLUMN resuelto_por UUID REFERENCES usuario (id),
    ADD COLUMN resuelto_en  TIMESTAMPTZ;

-- NOT VALID: lo exige a los avales que cambien desde ahora, sin revalidar datos anteriores.
ALTER TABLE aval
    ADD CONSTRAINT ck_aval_resuelto CHECK (
        (estado = 'PENDIENTE_FIRMA' AND resuelto_por IS NULL AND resuelto_en IS NULL)
        OR (estado <> 'PENDIENTE_FIRMA' AND resuelto_por IS NOT NULL AND resuelto_en IS NOT NULL)
    ) NOT VALID;

-- PROVISIONAL: texto pendiente de confirmar con la facultad. Se cambia con una plantilla de versión nueva.
-- Formato: encabezado, cuerpo y cierre separados por una línea "---"; los párrafos del cuerpo, por una línea vacía.
INSERT INTO plantilla_documento (id, tipo, version, contenido) VALUES (gen_random_uuid(), 'AVAL', 1, $plantilla$
UNIVERSIDAD CENTRAL DEL ECUADOR
FACULTAD DE QUÍMICA
AVAL DE PASANTÍA N.° {{numero}}
---
Quito, {{fecha}}

La Facultad de Química de la Universidad Central del Ecuador certifica que {{estudiante}}, con cédula de ciudadanía {{cedula}}, estudiante de la carrera de {{carrera}}, realizó su pasantía en {{entidad}} (RUC o cédula {{identificacion_entidad}}), desde el {{fecha_inicio}} hasta el {{fecha_fin}}, con un total de {{horas}} horas, en el período académico {{periodo}}.

Secretaría de la Facultad revisó y aprobó la solicitud y las evidencias de la pasantía, conforme al expediente registrado en el sistema.

Se otorga el presente aval para los fines académicos correspondientes.
---
______________________________
Subdecano(a) de la Facultad de Química
$plantilla$);
