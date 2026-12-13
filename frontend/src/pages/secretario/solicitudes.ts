import { api } from '../../api/client'
import { descargarArchivo } from '../../api/descargas'
import type { Etapa } from '../../types'
import type { DocumentoSubido, Requisito } from '../estudiante/documentos'
import type { DetalleTramite } from '../estudiante/tramite'

export type Decision = 'APROBADO' | 'OBSERVADO'

export interface SolicitudPendiente {
  id: string
  etapa: Etapa
  estudiante: string
  cedula: string
  carrera: string
  periodo: string
  entidad: string | null
  /** Fecha del último envío de la etapa en revisión. */
  enviadaEn: string
}

export interface PaginaSolicitudes {
  solicitudes: SolicitudPendiente[]
  pagina: number
  haySiguiente: boolean
}

export interface RevisionRegistrada {
  etapa: Etapa
  decision: Decision
  comentario: string | null
  fecha: string
  revisor: string
}

export interface Expediente {
  tramite: DetalleTramite
  /** Etapa que Secretaría puede decidir ahora; null si ninguna. */
  etapaEnRevision: Etapa | null
  estudiante: { nombres: string; apellidos: string; cedula: string; correo: string; carrera: string; nivel: number }
  documentos: Requisito[]
  /** Vacía mientras el trámite sigue en la etapa de solicitud. */
  evidencias: Requisito[]
  revisiones: RevisionRegistrada[]
}

const base = '/secretaria/solicitudes'
const solicitud = (id: string) => `${base}/${encodeURIComponent(id)}`

export const claveBandeja = (pagina: number) => ['bandeja-secretaria', pagina] as const
export const claveExpediente = (id: string) => ['expediente', id] as const

export function listarPendientes(pagina: number, signal?: AbortSignal) {
  return api.get<PaginaSolicitudes>(`${base}?page=${pagina}&size=20`, signal)
}

export function obtenerExpediente(id: string, signal?: AbortSignal) {
  return api.get<Expediente>(solicitud(id), signal)
}

export function revisarSolicitud(id: string, version: number, decision: Decision, comentario: string) {
  return api.post<Expediente>(`${solicitud(id)}/revision`, { version, decision, comentario })
}

export function descargarDocumentoDeSolicitud(id: string, documento: DocumentoSubido) {
  return descargarArchivo(`${solicitud(id)}/documentos/${encodeURIComponent(documento.id)}/archivo`,
    documento.nombreOriginal)
}
