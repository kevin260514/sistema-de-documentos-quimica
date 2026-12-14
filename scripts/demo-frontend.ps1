# Arranca el frontend (Vite) en http://localhost:5173. El backend debe estar corriendo.
# Uso, desde la raiz del proyecto:
#   powershell -ExecutionPolicy Bypass -File scripts\demo-frontend.ps1

# Instala si falta node_modules o si package-lock.json cambio desde la ultima instalacion (dependencia nueva).
$instalado = 'frontend/node_modules/.package-lock.json'
if (-not (Test-Path $instalado) -or
    (Get-Item 'frontend/package-lock.json').LastWriteTime -gt (Get-Item $instalado).LastWriteTime) {
    Write-Host 'Instalando dependencias del frontend...'
    npm.cmd --prefix frontend ci
}
npm.cmd --prefix frontend run dev -- --strictPort
