import { api } from '../../api/client'
import type { EstadoPasantia } from '../../types'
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
  /** Nivel de la ficha del estudiante. */
  semestre: number
  periodo: string
  entidad: string | null
  /** Cuándo llegó el trámite a la tarea. */
  desde: string
}

export interface PaginaSolicitudes {
  solicitudes: SolicitudPendiente[]
  pagina: number
  haySiguiente: boolean
  /** Pendientes de cada tarea con el texto buscado. */
  totales: Record<Tarea, number>
}

/** Vacíos no filtran. */
export interface FiltroBandeja {
  tarea: Tarea | ''
  texto: string
}

export const claveBandeja = (filtro: FiltroBandeja, pagina: number) => ['bandeja-secretaria', filtro, pagina] as const

export function listarPendientes(filtro: FiltroBandeja, pagina: number, signal?: AbortSignal) {
  const consulta = new URLSearchParams({ page: String(pagina), size: '20' })
  if (filtro.tarea) consulta.set('tarea', filtro.tarea)
  if (filtro.texto) consulta.set('texto', filtro.texto)
  return api.get<PaginaSolicitudes>(`${BASE_SECRETARIA}?${consulta}`, signal)
}

/** A dónde lleva el enlace "volver" del expediente. */
export interface Volver {
  ruta: string
  texto: string
}

export interface FiltroTramites {
  texto: string
  estado: EstadoPasantia | ''
  periodo: string
}

export interface TramiteEncontrado {
  id: string
  estado: EstadoPasantia
  estudiante: string
  cedula: string
  carrera: string
  periodo: string
  entidad: string | null
  enviadaEn: string
  actualizadoEn: string
}

export interface PaginaTramites {
  tramites: TramiteEncontrado[]
  pagina: number
  haySiguiente: boolean
}

export interface Periodo {
  id: string
  nombre: string
}

/** Solo los filtros con valor, con los mismos nombres que la API. */
export function parametrosDeFiltro(filtro: FiltroTramites) {
  const parametros = new URLSearchParams()
  for (const [clave, valor] of Object.entries(filtro)) {
    if (valor.trim()) parametros.set(clave, valor.trim())
  }
  return parametros
}

export function buscarTramites(filtro: FiltroTramites, pagina: number, signal?: AbortSignal) {
  const parametros = parametrosDeFiltro(filtro)
  parametros.set('page', String(pagina))
  parametros.set('size', '20')
  return api.get<PaginaTramites>(`/secretaria/tramites?${parametros}`, signal)
}

export function listarPeriodos(signal?: AbortSignal) {
  return api.get<Periodo[]>('/secretaria/periodos', signal)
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
