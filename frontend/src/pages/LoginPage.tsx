import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'
import { Monograma } from '../components/Monograma'
import { botonPrincipal, campo } from '../components/estilos'

const esquema = z.object({
  correo: z.string().min(1, 'Ingresa tu correo').email('Correo no válido'),
  password: z.string().min(1, 'Ingresa tu contraseña'),
})

type Formulario = z.infer<typeof esquema>

export function LoginPage() {
  const { usuario, login } = useAuth()
  const navigate = useNavigate()
  const { state } = useLocation()
  const passwordChanged = state?.passwordChanged === true
  const [error, setError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<Formulario>({ resolver: zodResolver(esquema) })

  if (usuario) return <Navigate to="/" replace />

  async function enviar(datos: Formulario) {
    setError(null)
    try {
      await login(datos.correo, datos.password)
      navigate('/', { replace: true })
    } catch (e) {
      setError(
        e instanceof ApiError && e.status === 401
          ? 'Correo o contraseña incorrectos'
          : 'No se pudo iniciar sesión. Intenta de nuevo.',
      )
    }
  }

  return (
    <div className="grid min-h-screen bg-uce-fondo md:grid-cols-[5fr_6fr]">
      <section className="relative overflow-hidden border-b-4 border-uce-oro bg-uce-noche px-8 py-10 text-white md:border-r-4 md:border-b-0 md:px-12 md:py-16">
        {/* Aros concéntricos que evocan el escudo, sin reproducirlo. */}
        <div aria-hidden="true"
          className="pointer-events-none absolute -right-20 -bottom-28 hidden h-64 w-64 rounded-full border-[3px] border-uce-oro md:block" />
        <div aria-hidden="true"
          className="pointer-events-none absolute -right-8 -bottom-16 hidden h-40 w-40 rounded-full border border-uce-oro-claro/60 md:block" />
        <div className="relative flex h-full max-w-md flex-col gap-8">
          <div className="flex items-center gap-3">
            <Monograma tamano={48} />
            <p className="text-sm leading-snug text-slate-200">
              Universidad Central del Ecuador
              <br />
              Facultad de Química
            </p>
          </div>
          <div className="space-y-4 md:mt-auto">
            <h1 className="font-titulo text-4xl leading-tight font-semibold md:text-5xl">Pasantías</h1>
            <p className="max-w-sm text-base leading-relaxed text-slate-200">
              Solicitud, evidencias y aval de tu pasantía en un solo lugar, con aviso de cada paso.
            </p>
          </div>
        </div>
      </section>

      <div className="flex items-center justify-center px-6 py-12">
        <form onSubmit={handleSubmit(enviar)} noValidate
          className="w-full max-w-sm space-y-5 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
          <header className="space-y-1">
            <h2 className="text-2xl font-semibold text-uce-noche">Ingresa al sistema</h2>
            <p className="text-sm text-slate-600">Usa el correo y la contraseña que te entregó la Facultad.</p>
          </header>

          <div className="space-y-1">
            <label htmlFor="correo" className="text-sm font-medium">
              Correo
            </label>
            <input id="correo" type="email" autoComplete="username" className={campo} {...register('correo')} />
            {errors.correo && <p className="text-sm text-red-700">{errors.correo.message}</p>}
          </div>

          <div className="space-y-1">
            <label htmlFor="password" className="text-sm font-medium">
              Contraseña
            </label>
            <input id="password" type="password" autoComplete="current-password" className={campo}
              {...register('password')} />
            {errors.password && <p className="text-sm text-red-700">{errors.password.message}</p>}
          </div>

          {passwordChanged && (
            <p role="status" className="rounded-md border border-green-300 bg-green-50 px-3 py-2 text-sm text-green-700">
              Contraseña actualizada. Inicia sesión de nuevo.
            </p>
          )}
          {error && (
            <p role="alert" className="rounded-md border border-red-600/30 bg-red-600/5 px-3 py-2 text-sm text-red-700">
              {error}
            </p>
          )}

          <button type="submit" disabled={isSubmitting} className={`${botonPrincipal} h-11 w-full`}>
            {isSubmitting ? 'Ingresando…' : 'Ingresar'}
          </button>
        </form>
      </div>
    </div>
  )
}
