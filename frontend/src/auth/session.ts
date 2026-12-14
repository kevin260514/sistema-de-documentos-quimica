import type { SessionResponse, Usuario } from '../types'

let accessToken: string | null = null

export function getToken(): string | null {
  return accessToken
}

export function saveSession(session: SessionResponse): Usuario {
  accessToken = session.accessToken
  return {
    usuarioId: session.usuarioId,
    roles: session.roles,
    debeCambiarPassword: session.debeCambiarPassword,
  }
}

export function clearSession(): void {
  accessToken = null
}

export function clearLegacySession(): void {
  try {
    sessionStorage.removeItem('pasantias.token')
    sessionStorage.removeItem('pasantias.usuario')
  } catch {
    // El navegador puede tener el almacenamiento deshabilitado.
  }
}
