# Crea datos ficticios de demo: carrera, periodo activo y cuentas de estudiante, Secretaria, Subdecanato y administrador.
# Ejecutalo con el backend ya arrancado (Flyway crea las tablas al arrancar). Puede repetirse sin duplicar.
# Uso, desde la raiz del proyecto:
#   powershell -ExecutionPolicy Bypass -File scripts\demo-datos.ps1
# Contrasena de todas las cuentas: PasantiasDemo-2026!

# Sin ErrorActionPreference=Stop: en PowerShell 5.1 convierte la salida de error de docker en excepcion.
$sql = @'
BEGIN;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO carrera (id, nombre)
VALUES ('00000000-0000-4000-8000-000000000002', 'Quimica') ON CONFLICT DO NOTHING;
INSERT INTO periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
VALUES ('00000000-0000-4000-8000-000000000003', 'Periodo demo', current_date - 1, current_date + 90, true)
ON CONFLICT DO NOTHING;
INSERT INTO usuario (id, cedula, nombres, apellidos, correo, password_hash, debe_cambiar_password) VALUES
  ('00000000-0000-4000-8000-000000000011', '0000000011', 'Estudiante', 'Demo', 'estudiante.demo@example.com',
   crypt('PasantiasDemo-2026!', gen_salt('bf', 12)), false),
  ('00000000-0000-4000-8000-000000000021', '0000000021', 'Secretaria', 'Demo', 'secretaria.demo@example.com',
   crypt('PasantiasDemo-2026!', gen_salt('bf', 12)), false),
  ('00000000-0000-4000-8000-000000000031', '0000000031', 'Admin', 'Demo', 'admin.demo@example.com',
   crypt('PasantiasDemo-2026!', gen_salt('bf', 12)), false),
  ('00000000-0000-4000-8000-000000000041', '0000000041', 'Subdecano', 'Demo', 'subdecano.demo@example.com',
   crypt('PasantiasDemo-2026!', gen_salt('bf', 12)), false)
ON CONFLICT DO NOTHING;
INSERT INTO usuario_rol (usuario_id, rol) VALUES
  ('00000000-0000-4000-8000-000000000011', 'ESTUDIANTE'),
  ('00000000-0000-4000-8000-000000000021', 'SECRETARIO'),
  ('00000000-0000-4000-8000-000000000031', 'ADMIN'),
  ('00000000-0000-4000-8000-000000000041', 'SUBDECANO')
ON CONFLICT DO NOTHING;
INSERT INTO estudiante (id, usuario_id, carrera_id, nivel)
VALUES ('00000000-0000-4000-8000-000000000012', '00000000-0000-4000-8000-000000000011',
        '00000000-0000-4000-8000-000000000002', 6)
ON CONFLICT DO NOTHING;
COMMIT;
'@
$sql | docker exec -i pasantias-demo psql -U postgres -d pasantias -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron crear los datos. Arranca primero el backend (demo-backend.ps1).' }
Write-Host 'Listo. Entra en http://localhost:5173 con estudiante.demo, secretaria.demo, subdecano.demo o admin.demo @example.com (PasantiasDemo-2026!).'
