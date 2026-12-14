import type { EstadoPasantia } from '../types'
import { formatoFechaHora } from './formato'

interface Props {
  estado: EstadoPasantia
  plazo: string | null
  /** Quién lo lee: al estudiante se le dice qué puede hacer; a Secretaría, qué espera del estudiante. */
  lector: 'estudiante' | 'secretaria'
}

/**
 * Fecha límite para corregir un trámite observado, o cuándo venció (SPEC-020). El estudiante ve su plazo vigente
 * junto a la observación, así que aquí solo se le muestra el vencimiento.
 */
export function AvisoPlazo({ estado, plazo, lector }: Props) {
  if (!plazo) return null
  const fecha = formatoFechaHora(plazo)
  if (estado === 'VENCIDA') {
    return (
      <div role="note" className="rounded-lg border border-slate-300 bg-slate-50 p-4 text-sm">
        <p className="font-semibold">El plazo para corregir venció el {fecha}</p>
        {lector === 'estudiante' && (
          <p className="mt-1 text-slate-800">Si aún necesitas el aval, crea un trámite nuevo desde Mis trámites.</p>
        )}
      </div>
    )
  }
  if (lector === 'estudiante') return null
  return (
    <p role="note" className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm">
      El estudiante tiene hasta el {fecha} para corregir y reenviar. Después, el trámite vence.
    </p>
  )
}
