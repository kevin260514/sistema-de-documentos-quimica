# Genera certificados locales para nginx con mkcert.
# infra/tls está excluida de Git: no subir la clave privada.

$ErrorActionPreference = 'Stop'
$mkcert = Get-Command mkcert -ErrorAction SilentlyContinue
if (-not $mkcert) {
    throw 'Instala mkcert y vuelve a ejecutar este script. Instrucciones: https://github.com/FiloSottile/mkcert#installation'
}

$tls = Join-Path (Get-Location).Path 'infra\tls'
New-Item -ItemType Directory -Path $tls -Force | Out-Null

& $mkcert.Source -install
if ($LASTEXITCODE -ne 0) { throw 'No se pudo instalar la CA local de mkcert.' }

& $mkcert.Source -cert-file (Join-Path $tls 'localhost.crt') `
    -key-file (Join-Path $tls 'localhost.key') localhost 127.0.0.1 ::1
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron generar los certificados locales.' }

Write-Host 'Certificados creados en infra\tls. La clave privada permanece excluida de Git.'
