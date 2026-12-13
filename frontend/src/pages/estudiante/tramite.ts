import { api } from '../../api/client'
import type { EstadoPasantia } from '../../types'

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
  editable: boolean
  version: number
  periodo: string
  enviadaEn: string | null
  actualizadoEn: string
  /** Lo calcula el servidor; vacío si el borrador puede enviarse o si ya no es borrador. */
  faltantesParaEnviar: string[]
}

export const claveTramite = (id: string) => ['tramite', id] as const

export function obtenerTramite(id: string, signal?: AbortSignal) {
  return api.get<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}`, signal)
}

export function guardarBorrador(id: string, version: number, datos: DatosBorrador) {
  return api.put<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}`, { version, ...datos })
}

export function enviarSolicitud(id: string, version: number) {
  return api.post<DetalleTramite>(`/pasantias/mias/${encodeURIComponent(id)}/envio`, { version })
}

export function nombreEstado(estado: string) {
  return estado.replaceAll('_', ' ').toLocaleLowerCase('es-EC')
}
