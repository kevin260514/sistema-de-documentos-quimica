import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { Route, Routes, useLocation } from 'react-router-dom'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthProvider'
import { useAuth } from '../auth/useAuth'
import { LoginPage } from './LoginPage'

function InicioPrueba() {
  const { usuario } = useAuth()
  const location = useLocation()
  return <p>Sesión de {usuario?.usuarioId} en {location.pathname}</p>
}

describe('inicio de sesión', () => {
  it('envía credenciales a la API y conserva la sesión recibida', async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      if (url === '/api/auth/csrf') {
        return Response.json({ headerName: 'X-XSRF-TOKEN', token: 'csrf-demo' })
      }
      if (url === '/api/auth/refresh') return Response.json({ detail: 'Sin sesión' }, { status: 401 })
      if (url === '/api/auth/login') {
        expect(init?.method).toBe('POST')
        expect(JSON.parse(String(init?.body))).toEqual({ correo: 'estudiante@uce.edu.ec', password: 'clave-demo' })
        expect(new Headers(init?.headers).get('X-XSRF-TOKEN')).toBe('csrf-demo')
        return Response.json({
          usuarioId: 'estudiante-1', roles: ['ESTUDIANTE'], debeCambiarPassword: false,
          accessToken: 'token-demo', tokenType: 'Bearer',
          expiresAt: new Date(Date.now() + 60_000).toISOString(),
        })
      }
      throw new Error(`Petición inesperada: ${url}`)
    })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/" element={<InicioPrueba />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>,
    )

    await waitFor(() => expect(screen.getByRole('heading', { name: 'Ingresa al sistema' })).toBeInTheDocument())
    fireEvent.change(screen.getByLabelText('Correo'), { target: { value: 'estudiante@uce.edu.ec' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'clave-demo' } })
    fireEvent.click(screen.getByRole('button', { name: 'Ingresar' }))

    expect(await screen.findByText('Sesión de estudiante-1 en /')).toBeInTheDocument()
    expect(fetchMock.mock.calls.filter(([url]) => url === '/api/auth/login')).toHaveLength(1)
  })
})
