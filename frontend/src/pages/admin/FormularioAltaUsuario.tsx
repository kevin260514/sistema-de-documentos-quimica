import { useState, type FormEvent } from 'react'
import { api, ApiError } from '../../api/client'

interface Props {
  alCancelar: () => void
  alCrear: (id: string) => void
}

const campo = 'mt-1 block w-full rounded-md border border-slate-300 px-3 py-2'
const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'

export function FormularioAltaUsuario({ alCancelar, alCrear }: Props) {
  const [guardando, setGuardando] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function guardar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (guardando) return
    const campos = new FormData(event.currentTarget)
    setError(null)
    setGuardando(true)

    try {
      const cuenta = await api.post<{ id: string }>('/admin/usuarios', {
        cedula: String(campos.get('cedula')).trim(),
        nombres: String(campos.get('nombres')).trim(),
        apellidos: String(campos.get('apellidos')).trim(),
        correo: String(campos.get('correo')).trim(),
        rol: campos.get('rol'),
        passwordTemporal: campos.get('passwordTemporal'),
      })
      alCrear(cuenta.id)
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) {
        setError('La cédula o el correo ya están asociados a otra cuenta.')
      } else if (e instanceof ApiError && e.status === 400) {
        setError('Revisa los datos y la política de contraseña temporal.')
      } else {
        setError('No se pudo crear la cuenta.')
      }
    } finally {
      setGuardando(false)
    }
  }

  return (
    <form aria-label="Crear cuenta" onSubmit={guardar}
      className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 className="font-semibold">Nueva cuenta</h3>
      <fieldset disabled={guardando} className="space-y-3">
        <label className="block text-sm">
          Cédula
          <input className={campo} name="cedula" inputMode="numeric" pattern="[0-9]{10}"
            maxLength={10} required />
        </label>
        <label className="block text-sm">
          Nombres
          <input className={campo} name="nombres" maxLength={100} required />
        </label>
        <label className="block text-sm">
          Apellidos
          <input className={campo} name="apellidos" maxLength={100} required />
        </label>
        <label className="block text-sm">
          Correo
          <input className={campo} name="correo" type="email" maxLength={150} required />
        </label>
        <label className="block text-sm">
          Rol inicial
          <select className={campo} name="rol" defaultValue="" required>
            <option value="" disabled>Selecciona un rol</option>
            <option value="ESTUDIANTE">Estudiante</option>
            <option value="SECRETARIO">Secretario</option>
            <option value="SUBDECANO">Subdecano</option>
          </select>
        </label>
        <label className="block text-sm">
          Contraseña temporal
          <input className={campo} name="passwordTemporal" type="password"
            autoComplete="new-password" minLength={15} maxLength={72} required
            aria-describedby="politica-clave-temporal" />
        </label>
        <p id="politica-clave-temporal" className="text-sm text-slate-600">
          Usa al menos 15 caracteres. La persona deberá cambiar la contraseña al ingresar.
        </p>
        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
        <div className="flex gap-2">
          <button type="submit" className={boton}>{guardando ? 'Creando…' : 'Guardar cuenta'}</button>
          <button type="button" className={boton} onClick={alCancelar}>Cancelar</button>
        </div>
      </fieldset>
    </form>
  )
}
