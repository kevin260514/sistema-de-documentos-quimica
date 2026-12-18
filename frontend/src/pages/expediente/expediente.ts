import { api } from '../../api/client'
import { descargarArchivo } from '../../api/descargas'
import type { Etapa } from '../../types'
import type { DocumentoSubido, Requisito } from '../estudiante/documentos'
import type { DetalleTramite } from '../estudiante/tramite'

export type Decision = 'APROBADO' | 'OBSERVADO'

export interface RevisionRegistrada {
  etapa: Etapa
  decision: Decision
  comentario: string | null
  fecha: string
  revisor: string
}

// Debe coincidir con el enum EstadoAval del backend.
export type EstadoAval = 'PENDIENTE_FIRMA' | 'FIRMADO' | 'RECHAZADO' | 'ANULADO'

export interface AvalEmitido {
  id: string
  numero: string
  estado: EstadoAval
  generadoEn: string
  /** null mientras el aval espera la firma. */
  resueltoEn: string | null
  motivo: string | null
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
  /** Del más reciente al más antiguo. */
  avales: AvalEmitido[]
  /** Documentos repetidos que conviene revisar antes de decidir (SPEC-021). */
  alertas: AlertaRevision[]
}

export interface AlertaRevision {
  tipo: 'MISMO_ARCHIVO' | 'ARCHIVO_DE_OTRO_ESTUDIANTE'
  mensaje: string
}

/**
 * Cada rol consulta el expediente bajo su propia API: Secretaría en /secretaria/solicitudes y el Subdecanato en
 * /subdecano/tramites. El resto de rutas son iguales.
 */
export const rutaExpediente = (base: string, id: string) => `${base}/${encodeURIComponent(id)}`

export const claveExpediente = (base: string, id: string) => ['expediente', base, id] as const

export function obtenerExpediente(base: string, id: string, signal?: AbortSignal) {
  return api.get<Expediente>(rutaExpediente(base, id), signal)
}

export function descargarDocumento(base: string, id: string, documento: DocumentoSubido) {
  return descargarArchivo(`${rutaExpediente(base, id)}/documentos/${encodeURIComponent(documento.id)}/archivo`,
    documento.nombreOriginal)
}

export function descargarAval(base: string, id: string, aval: AvalEmitido) {
  return descargarArchivo(`${rutaExpediente(base, id)}/avales/${encodeURIComponent(aval.id)}/archivo`,
    `${aval.numero}${aval.estado === 'FIRMADO' ? '-firmado' : ''}.pdf`)
}

export const NOMBRE_ESTADO_AVAL: Record<EstadoAval, string> = {
  PENDIENTE_FIRMA: 'Pendiente de firma',
  FIRMADO: 'Firmado',
  RECHAZADO: 'Rechazado',
  ANULADO: 'Anulado',
}
