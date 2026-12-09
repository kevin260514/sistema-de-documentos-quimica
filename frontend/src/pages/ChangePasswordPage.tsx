import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'

export function ChangePasswordPage() {
  const { changePassword } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const [sending, setSending] = useState(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending) return
    setError(null)

    const data = new FormData(event.currentTarget)
    const actual = String(data.get('actual'))
    const nueva = String(data.get('nueva'))
    if (nueva !== data.get('confirmacion')) {
      setError('Las contraseñas nuevas no coinciden.')
      return
    }

    setSending(true)
    try {
      await changePassword(actual, nueva)
      navigate('/login', { replace: true, state: { passwordChanged: true } })
    } catch (error) {
      const status = error instanceof ApiError ? error.status : null
      if (status === 400) setError('La contraseña nueva no cumple la política.')
      else if (status === 401) setError('Comprueba la contraseña actual o vuelve a iniciar sesión.')
      else setError('No se pudo cambiar la contraseña. Intenta de nuevo.')
    } finally {
      setSending(false)
    }
  }

  const inputClass = 'mt-1 w-full rounded-md border border-slate-300 px-3 py-2'

  return (
    <form onSubmit={submit} className="max-w-md space-y-4 rounded-xl border border-slate-200 bg-white p-6">
      <h2 className="text-lg font-semibold">Cambiar contraseña</h2>
      <p>Debes cambiar tu contraseña antes de entrar al sistema.</p>
      <label className="block text-sm font-medium">
        Contraseña actual
        <input className={inputClass} name="actual" type="password" autoComplete="current-password" required maxLength={256} />
      </label>
      <label className="block text-sm font-medium">
        Contraseña nueva
        <input className={inputClass} name="nueva" type="password" autoComplete="new-password" required maxLength={256} />
      </label>
      <label className="block text-sm font-medium">
        Confirma la contraseña nueva
        <input className={inputClass} name="confirmacion" type="password" autoComplete="new-password" required maxLength={256} />
      </label>
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
      <button type="submit" disabled={sending} className="rounded-md bg-slate-900 px-4 py-2 text-white disabled:opacity-60">
        {sending ? 'Guardando…' : 'Cambiar contraseña'}
      </button>
    </form>
  )
}
