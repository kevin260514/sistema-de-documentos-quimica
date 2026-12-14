import { NavLink } from 'react-router-dom'
import { barraPestanas, pestana } from '../../components/estilos'

/** Cambia entre lo que espera una acción de Secretaría y la búsqueda de todos los trámites. */
export function NavegacionSecretaria() {
  return (
    <nav aria-label="Secciones de Secretaría" className={barraPestanas}>
      <NavLink to="/secretario" end className={({ isActive }) => pestana(isActive)}>Bandeja de revisión</NavLink>
      <NavLink to="/secretario/tramites" className={({ isActive }) => pestana(isActive)}>Todos los trámites</NavLink>
    </nav>
  )
}
