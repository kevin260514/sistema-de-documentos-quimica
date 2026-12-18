import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'
import { Escudo, MarcaAgua } from '../components/Escudo'
import { botonPrincipal, campo } from '../components/estilos'
import { FACULTAD, UNIVERSIDAD } from '../institucion'

const esquema = z.object({
  correo: z.string().min(1, 'Ingresa tu correo').email('Correo no válido'),
  password: z.string().min(1, 'Ingresa tu contraseña'),
})

type Formulario = z.infer<typeof esquema>

/** El recorrido del trámite, en el orden en que ocurre. */
const ETAPAS = [
  ['Solicitud', 'Registras la entidad, las fechas y los documentos; Secretaría la revisa.'],
  ['Evidencias', 'Al terminar la pasantía subes el informe, el certificado y la asistencia.'],
  ['Aval', 'Secretaría lo genera y el Subdecanato lo firma.'],
] as const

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
      <section className="relative overflow-hidden border-b-[3px] border-uce-oro bg-gradient-to-br from-uce-noche via-[#2f3570] to-[#2d5a8f] px-8 py-10 text-white md:border-r-[3px] md:border-b-0 md:px-12 md:py-14">
        {/* Halo celeste detrás del escudo: el único adorno de la pantalla. */}
        <div aria-hidden="true"
          className="pointer-events-none absolute -top-24 -left-24 h-96 w-96 rounded-full bg-uce-celeste/25 blur-3xl" />
        <div className="relative flex h-full max-w-md flex-col gap-10">
          <div className="flex items-center gap-4">
            <span className="rounded-full bg-white p-1 shadow-lg shadow-black/20 ring-4 ring-uce-oro/80">
              <Escudo tamano={96} />
            </span>
            <p className="text-sm leading-snug text-uce-celeste-claro">
              {UNIVERSIDAD}
              <br />
              <span className="font-semibold text-white">{FACULTAD}</span>
            </p>
          </div>
          <div className="space-y-4">
            <h1 className="font-titulo text-4xl leading-tight font-semibold md:text-5xl">Pasantías</h1>
            <p className="max-w-sm text-base leading-relaxed text-uce-celeste-claro">
              Solicitud, evidencias y aval de tu pasantía en un solo lugar, con aviso de cada paso.
            </p>
          </div>
          <ol className="hidden space-y-4 md:mt-auto md:block">
            {ETAPAS.map(([nombre, detalle], indice) => (
              <li key={nombre} className="flex gap-3">
                <span aria-hidden="true"
                  className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-uce-oro text-sm font-bold text-uce-noche">
                  {indice + 1}
                </span>
                <span className="text-sm leading-snug">
                  <span className="block font-semibold text-white">{nombre}</span>
                  <span className="text-uce-celeste-claro/90">{detalle}</span>
                </span>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <div className="relative isolate flex items-center justify-center px-6 py-12">
        <MarcaAgua className="max-md:hidden md:left-[45.45%]" />
        <form onSubmit={handleSubmit(enviar)} noValidate
          className="w-full max-w-sm space-y-5 rounded-2xl border border-slate-200 border-t-4 border-t-uce-oro bg-white p-6 shadow-xl shadow-uce-noche/10 sm:p-8">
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
