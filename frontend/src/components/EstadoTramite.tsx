import type { EstadoPasantia } from '../types'
import { nombreEstado } from '../pages/estudiante/tramite'

type Tono = 'preparacion' | 'revision' | 'atencion' | 'avance' | 'finalizado' | 'cerrado'

/** Qué significa cada estado para quien lo mira: quién tiene que actuar o si ya terminó. */
const TONO: Record<EstadoPasantia, Tono> = {
  BORRADOR: 'preparacion',
  ENVIADA: 'revision',
  EVIDENCIAS_ENVIADAS: 'revision',
  AVAL_PENDIENTE_FIRMA: 'revision',
  OBSERVADA: 'atencion',
  EVIDENCIAS_OBSERVADAS: 'atencion',
  APROBADA: 'avance',
  EVIDENCIAS_APROBADAS: 'avance',
  FINALIZADA: 'finalizado',
  VENCIDA: 'cerrado',
  CANCELADA: 'cerrado',
}

const CLASES: Record<Tono, string> = {
  preparacion: 'border-slate-300 bg-white text-slate-700',
  revision: 'border-uce-azul/30 bg-sky-50 text-uce-azul-oscuro',
  atencion: 'border-amber-300 bg-amber-50 text-amber-700',
  avance: 'border-green-300 bg-green-50 text-green-700',
  finalizado: 'border-uce-verde bg-uce-verde text-white',
  cerrado: 'border-slate-300 bg-slate-100 text-slate-600',
}

/** El estado del trámite como etiqueta con el color de lo que significa. */
export function EstadoTramite({ estado }: { estado: EstadoPasantia }) {
  return (
    <span className={`inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap first-letter:uppercase ${CLASES[TONO[estado]]}`}>
      {nombreEstado(estado)}
    </span>
  )
}
