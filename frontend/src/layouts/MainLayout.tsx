import { useState } from 'react'
import { Link, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { EnlaceAvisos } from '../components/EnlaceAvisos'
import { Escudo, MarcaAgua } from '../components/Escudo'
import { FACULTAD, UNIVERSIDAD } from '../institucion'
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
    <div className="flex min-h-screen flex-col text-slate-900">
      <MarcaAgua />
      {/* Violeta de la base del escudo con el filete dorado del aro. */}
      <header className="border-b-[3px] border-uce-oro bg-gradient-to-r from-uce-noche via-[#2f3570] to-[#2d4f86] text-white shadow-md shadow-uce-noche/15">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-3 px-4 py-3">
          <Link to="/" className="flex items-center gap-3 text-white no-underline">
            <span className="rounded-full bg-white p-0.5 shadow-sm ring-2 ring-uce-oro/70">
              <Escudo tamano={44} decorativo />
            </span>
            <span className="leading-tight">
              <span className="block font-titulo text-xl font-semibold">Pasantías</span>
              <span className="block text-xs text-uce-celeste-claro/85">{FACULTAD}</span>
            </span>
          </Link>
          {usuario && (
            <div className="flex items-center gap-2 text-sm">
              {!usuario.debeCambiarPassword && <EnlaceAvisos />}
              <span className="hidden rounded-full bg-white/12 px-3 py-1 text-xs font-medium text-white ring-1 ring-white/20 sm:inline">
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
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8">
        {error && <p role="alert" className="mb-4 text-red-700">No se pudo cerrar la sesión. Vuelve a intentarlo.</p>}
        <Outlet />
      </main>
      <footer className="border-t border-slate-200 bg-white/60 py-4 text-center text-xs text-slate-500">
        {FACULTAD}, {UNIVERSIDAD}
      </footer>
    </div>
  )
}
