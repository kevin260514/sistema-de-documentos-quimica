import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { authPost } from '../api/client'
import type { LoginRequest, SessionResponse, Usuario } from '../types'
import { AuthContext } from './context'
import { clearLegacySession, clearSession, saveSession } from './session'

let pendingRefresh: Promise<SessionResponse> | undefined

function refreshSession(): Promise<SessionResponse> {
  if (!pendingRefresh) {
    pendingRefresh = authPost<SessionResponse>('refresh').finally(() => {
      pendingRefresh = undefined
    })
  }
  return pendingRefresh
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [expiresAt, setExpiresAt] = useState<string | null>(null)
  const [restaurando, setRestaurando] = useState(true)
  const [cerrando, setCerrando] = useState(false)
  const closing = useRef(false)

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
    if (!expiresAt || cerrando) return
    let active = true
    const remaining = Date.parse(expiresAt) - Date.now()
    const delay = Math.max(1000, remaining - Math.min(30_000, remaining / 2))
    const timer = window.setTimeout(() => {
      if (closing.current) return
      void refreshSession().then(
        (session) => { if (active) applySession(session) },
        () => { if (active) clear() },
      )
    }, delay)
    return () => {
      active = false
      window.clearTimeout(timer)
    }
  }, [expiresAt, cerrando, applySession, clear])

  const login = useCallback(async (correo: string, password: string) => {
    const body: LoginRequest = { correo, password }
    return applySession(await authPost<SessionResponse>('login', body))
  }, [applySession])

  const finishSession = useCallback(async (action: 'logout' | 'change-password', body?: unknown) => {
    if (closing.current) return
    closing.current = true
    setCerrando(true)
    try {
      if (pendingRefresh) applySession(await pendingRefresh)
      else if (expiresAt && Date.parse(expiresAt) <= Date.now()) {
        applySession(await refreshSession())
      }
      await authPost<void>(action, body, true)
      clear()
    } finally {
      closing.current = false
      setCerrando(false)
    }
  }, [applySession, clear, expiresAt])

  const value = useMemo(() => ({
    usuario,
    restaurando,
    login,
    logout: () => finishSession('logout'),
    changePassword: (actual: string, nueva: string) =>
      finishSession('change-password', { actual, nueva }),
  }), [usuario, restaurando, login, finishSession])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
