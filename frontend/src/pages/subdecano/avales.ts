import { api } from '../../api/client'
import { rutaExpediente, type Expediente } from '../expediente/expediente'

export const BASE_SUBDECANO = '/subdecano/tramites'

export interface AvalPendiente {
  tramite: string
  numero: string
  estudiante: string
  cedula: string
  carrera: string
  entidad: string
  generadoEn: string
}

export interface PaginaAvales {
  avales: AvalPendiente[]
  pagina: number
  haySiguiente: boolean
}

export const claveBandejaAvales = (pagina: number) => ['bandeja-subdecano', pagina] as const

export function listarAvalesPendientes(pagina: number, signal?: AbortSignal) {
  return api.get<PaginaAvales>(`/subdecano/avales?page=${pagina}&size=20`, signal)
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
