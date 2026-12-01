import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { authPost } from '../api/client'
import type { LoginRequest, SessionResponse, Usuario } from '../types'
import { AuthContext } from './context'
import { clearLegacySession, clearSession, saveSession } from './session'

let pendingRefresh: Promise<SessionResponse> | undefined

function refreshSession(): Promise<SessionResponse> {
  if (!pendingRefresh) {
    const refresh = () => authPost<SessionResponse>('refresh')
    // Varias pestañas comparten la cookie rotativa. Cada solicitud toma la última cookie.
    const request = navigator.locks
      ? navigator.locks.request('pasantias-refresh', refresh)
      : refresh()
    pendingRefresh = request.finally(() => {
      pendingRefresh = undefined
    })
  }
  return pendingRefresh
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [expiresAt, setExpiresAt] = useState<string | null>(null)
  const [restaurando, setRestaurando] = useState(true)

  const applySession = useCallback((session: SessionResponse) => {
    const usuario = saveSession(session)
    setUsuario(usuario)
    setExpiresAt(session.expiresAt)
    return usuario
  }, [])

  const clear = useCallback(() => {
    clearSession()
    setUsuario(null)
    setExpiresAt(null)
  }, [])

  useEffect(() => {
    clearLegacySession()
    let active = true
    void refreshSession().then(
      (session) => { if (active) applySession(session) },
      () => { if (active) clear() },
    ).finally(() => { if (active) setRestaurando(false) })
    return () => { active = false }
  }, [applySession, clear])

  useEffect(() => {
    if (!expiresAt) return
    let active = true
    const remaining = Date.parse(expiresAt) - Date.now()
    const delay = Math.max(1000, remaining - Math.min(30_000, remaining / 2))
    const timer = window.setTimeout(() => {
      void refreshSession().then(
        (session) => { if (active) applySession(session) },
        () => { if (active) clear() },
      )
    }, delay)
    return () => {
      active = false
      window.clearTimeout(timer)
    }
  }, [expiresAt, applySession, clear])

  const login = useCallback(async (correo: string, password: string) => {
    const body: LoginRequest = { correo, password }
    return applySession(await authPost<SessionResponse>('login', body))
  }, [applySession])

  const value = useMemo(() => ({
    usuario, restaurando, login, logout: clear,
  }), [usuario, restaurando, login, clear])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
