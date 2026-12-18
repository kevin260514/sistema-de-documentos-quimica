-- SPEC-022: plantilla del aval con membrete. Las líneas con "# " son el título; las demás del encabezado van junto al
-- escudo. La versión 1 se conserva: la que se usa es la activa de mayor versión.
INSERT INTO plantilla_documento (id, tipo, version, contenido) VALUES (gen_random_uuid(), 'AVAL', 2, $plantilla$
UNIVERSIDAD CENTRAL DEL ECUADOR
FACULTAD DE INGENIERÍA QUÍMICA
Subdecanato
# AVAL DE PASANTÍA
# N.° {{numero}}
---
Quito, {{fecha}}

La Facultad de Ingeniería Química de la Universidad Central del Ecuador certifica que {{estudiante}}, con cédula de ciudadanía {{cedula}}, estudiante de {{semestre}} semestre de la carrera de {{carrera}}, realizó su pasantía en {{entidad}} (RUC o cédula {{identificacion_entidad}}), desde el {{fecha_inicio}} hasta el {{fecha_fin}}, con un total de {{horas}} horas, en el período académico {{periodo}}.

La Secretaría de la Facultad revisó y aprobó la solicitud y las evidencias de la pasantía, conforme al expediente registrado en el sistema.

Se otorga el presente aval para los fines académicos correspondientes.
---
______________________________
Subdecano(a)
Facultad de Ingeniería Química
$plantilla$);
