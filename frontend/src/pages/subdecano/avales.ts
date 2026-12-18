import { api } from '../../api/client'
import { rutaExpediente, type EstadoAval, type Expediente } from '../expediente/expediente'

export const BASE_SUBDECANO = '/subdecano/tramites'

export interface AvalListado {
  id: string
  tramite: string
  numero: string
  estado: EstadoAval
  estudiante: string
  cedula: string
  carrera: string
  /** Nivel de la ficha del estudiante. */
  semestre: number
  entidad: string
  generadoEn: string
  /** Cuándo se firmó, rechazó o anuló; null mientras espera la firma. */
  resueltoEn: string | null
}

export interface PaginaAvales {
  avales: AvalListado[]
  pagina: number
  haySiguiente: boolean
  /** Avales de cada estado con el texto buscado. */
  totales: Record<EstadoAval, number>
}

/** Vacíos no filtran: sin estado aparecen todos, los pendientes de firma primero. */
export interface FiltroAvales {
  estado: EstadoAval | ''
  texto: string
}

export const claveBandejaAvales = (filtro: FiltroAvales, pagina: number) =>
  ['bandeja-subdecano', filtro, pagina] as const

export function listarAvales(filtro: FiltroAvales, pagina: number, signal?: AbortSignal) {
  const consulta = new URLSearchParams({ page: String(pagina), size: '20' })
  if (filtro.estado) consulta.set('estado', filtro.estado)
  if (filtro.texto) consulta.set('texto', filtro.texto)
  return api.get<PaginaAvales>(`/subdecano/avales?${consulta}`, signal)
}

/** T13: sube el aval firmado a mano y escaneado en PDF. */
export function firmarAval(id: string, version: number, escaneo: File) {
  const cuerpo = new FormData()
  cuerpo.append('version', String(version))
  cuerpo.append('archivo', escaneo)
  return api.post<Expediente>(`${rutaExpediente(BASE_SUBDECANO, id)}/aval/firma`, cuerpo)
}

/** T14: devuelve el aval a Secretaría con el motivo. */
export function rechazarAval(id: string, version: number, motivo: string) {
  return api.post<Expediente>(`${rutaExpediente(BASE_SUBDECANO, id)}/aval/rechazo`, { version, motivo })
}
