export type Rol = 'ESTUDIANTE' | 'SECRETARIO' | 'SUBDECANO' | 'ADMIN'

/** Cómo se muestra cada rol al usuario: el área en la que trabaja. */
export const NOMBRE_ROL: Record<Rol, string> = {
  ESTUDIANTE: 'Estudiante',
  SECRETARIO: 'Secretaría',
  SUBDECANO: 'Subdecanato',
  ADMIN: 'Administración',
}

export interface Usuario {
  usuarioId: string
  roles: Rol[]
  debeCambiarPassword: boolean
}

export interface LoginRequest {
  correo: string
  password: string
}

export interface SessionResponse extends Usuario {
  accessToken: string
  tokenType: 'Bearer'
  expiresAt: string
}

// Debe coincidir con el enum Etapa del backend.
export type Etapa = 'SOLICITUD' | 'EVIDENCIAS'

// Debe coincidir con el enum EstadoPasantia del backend, en el orden del flujo.
export const ESTADOS_PASANTIA = [
  'BORRADOR',
  'ENVIADA',
  'OBSERVADA',
  'APROBADA',
  'EVIDENCIAS_ENVIADAS',
  'EVIDENCIAS_OBSERVADAS',
  'EVIDENCIAS_APROBADAS',
  'AVAL_PENDIENTE_FIRMA',
  'FINALIZADA',
  'VENCIDA',
  'CANCELADA',
] as const

export type EstadoPasantia = (typeof ESTADOS_PASANTIA)[number]
