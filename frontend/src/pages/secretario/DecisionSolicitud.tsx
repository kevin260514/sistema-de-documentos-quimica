import { useState, type FormEvent } from 'react'
import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import type { Etapa } from '../../types'
import type { Decision, Expediente } from '../expediente/expediente'
import type { AlActualizar } from '../expediente/PaginaExpediente'
import { revisarSolicitud } from './solicitudes'
import { boton, botonPrincipal, campo } from '../../components/estilos'

const MAX_COMENTARIO = 2000

const OBJETO: Record<Etapa, string> = { SOLICITUD: 'la solicitud', EVIDENCIAS: 'las evidencias' }

interface Props {
  expediente: Expediente
  etapa: Etapa
  alDecidir: AlActualizar
  alRecargar: () => void
}

/**
 * Aprobar u observar la etapa en revisión (T02/T03 o T08/T09). Observar exige comentario: es lo que el estudiante
 * leerá para corregir.
 */
export function DecisionSolicitud({ expediente, etapa, alDecidir, alRecargar }: Props) {
  const [decision, setDecision] = useState<Decision | null>(null)
  const [comentario, setComentario] = useState('')
  const [aviso, setAviso] = useState<string | null>(null)
  const revision = useMutation({
    mutationFn: () => revisarSolicitud(expediente.tramite.id, expediente.tramite.version, decision!, comentario),
    onSuccess: (actualizado) => alDecidir(actualizado, 'Decisión registrada.'),
    onError: (error) => setAviso(error instanceof ApiError && error.status !== 500
      ? error.message
      : 'No pudimos registrar la decisión. Inténtalo de nuevo.'),
  })
  const conflicto = revision.error instanceof ApiError && revision.error.status === 409

  function registrar(event: FormEvent) {
    event.preventDefault()
    if (!decision) return setAviso(`Elige si apruebas u observas ${OBJETO[etapa]}.`)
    if (decision === 'OBSERVADO' && !comentario.trim()) return setAviso('Escribe qué debe corregir el estudiante.')
    setAviso(null)
    revision.mutate()
  }

  return (
    <form onSubmit={registrar} aria-labelledby="titulo-decision"
      className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id="titulo-decision" className="font-semibold">Decisión sobre {OBJETO[etapa]}</h3>
      <fieldset disabled={revision.isPending} className="space-y-3">
        <legend className="sr-only">Decisión sobre {OBJETO[etapa]}</legend>
        <div className="flex flex-wrap gap-4 text-sm">
          <label className="flex items-center gap-2">
            <input type="radio" name="decision" checked={decision === 'APROBADO'} onChange={() => setDecision('APROBADO')} />
            Aprobar
          </label>
          <label className="flex items-center gap-2">
            <input type="radio" name="decision" checked={decision === 'OBSERVADO'} onChange={() => setDecision('OBSERVADO')} />
            Observar
          </label>
        </div>
        <label className="block text-sm">
          Comentario {decision === 'OBSERVADO' ? '(obligatorio)' : '(opcional)'}
          <textarea className={campo} rows={4} maxLength={MAX_COMENTARIO} value={comentario}
            onChange={(event) => setComentario(event.target.value)} />
        </label>
        {aviso && <p role="alert" className="text-sm text-red-700">{aviso}</p>}
        <div className="flex flex-wrap gap-2">
          <button type="submit" className={botonPrincipal} disabled={conflicto}>
            {revision.isPending ? 'Registrando…' : 'Registrar decisión'}
          </button>
          {conflicto && <button type="button" className={boton} onClick={alRecargar}>Cargar datos actuales</button>}
        </div>
      </fieldset>
    </form>
  )
}
