import { api } from '../../api/client'
import { descargarArchivo } from '../../api/descargas'
import type { Etapa } from '../../types'

/** Debe coincidir con MAX_ARCHIVO_MB del backend, que es quien lo hace cumplir. */
export const MAXIMO_MB = 10

export interface DocumentoSubido {
  id: string
  nombreOriginal: string
  tamanoBytes: number
  version: number
  subidoEn: string
}

export interface Requisito {
  tipo: string
  nombre: string
  obligatorio: boolean
  documento: DocumentoSubido | null
}

const base = (tramite: string) => `/pasantias/mias/${encodeURIComponent(tramite)}/documentos`

/** Sin etapa sirve para invalidar los documentos de todas las etapas del trámite. */
export const claveDocumentos = (tramite: string, etapa?: Etapa) =>
  (etapa ? ['documentos', tramite, etapa] : ['documentos', tramite]) as readonly string[]

export function obtenerRequisitos(tramite: string, etapa: Etapa, signal?: AbortSignal) {
  return api.get<Requisito[]>(`${base(tramite)}?etapa=${etapa}`, signal)
}

export function subirDocumento(tramite: string, tipo: string, archivo: File) {
  const cuerpo = new FormData()
  cuerpo.append('archivo', archivo)
  return api.post<DocumentoSubido>(`${base(tramite)}/${encodeURIComponent(tipo)}`, cuerpo)
}

export function descargarDocumento(tramite: string, documento: DocumentoSubido) {
  return descargarArchivo(`${base(tramite)}/${encodeURIComponent(documento.id)}/archivo`, documento.nombreOriginal)
}

/** Devuelve el motivo por el que el archivo no se puede subir, o null si es válido. */
export function validarArchivo(archivo: File): string | null {
  const esPdf = archivo.type === 'application/pdf' || archivo.name.toLowerCase().endsWith('.pdf')
  if (!esPdf) return 'Solo se aceptan archivos PDF.'
  if (archivo.size > MAXIMO_MB * 1024 * 1024) return `El archivo supera el máximo de ${MAXIMO_MB} MB.`
  return null
}
