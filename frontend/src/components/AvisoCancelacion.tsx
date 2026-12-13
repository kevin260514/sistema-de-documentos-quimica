import type { Cancelacion } from '../pages/estudiante/tramite'
import { formatoFechaHora } from './formato'

/** Quién canceló el trámite, cuándo y por qué; lo ven el estudiante y Secretaría. */
export function AvisoCancelacion({ cancelacion }: { cancelacion: Cancelacion }) {
  return (
    <div role="note" className="rounded-lg border border-slate-300 bg-slate-50 p-4 text-sm">
      <p className="font-semibold">
        Trámite cancelado {cancelacion.porSecretaria ? 'por Secretaría' : 'por el estudiante'} el{' '}
        {formatoFechaHora(cancelacion.canceladaEn)}
      </p>
      <p className="mt-1 whitespace-pre-wrap text-slate-800">{cancelacion.motivo}</p>
    </div>
  )
}
