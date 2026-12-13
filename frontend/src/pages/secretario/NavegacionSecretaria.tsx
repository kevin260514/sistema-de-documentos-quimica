import { NavLink } from 'react-router-dom'

const enlace = ({ isActive }: { isActive: boolean }) =>
  `border-b-2 px-1 pb-2 ${isActive ? 'border-slate-900 font-semibold' : 'border-transparent text-slate-600 hover:text-slate-900'}`

/** Cambia entre lo que espera una acción de Secretaría y la búsqueda de todos los trámites. */
export function NavegacionSecretaria() {
  return (
    <nav aria-label="Secciones de Secretaría" className="flex gap-6 border-b border-slate-200 text-sm">
      <NavLink to="/secretario" end className={enlace}>Bandeja de revisión</NavLink>
      <NavLink to="/secretario/tramites" className={enlace}>Todos los trámites</NavLink>
    </nav>
  )
}
