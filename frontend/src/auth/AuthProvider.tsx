import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { authPost } from '../api/client'
import type { LoginRequest, SessionResponse, Usuario } from '../types'
import { AuthContext } from './context'
import { clearLegacySession, clearSession, saveSession } from './session'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null)

  useEffect(clearLegacySession, [])

  const login = useCallback(async (correo: string, password: string) => {
    const body: LoginRequest = { correo, password }
    const usuario = saveSession(await authPost<SessionResponse>('login', body))
    setUsuario(usuario)
    return usuario
  }, [])

  const logout = useCallback(() => {
    clearSession()
    setUsuario(null)
  }, [])

  const value = useMemo(() => ({ usuario, login, logout }), [usuario, login, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
