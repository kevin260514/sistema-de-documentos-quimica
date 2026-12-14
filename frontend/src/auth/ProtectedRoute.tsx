import { Navigate, Outlet } from 'react-router-dom'
import type { Rol } from '../types'
import { useAuth } from './useAuth'

interface Props {
  /** Roles que pueden entrar. Si se omite, basta con haber iniciado sesion. */
  roles?: Rol[]
  passwordChange?: boolean
}

export function ProtectedRoute({ roles, passwordChange = false }: Props) {
  const { usuario } = useAuth()

  if (!usuario) return <Navigate to="/login" replace />
  if (usuario.debeCambiarPassword && !passwordChange) {
    return <Navigate to="/cambiar-contrasena" replace />
  }
  if (passwordChange && !usuario.debeCambiarPassword) return <Navigate to="/" replace />
  if (roles && !usuario.roles.some((rol) => roles.includes(rol))) {
    return <Navigate to="/no-autorizado" replace />
  }
  return <Outlet />
}
