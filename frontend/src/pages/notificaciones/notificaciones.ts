import { api } from '../../api/client'

export interface Aviso {
  id: string
  asunto: string
  mensaje: string
  /** Trámite al que se refiere; null en avisos generales. */
  tramite: string | null
  /** Rol con el que se abre el trámite. */
  rol: 'ESTUDIANTE' | 'SECRETARIO' | 'SUBDECANO' | null
  leida: boolean
  creadaEn: string
}

export interface PaginaAvisos {
  notificaciones: Aviso[]
  noLeidas: number
  pagina: number
  haySiguiente: boolean
}

/** Prefijo común: al marcar avisos se invalidan la lista y el contador del encabezado. */
export const CLAVE_AVISOS = 'notificaciones'
export const claveAvisos = (pagina: number) => [CLAVE_AVISOS, pagina] as const

export function listarAvisos(pagina: number, signal?: AbortSignal) {
  return api.get<PaginaAvisos>(`/notificaciones?page=${pagina}&size=20`, signal)
}

export function marcarLeido(id: string) {
  return api.post<void>(`/notificaciones/${encodeURIComponent(id)}/lectura`)
}

export function marcarTodosLeidos() {
  return api.post<void>('/notificaciones/lectura')
}

const PANTALLAS = {
  ESTUDIANTE: '/estudiante/tramites/',
  SECRETARIO: '/secretario/solicitudes/',
  SUBDECANO: '/subdecano/tramites/',
} as const

/** Pantalla del trámite para el rol del aviso; null si el aviso no se refiere a un trámite. */
export function rutaDelAviso(aviso: Aviso) {
  return aviso.tramite && aviso.rol ? PANTALLAS[aviso.rol] + aviso.tramite : null
}
