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

# Cifra PostgreSQL y /data/archivos. age debe estar instalado en el equipo que ejecuta el script.
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Push-Location $raiz
$temporal = Join-Path ([System.IO.Path]::GetTempPath()) ("pasantias-backup-" + [guid]::NewGuid())
$sufijo = [guid]::NewGuid().ToString('N')
$dumpContenedor = "/tmp/pasantias-$sufijo.dump"
$archivosContenedor = "/tmp/pasantias-$sufijo.tar.gz"
$backendDetenido = $false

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
        $dumpLocal = Join-Path $temporal 'base.dump'
        $archivosLocal = Join-Path $temporal 'archivos.tar.gz'
        if (-not (Test-Path -LiteralPath $dumpLocal -PathType Leaf) -or -not (Test-Path -LiteralPath $archivosLocal -PathType Leaf)) {
            throw 'El paquete no contiene base.dump y archivos.tar.gz.'
        }

        # Detener escrituras y liberar los documentos antes de recuperar ambos volúmenes.
        Invoke-DockerCompose @('stop', 'backend')
        $backendDetenido = $true
        Invoke-DockerCompose @('cp', $dumpLocal, "db:$dumpContenedor")
        Invoke-DockerCompose @('exec', '-T', 'db', 'sh', '-c', "pg_restore --clean --if-exists --no-owner -U `"`$POSTGRES_USER`" -d `"`$POSTGRES_DB`" $dumpContenedor")

        $archivoArchivosDocker = $archivosLocal.Replace('\', '/')
        Invoke-DockerCompose @('run', '--rm', '--no-deps', '-T', '-v', "${archivoArchivosDocker}:/restore/archivos.tar.gz:ro", '--entrypoint', 'sh', 'backend', '-c', 'tar -xzf /restore/archivos.tar.gz -C /data')
        Write-Host 'Restauración completada. Comprueba el inicio de sesión, los expedientes y la descarga de documentos.'
    }
}
finally {
    # Elimina también las copias temporales que se crearon dentro de los contenedores.
    try { & docker compose exec -T db sh -c "rm -f $dumpContenedor" 2>$null | Out-Null } catch { }
    try { & docker compose run --rm --no-deps -T --entrypoint sh backend -c "rm -f $archivosContenedor" 2>$null | Out-Null } catch { }
    if ($backendDetenido) {
        try { Invoke-DockerCompose @('up', '-d', 'backend') } catch { Write-Warning 'No se pudo iniciar backend automáticamente; ejecuta docker compose up -d backend.' }
    }
    Remove-Item -LiteralPath $temporal -Recurse -Force -ErrorAction SilentlyContinue
    Pop-Location
}
