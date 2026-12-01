import { createContext } from 'react'
import type { Usuario } from '../types'

export interface AuthContextValue {
  usuario: Usuario | null
  restaurando: boolean
  login: (correo: string, password: string) => Promise<Usuario>
  logout: () => Promise<void>
  changePassword: (actual: string, nueva: string) => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
