import { useState } from 'react'
import { Link, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { EnlaceAvisos } from '../components/EnlaceAvisos'
import { Monograma } from '../components/Monograma'
import { NOMBRE_ROL } from '../types'

export function MainLayout() {
  const { usuario, logout } = useAuth()
  const navigate = useNavigate()
  const [saliendo, setSaliendo] = useState(false)
  const [error, setError] = useState(false)

  async function salir() {
    setSaliendo(true)
    setError(false)
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch {
      setError(true)
    } finally {
      setSaliendo(false)
    }
  }

  return (
    <div className="min-h-screen bg-uce-fondo text-slate-900">
      {/* El filete dorado bajo la barra recuerda el aro del escudo. */}
      <header className="border-b-4 border-uce-oro bg-uce-noche text-white">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-3">
          <Link to="/" className="flex items-center gap-3 text-white no-underline">
            <Monograma tamano={40} />
            <span className="leading-tight">
              <span className="block font-titulo text-lg font-semibold">Pasantías</span>
              <span className="block text-xs text-slate-300">Facultad de Química, Universidad Central del Ecuador</span>
            </span>
          </Link>
          {usuario && (
            <div className="flex items-center gap-2 text-sm">
              {!usuario.debeCambiarPassword && <EnlaceAvisos />}
              <span className="hidden border-l border-white/20 pl-3 text-slate-200 sm:inline">
                {usuario.roles.map((rol) => NOMBRE_ROL[rol]).join(', ')}
              </span>
              <button type="button" onClick={salir} disabled={saliendo}
                className="ml-1 rounded-md border border-white/40 px-3 py-1 text-white hover:border-white hover:bg-white/10 disabled:opacity-60">
                {saliendo ? 'Cerrando…' : 'Salir'}
              </button>
            </div>
          )}
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        {error && <p role="alert" className="mb-4 text-red-700">No se pudo cerrar la sesión. Vuelve a intentarlo.</p>}
        <Outlet />
      </main>
    </div>
  )
}
