# Arranca PostgreSQL y Mailpit (Docker) y el backend en modo demo local.
# Los correos de los avisos no salen a internet: se ven en http://localhost:8025 (Mailpit).
# Uso, desde la raiz del proyecto:
#   powershell -ExecutionPolicy Bypass -File scripts\demo-backend.ps1
# Compatible con Windows PowerShell 5.1. Datos ficticios: no usar con datos reales.

# Sin ErrorActionPreference=Stop: en PowerShell 5.1 convierte la salida de error de docker en excepcion.
$contenedor = 'pasantias-demo'
$claveDb = 'demo-local-2026'

# 1. Base de datos: crea el contenedor la primera vez y lo reutiliza despues.
docker container inspect $contenedor *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Creando la base de datos de demo ($contenedor)..."
    docker run -d --name $contenedor -p 127.0.0.1:55439:5432 `
        -e POSTGRES_DB=pasantias -e POSTGRES_PASSWORD=$claveDb postgres:16-alpine | Out-Null
} else {
    docker start $contenedor | Out-Null
}
Write-Host 'Esperando a PostgreSQL...'
for ($i = 0; $i -lt 30; $i++) {
    docker exec $contenedor pg_isready -U postgres -d pasantias *> $null
    if ($LASTEXITCODE -eq 0) { break }
    Start-Sleep -Seconds 1
}
if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL no respondio. Revisa que Docker Desktop este abierto.' }

# 2. Correo: Mailpit recibe los avisos y los muestra en http://localhost:8025.
$correo = 'pasantias-mailpit'
docker container inspect $correo *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Creando el buzon de prueba ($correo)..."
    docker run -d --name $correo -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit:latest | Out-Null
} else {
    docker start $correo | Out-Null
}

# 3. El backend necesita el puerto 8080 libre (el proxy de Vite apunta ahi).
$ocupado = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($ocupado) {
    # Si el puerto lo publica un contenedor, el proceso es de Docker Desktop: se nombra el contenedor, no el proceso.
    $contenedores = docker ps --filter publish=8080 --format '{{.Names}}'
    if ($contenedores) {
        throw "El puerto 8080 lo usa el contenedor '$contenedores'. Detenlo con: docker stop $contenedores (o 'docker compose down' si es de pasantias-fq) y vuelve a ejecutar este script."
    }
    $proceso = Get-Process -Id $ocupado.OwningProcess -ErrorAction SilentlyContinue
    throw "El puerto 8080 esta ocupado por '$($proceso.ProcessName)' (PID $($ocupado.OwningProcess)). Cierralo y vuelve a ejecutar este script."
}

# 4. Variables del backend. El secreto JWT es nuevo en cada arranque: las sesiones anteriores dejan de valer.
$bytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$env:DB_URL = 'jdbc:postgresql://localhost:55439/pasantias'
$env:DB_USER = 'postgres'
$env:DB_PASSWORD = $claveDb
$env:APP_SECURITY_AUTH_API_ENABLED = 'true'
$env:APP_SECURITY_ALLOWED_ORIGINS = 'http://localhost:5173'
# Los PDF de la demo van a data\archivos en la raiz del proyecto, carpeta ignorada por git.
$env:STORAGE_PATH = Join-Path (Get-Location) 'data\archivos'
$env:MAIL_HOST = 'localhost'
$env:MAIL_PORT = '1025'
$env:APP_URL = 'http://localhost:5173'

Write-Host 'Correos de los avisos: http://localhost:8025'
Write-Host 'Arrancando el backend. Espera "Started PasantiasApplication". Ctrl+C para detenerlo.'
mvn.cmd -f backend/pom.xml spring-boot:run '-Dspring-boot.run.arguments=--server.address=127.0.0.1'
