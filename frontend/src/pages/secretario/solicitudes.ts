import { api } from '../../api/client'
import { rutaExpediente, type Decision, type Expediente } from '../expediente/expediente'

export const BASE_SECRETARIA = '/secretaria/solicitudes'

// Debe coincidir con BandejaSolicitudes.Tarea del backend.
export type Tarea = 'REVISAR_SOLICITUD' | 'REVISAR_EVIDENCIAS' | 'GENERAR_AVAL'

export const NOMBRE_TAREA: Record<Tarea, string> = {
  REVISAR_SOLICITUD: 'Revisar solicitud',
  REVISAR_EVIDENCIAS: 'Revisar evidencias',
  GENERAR_AVAL: 'Generar aval',
}

export interface SolicitudPendiente {
  id: string
  tarea: Tarea
  estudiante: string
  cedula: string
  carrera: string
  periodo: string
  entidad: string | null
  /** Cuándo llegó el trámite a la tarea. */
  desde: string
}

export interface PaginaSolicitudes {
  solicitudes: SolicitudPendiente[]
  pagina: number
  haySiguiente: boolean
}

export const claveBandeja = (pagina: number) => ['bandeja-secretaria', pagina] as const

export function listarPendientes(pagina: number, signal?: AbortSignal) {
  return api.get<PaginaSolicitudes>(`${BASE_SECRETARIA}?page=${pagina}&size=20`, signal)
}

export function revisarSolicitud(id: string, version: number, decision: Decision, comentario: string) {
  return api.post<Expediente>(`${rutaExpediente(BASE_SECRETARIA, id)}/revision`, { version, decision, comentario })
}

export function cancelarTramite(id: string, version: number, motivo: string) {
  return api.post<Expediente>(`${rutaExpediente(BASE_SECRETARIA, id)}/cancelacion`, { version, motivo })
}

export function anularAval(id: string, version: number, motivo: string) {
  return api.post<Expediente>(`${rutaExpediente(BASE_SECRETARIA, id)}/aval/anulacion`, { version, motivo })
}

export function generarAval(id: string, version: number) {
  return api.post<Expediente>(`${rutaExpediente(BASE_SECRETARIA, id)}/aval`, { version })
}
