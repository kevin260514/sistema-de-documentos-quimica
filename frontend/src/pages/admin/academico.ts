import { api, ApiError } from '../../api/client'

export interface Carrera {
  id: string
  nombre: string
}

export interface PeriodoAcademico {
  id: string
  nombre: string
  fechaInicio: string
  fechaFin: string
  activo: boolean
}

export interface FichaEstudiante {
  carreraId: string
  carrera: string
  nivel: number
}

export const NIVEL_MAXIMO = 12

export const claveCarreras = ['admin', 'carreras'] as const
export const clavePeriodos = ['admin', 'periodos'] as const
export const claveFicha = (usuario: string) => ['admin', 'ficha-estudiante', usuario] as const

export const listarCarreras = (signal?: AbortSignal) => api.get<Carrera[]>('/admin/carreras', signal)
export const crearCarrera = (nombre: string) => api.post<Carrera>('/admin/carreras', { nombre })
export const renombrarCarrera = (id: string, nombre: string) =>
  api.put<Carrera>(`/admin/carreras/${encodeURIComponent(id)}`, { nombre })

export const listarPeriodos = (signal?: AbortSignal) => api.get<PeriodoAcademico[]>('/admin/periodos', signal)
export const crearPeriodo = (datos: Omit<PeriodoAcademico, 'id' | 'activo'>) =>
  api.post<PeriodoAcademico>('/admin/periodos', datos)
export const cambiarPeriodoActivo = (id: string, activo: boolean) =>
  api.put<PeriodoAcademico[]>(`/admin/periodos/${encodeURIComponent(id)}/activo`, { activo })

const rutaFicha = (usuario: string) => `/admin/usuarios/${encodeURIComponent(usuario)}/ficha-estudiante`
export const obtenerFicha = (usuario: string, signal?: AbortSignal) =>
  api.get<{ ficha: FichaEstudiante | null }>(rutaFicha(usuario), signal)
export const guardarFicha = (usuario: string, carreraId: string, nivel: number) =>
  api.put<{ ficha: FichaEstudiante }>(rutaFicha(usuario), { carreraId, nivel })

/** Mensaje para el administrador: el del servidor si lo explica (400, 404, 409); si no, uno genérico. */
export function mensajeDeError(error: unknown, generico: string) {
  return error instanceof ApiError && [400, 404, 409].includes(error.status) ? error.message : generico
}
