import { useState, type FormEvent } from 'react'
import { ApiError } from '../../api/client'

interface Props {
  guardando: boolean
  alGuardar: (passwordTemporal: string) => Promise<void>
  alCancelar: () => void
}

export function FormularioRestablecimiento({ guardando, alGuardar, alCancelar }: Props) {
  const [error, setError] = useState<string | null>(null)

  async function guardar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (guardando) return
    const campos = new FormData(event.currentTarget)
    const temporal = String(campos.get('passwordTemporal'))
    if (temporal !== campos.get('confirmacion')) {
      setError('Las contraseñas no coinciden.')
      return
    }
    setError(null)
    try {
      await alGuardar(temporal)
    } catch (e) {
      setError(e instanceof ApiError && e.status === 400
        ? 'Usa una contraseña diferente de la actual y que cumpla la política.'
        : 'No se pudo restablecer la contraseña.')
    }
  }

  const campo = 'mt-1 block w-full rounded-md border border-slate-300 px-3 py-2'
  const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'

  return (
    <form onSubmit={guardar} aria-label="Restablecer contraseña">
      <fieldset disabled={guardando} className="space-y-3">
        <legend className="font-medium">Contraseña temporal nueva</legend>
        <p className="text-sm text-slate-600">
          Al guardar, se cerrarán las sesiones actuales. La persona deberá cambiar la contraseña al ingresar.
        </p>
        <label className="block text-sm">
          Contraseña temporal
          <input className={campo} name="passwordTemporal" type="password" autoComplete="new-password"
            minLength={15} maxLength={72} required />
        </label>
        <label className="block text-sm">
          Confirmar contraseña temporal
          <input className={campo} name="confirmacion" type="password" autoComplete="new-password"
            minLength={15} maxLength={72} required />
        </label>
        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
        <div className="flex gap-2">
          <button className={boton} type="submit">{guardando ? 'Guardando…' : 'Guardar contraseña temporal'}</button>
          <button className={boton} type="button" onClick={alCancelar}>Cancelar</button>
        </div>
      </fieldset>
    </form>
  )
}
