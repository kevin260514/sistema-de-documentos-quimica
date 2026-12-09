import { clearSession, getToken } from '../auth/session'

const API_BASE = '/api'

export class ApiError extends Error {
  status: number
  /** Código de negocio del ProblemDetail, si el backend lo envía (p. ej. VERSION_DESACTUALIZADA). */
  codigo?: string

  constructor(status: number, message: string, codigo?: string) {
    super(message)
    this.status = status
    this.codigo = codigo
  }
}

async function request<T>(
  path: string,
  init: RequestInit = {},
  authorize = true,
  redirectOnUnauthorized = authorize,
  leer: (response: Response) => Promise<T> = (response) => response.json() as Promise<T>,
): Promise<T> {
  const headers = new Headers(init.headers)
  const token = authorize ? getToken() : null
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }

  const response = await fetch(`${API_BASE}${path}`, { ...init, headers, credentials: 'same-origin' })

  if (redirectOnUnauthorized && response.status === 401 && token && token === getToken()) {
    // Sesion vencida o token invalido: volver al login.
    clearSession()
    window.location.assign('/login')
  }

  if (!response.ok) {
    let message = `Error ${response.status}`
    let codigo: string | undefined
    try {
      const body = (await response.json()) as { detail?: string; message?: string; codigo?: string }
      message = body.detail ?? body.message ?? message
      codigo = body.codigo
    } catch {
      // la respuesta no tenia cuerpo JSON
    }
    throw new ApiError(response.status, message, codigo)
  }

  if (response.status === 204) return undefined as T
  return leer(response)
}

interface Csrf {
  headerName: string
  token: string
}

export function authPost<T>(action: string, body?: unknown, authorize = false): Promise<T> {
  const send = async () => {
    const csrf = await request<Csrf>('/auth/csrf', { cache: 'no-store' }, false)
    return request<T>(`/auth/${action}`, {
      method: 'POST',
      headers: { [csrf.headerName]: csrf.token },
      body: body === undefined ? undefined : JSON.stringify(body),
    }, authorize, false)
  }

  // Las pestañas comparten las cookies que puede rotar cada operación.
  return navigator.locks ? navigator.locks.request('pasantias-auth', send) : send()
}

export const api = {
  get: <T>(path: string, signal?: AbortSignal) => request<T>(path, { signal }),
  post: <T>(path: string, body?: unknown) =>
    request<T>(path, {
      method: 'POST',
      body: body instanceof FormData ? body : JSON.stringify(body ?? {}),
    }),
  put: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'PUT', body: JSON.stringify(body ?? {}) }),
  delete: <T>(path: string) => request<T>(path, { method: 'DELETE' }),
  /** Descarga un archivo protegido; el JWT va en la cabecera, por eso no sirve un enlace directo. */
  blob: (path: string) => request<Blob>(path, {}, true, true, (response) => response.blob()),
}
