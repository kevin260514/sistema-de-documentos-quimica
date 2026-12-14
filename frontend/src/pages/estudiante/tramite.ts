import { api } from '../../api/client'
import { descargarArchivo } from '../../api/descargas'
import type { Etapa, EstadoPasantia } from '../../types'

export interface EntidadReceptora {
  /** RUC (13 dígitos) o cédula (10 dígitos). */
  identificacion: string
  nombre: string
  direccion: string | null
  contactoNombre: string | null
  contactoCorreo: string | null
  contactoTelefono: string | null
}

export interface DatosBorrador {
  entidad: EntidadReceptora | null
  tutorEmpresarial: string | null
  tutorAcademico: string | null
  fechaInicio: string | null
  fechaFin: string | null
  horas: number | null
}

export interface DetalleTramite extends DatosBorrador {
  id: string
  estado: EstadoPasantia
  /** Se pueden cambiar los datos de la solicitud (borrador u observada). */
  editable: boolean
  /** Etapa cuyos documentos se pueden subir y enviar; null si ninguna. */
  etapaEditable: Etapa | null
  version: number
  periodo: string
  enviadaEn: string | null
  actualizadoEn: string
  /** Comentario vigente de Secretaría cuando el trámite está observado; null en otro caso. */
  observacion: string | null
  /** Lo calcula el servidor para la etapa editable; vacío si puede enviarse o si no hay etapa editable. */
  faltantesParaEnviar: string[]
  /** El estudiante aún puede cancelar el trámite (T17). */
  cancelable: boolean
  /** Por qué y cuándo se canceló; null si no está cancelado. */
  cancelacion: Cancelacion | null
  /** Hasta cuándo corregir si está observado, o cuándo venció (SPEC-020); null en otros estados. */
  plazoCorreccion: string | null
}

export interface Cancelacion {
  motivo: string
  canceladaEn: string
  porSecretaria: boolean
}

export const claveTramite = (id: string) => ['tramite', id] as const

export function obtenerTramite(id: string, signal?: AbortSignal) {
  return api.get<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}`, signal)
}

export function guardarBorrador(id: string, version: number, datos: DatosBorrador) {
  return api.put<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}`, { version, ...datos })
}

const RUTA_ENVIO: Record<Etapa, string> = { SOLICITUD: 'envio', EVIDENCIAS: 'evidencias/envio' }

export function enviarEtapa(id: string, etapa: Etapa, version: number) {
  return api.post<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}/${RUTA_ENVIO[etapa]}`, { version })
}

export function cancelarTramite(id: string, version: number, motivo: string) {
  return api.post<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}/cancelacion`, { version, motivo })
}

export function descargarAvalFirmado(id: string) {
  return descargarArchivo(`/pasantias/mias/${encodeURIComponent(id)}/aval/archivo`, 'aval-firmado.pdf')
}

/** Estados sin etapa de evidencias: aún no llega a ella o se canceló. */
const SIN_EVIDENCIAS: readonly string[] = ['BORRADOR', 'ENVIADA', 'OBSERVADA', 'CANCELADA']

export function tieneEvidencias(estado: string) {
  return !SIN_EVIDENCIAS.includes(estado)
}

const ACCIONES: Partial<Record<EstadoPasantia, string>> = {
  BORRADOR: 'Completar borrador',
  OBSERVADA: 'Corregir y reenviar',
  APROBADA: 'Subir evidencias',
  EVIDENCIAS_OBSERVADAS: 'Corregir evidencias',
  FINALIZADA: 'Descargar aval',
}

/** Texto del enlace al trámite según lo que el estudiante puede hacer en él. */
export function accionSobreTramite(estado: string) {
  return ACCIONES[estado as EstadoPasantia] ?? 'Ver detalle'
}

export function nombreEtapa(etapa: Etapa) {
  return etapa === 'SOLICITUD' ? 'Solicitud' : 'Evidencias'
}

export function nombreEstado(estado: string) {
  return estado.replaceAll('_', ' ').toLocaleLowerCase('es-EC')
}
