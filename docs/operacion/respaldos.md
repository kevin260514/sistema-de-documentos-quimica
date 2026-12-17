# Respaldos cifrados

El respaldo contiene la base PostgreSQL y los documentos guardados en el volumen `archivos`. `scripts/respaldar.ps1` crea un paquete ZIP temporal y lo cifra con [age](https://github.com/FiloSottile/age). El ZIP y los temporales se eliminan al terminar; el destino debe ser una unidad o carpeta fuera del servidor (por ejemplo, un recurso de red con acceso restringido).

## Preparación

1. Instala Docker Compose y age en el servidor.
2. Genera una identidad age en un equipo seguro: `age-keygen -o pasantias-age.txt`. Guarda el archivo privado fuera del servidor y conserva una copia protegida. La clave pública que imprime el comando se usa como destinatario.
3. Copia `.env.example` a `.env`, configura los secretos reales y arranca los servicios con `docker compose up -d`.
4. El destino necesita espacio para respaldos diarios. Define una política de retención en ese almacenamiento y limita su acceso; este script no borra respaldos anteriores.

## Crear un respaldo

Desde la raíz del repositorio, usando la clave pública `age1...` y un destino externo:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\respaldar.ps1 `
  -Accion Crear `
  -Destinatario age1... `
  -Destino \\servidor-respaldos\pasantias
```

El archivo creado tiene el formato `pasantias-AAAAMMDD-HHMMSS.zip.age`. Programa este comando una vez al día con el Programador de tareas de Windows o el planificador del servidor. Configura la tarea para ejecutarse con una cuenta que pueda leer el destino y usar Docker; no pongas la clave privada en el servidor. La clave pública no permite descifrar.

## Restaurar y verificar

La restauración sobrescribe datos de la aplicación. Hazla en un entorno aislado con PostgreSQL vacío, backend detenido y almacenamiento vacío. Nunca la ejecutes sobre producción para probar un respaldo.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\respaldar.ps1 `
  -Accion Restaurar `
  -Archivo \\servidor-respaldos\pasantias\pasantias-AAAAMMDD-HHMMSS.zip.age `
  -Identidad C:\ruta-segura\pasantias-age.txt `
  -ConfirmarRestauracion
```

El proceso falla de forma segura si no se incluye `-ConfirmarRestauracion`. Tras restaurar, verifica que Flyway no reporte migraciones pendientes, inicia sesión con una cuenta de prueba, abre un expediente existente y descarga al menos un documento y un aval. Registra fecha, respaldo restaurado, duración y resultado. Un respaldo solo cuenta como recuperable después de completar esta prueba en un ambiente vacío.

### Verificación local

El 17-12-2026 se probó el script completo en un proyecto Docker aislado y desechable: se cifró un respaldo con `age`, se vació el esquema y el volumen de archivos, y se restauró desde el paquete cifrado. La verificación recuperó las cuatro cuentas ficticias, Flyway en versión 18 y un archivo de prueba. Esta comprobación valida el procedimiento local; cada operador debe repetirla en el entorno de destino antes de depender de respaldos operativos.

## Límites

- Se respaldan PostgreSQL y `/data/archivos`; no se incluyen `.env`, certificados TLS, configuración del host ni Mailpit.
- Mantén la clave privada age separada del servidor y del destino. Si se pierde, los respaldos cifrados no se pueden recuperar.
- Usa un único proceso de respaldo/restauración a la vez. Durante la captura, evita cargas de documentos y escrituras de usuarios para conservar la coherencia entre la base y los archivos.
- La restauración usa `pg_restore --clean`; apunta únicamente a una base vacía o desechable.
