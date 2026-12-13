# Arranca el frontend (Vite) en http://localhost:5173. El backend debe estar corriendo.
# Uso, desde la raiz del proyecto:
#   powershell -ExecutionPolicy Bypass -File scripts\demo-frontend.ps1

if (-not (Test-Path 'frontend/node_modules')) {
    Write-Host 'Instalando dependencias del frontend (solo la primera vez)...'
    npm.cmd --prefix frontend ci
}
npm.cmd --prefix frontend run dev -- --strictPort
