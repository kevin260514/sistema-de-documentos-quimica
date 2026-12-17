param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('Crear', 'Restaurar')]
    [string] $Accion,

    [string] $Destino = (Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'respaldos'),
    [string] $Archivo,
    [string] $Destinatario,
    [string] $Identidad,
    [switch] $ConfirmarRestauracion
)

# Respaldo cifrado de PostgreSQL y de /data/archivos. age se instala aparte.
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Push-Location $raiz
$temporal = Join-Path ([System.IO.Path]::GetTempPath()) ("pasantias-backup-" + [guid]::NewGuid())

function Invoke-DockerCompose {
    param([string[]] $Argumentos)
    & docker compose @Argumentos
    if ($LASTEXITCODE -ne 0) { throw "Falló docker compose $($Argumentos -join ' ')" }
}

function Invoke-Age {
    param([string[]] $Argumentos)
    & age @Argumentos
    if ($LASTEXITCODE -ne 0) { throw 'Falló age; revisa la clave o el archivo de respaldo.' }
}

try {
    New-Item -ItemType Directory -Path $temporal | Out-Null

    if ($Accion -eq 'Crear') {
        if ([string]::IsNullOrWhiteSpace($Destinatario)) {
            throw 'Indica -Destinatario con la clave pública age del custodio del respaldo.'
        }
        New-Item -ItemType Directory -Force -Path $Destino | Out-Null
        $marca = Get-Date -Format 'yyyyMMdd-HHmmss'
        $dumpContenedor = '/tmp/pasantias-backup.dump'
        $archivosContenedor = '/tmp/pasantias-archivos.tar.gz'

        Invoke-DockerCompose @('exec', '-T', 'db', 'sh', '-c', "pg_dump -U `"`$POSTGRES_USER`" -d `"`$POSTGRES_DB`" -Fc -f $dumpContenedor")
        Invoke-DockerCompose @('cp', "db:$dumpContenedor", (Join-Path $temporal 'base.dump'))
        Invoke-DockerCompose @('exec', '-T', 'backend', 'sh', '-c', "tar -czf $archivosContenedor -C /data archivos")
        Invoke-DockerCompose @('cp', "backend:$archivosContenedor", (Join-Path $temporal 'archivos.tar.gz'))

        $paquete = Join-Path $temporal 'respaldo.zip'
        Compress-Archive -Path (Join-Path $temporal 'base.dump'), (Join-Path $temporal 'archivos.tar.gz') -DestinationPath $paquete
        $salida = Join-Path $Destino "pasantias-$marca.zip.age"
        Invoke-Age @('-r', $Destinatario, '-o', $salida, $paquete)
        Write-Host "Respaldo cifrado creado: $salida"
    }
    else {
        if (-not $ConfirmarRestauracion) {
            throw 'La restauración reemplaza datos: vuelve a ejecutar incluyendo -ConfirmarRestauracion tras preparar una base vacía.'
        }
        if ([string]::IsNullOrWhiteSpace($Archivo) -or [string]::IsNullOrWhiteSpace($Identidad)) {
            throw 'Indica -Archivo y -Identidad (archivo de clave privada age).'
        }
        if (-not (Test-Path -LiteralPath $Archivo -PathType Leaf)) { throw "No existe el respaldo: $Archivo" }
        $paquete = Join-Path $temporal 'respaldo.zip'
        Invoke-Age @('-d', '-i', $Identidad, '-o', $paquete, $Archivo)
        Expand-Archive -LiteralPath $paquete -DestinationPath $temporal

        $dumpContenedor = '/tmp/pasantias-restore.dump'
        $archivosContenedor = '/tmp/pasantias-restore.tar.gz'
        Invoke-DockerCompose @('cp', (Join-Path $temporal 'base.dump'), "db:$dumpContenedor")
        Invoke-DockerCompose @('exec', '-T', 'db', 'sh', '-c', "pg_restore --clean --if-exists --no-owner -U `"`$POSTGRES_USER`" -d `"`$POSTGRES_DB`" $dumpContenedor")
        Invoke-DockerCompose @('cp', (Join-Path $temporal 'archivos.tar.gz'), "backend:$archivosContenedor")
        Invoke-DockerCompose @('exec', '-T', 'backend', 'sh', '-c', "tar -xzf $archivosContenedor -C /data")
        Write-Host 'Restauración completada. Comprueba el inicio de sesión, los expedientes y la descarga de documentos.'
    }
}
finally {
    Remove-Item -LiteralPath $temporal -Recurse -Force -ErrorAction SilentlyContinue
    Pop-Location
}
