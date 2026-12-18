import type { EstadoPasantia } from '../types'

/** Quién debe actuar para que el trámite avance, y también quién mira la ruta. */
export type Actor = 'ESTUDIANTE' | 'SECRETARIA' | 'SUBDECANATO'

const PASOS = ['Solicitud', 'Evidencias', 'Aval', 'Finalizada'] as const

interface Momento {
  /** Índice en {@link PASOS} del paso en curso. */
  paso: number
  /** Quién debe actuar ahora; null cuando el trámite terminó. */
  actor: Actor | null
  /** Hubo una observación: el paso en curso se corrige. */
  observado?: boolean
  /** Qué sigue, dicho al estudiante y a quien revisa. */
  estudiante: string
  revisor: string
}

/** Los estados cerrados (cancelado, vencido) no tienen ruta: sus avisos ya explican qué pasó. */
const MOMENTOS: Partial<Record<EstadoPasantia, Momento>> = {
  BORRADOR: {
    paso: 0, actor: 'ESTUDIANTE',
    estudiante: 'Completa los datos y los documentos, y envía la solicitud.',
    revisor: 'El estudiante prepara su solicitud.',
  },
  ENVIADA: {
    paso: 0, actor: 'SECRETARIA',
    estudiante: 'Secretaría revisa tu solicitud.',
    revisor: 'Revisa la solicitud y apruébala u obsérvala.',
  },
  OBSERVADA: {
    paso: 0, actor: 'ESTUDIANTE', observado: true,
    estudiante: 'Corrige lo observado y vuelve a enviar la solicitud.',
    revisor: 'El estudiante corrige lo observado en la solicitud.',
  },
  APROBADA: {
    paso: 1, actor: 'ESTUDIANTE',
    estudiante: 'Al terminar la pasantía, sube tus evidencias y envíalas a revisión.',
    revisor: 'El estudiante sube sus evidencias al terminar la pasantía.',
  },
  EVIDENCIAS_ENVIADAS: {
    paso: 1, actor: 'SECRETARIA',
    estudiante: 'Secretaría revisa tus evidencias.',
    revisor: 'Revisa las evidencias y apruébalas u obsérvalas.',
  },
  EVIDENCIAS_OBSERVADAS: {
    paso: 1, actor: 'ESTUDIANTE', observado: true,
    estudiante: 'Corrige lo observado y vuelve a enviar las evidencias.',
    revisor: 'El estudiante corrige lo observado en las evidencias.',
  },
  EVIDENCIAS_APROBADAS: {
    paso: 2, actor: 'SECRETARIA',
    estudiante: 'Secretaría prepara tu aval.',
    revisor: 'Genera el aval de la pasantía.',
  },
  AVAL_PENDIENTE_FIRMA: {
    paso: 2, actor: 'SUBDECANATO',
    estudiante: 'Tu aval espera la firma del Subdecanato.',
    revisor: 'El aval espera la firma del Subdecanato.',
  },
  FINALIZADA: {
    paso: 3, actor: null,
    estudiante: 'Tu pasantía terminó: el Subdecanato firmó tu aval.',
    revisor: 'Pasantía finalizada: el aval está firmado.',
  },
}

const QUIEN: Record<Actor, string> = {
  ESTUDIANTE: 'al estudiante',
  SECRETARIA: 'a Secretaría',
  SUBDECANATO: 'al Subdecanato',
}

/**
 * Los pasos del trámite, en cuál está y qué sigue. Resalta cuando le toca actuar a quien lo mira, para que sepa sin
 * leer nada más si tiene algo pendiente.
 */
export function RutaTramite({ estado, lector }: { estado: EstadoPasantia; lector: Actor }) {
  const momento = MOMENTOS[estado]
  if (!momento) return null
  const { actor } = momento
  const terminado = actor === null
  const teToca = actor === lector
  const siguiente = lector === 'ESTUDIANTE' ? momento.estudiante : momento.revisor

  return (
    <section aria-label="Avance del trámite" className="tarjeta-superficie rounded-xl border p-4 sm:p-5">
      <ol className="flex">
        {PASOS.map((nombre, indice) => {
          const hecho = indice < momento.paso || terminado
          const actual = indice === momento.paso && !terminado
          return (
            <li key={nombre} aria-current={actual ? 'step' : undefined}
              className="relative flex flex-1 flex-col items-center gap-1.5 text-center">
              {indice > 0 && (
                <span aria-hidden="true"
                  className={`absolute top-4 right-1/2 z-0 h-0.5 w-full ${hecho || actual ? 'bg-uce-azul' : 'bg-slate-200'}`} />
              )}
              <span className={`relative z-10 flex h-8 w-8 items-center justify-center rounded-full text-sm font-bold ${circulo(hecho, actual, momento.observado)}`}>
                {hecho ? <Visto /> : indice + 1}
              </span>
              <span className={`text-xs sm:text-sm ${actual ? 'font-semibold text-uce-noche' : hecho ? 'text-slate-700' : 'text-slate-500'}`}>
                {nombre}
                <span className="sr-only">{hecho ? ', completado' : actual ? ', en curso' : ', pendiente'}</span>
              </span>
            </li>
          )
        })}
      </ol>
      <div className={`mt-4 flex flex-wrap items-center gap-x-3 gap-y-1 rounded-lg px-3 py-2.5 text-sm ${aviso(teToca, terminado)}`}>
        <span className="font-semibold">
          {actor === null ? 'Completado' : teToca ? 'Te toca' : `Espera ${QUIEN[actor]}`}
        </span>
        <span>{siguiente}</span>
      </div>
    </section>
  )
}

function circulo(hecho: boolean, actual: boolean, observado?: boolean) {
  if (hecho) return 'bg-uce-azul text-white'
  if (actual && observado) return 'bg-amber-50 text-amber-700 ring-2 ring-uce-oro'
  if (actual) return 'bg-white text-uce-azul ring-2 ring-uce-azul shadow-[0_0_0_5px_var(--color-uce-celeste-claro)]'
  return 'bg-white text-slate-500 ring-1 ring-slate-300'
}

function aviso(teToca: boolean, terminado: boolean) {
  if (terminado) return 'bg-green-50 text-green-700'
  if (teToca) return 'bg-amber-50 text-slate-800 ring-1 ring-amber-300'
  return 'bg-uce-celeste-claro text-slate-700'
}

function Visto() {
  return (
    <svg aria-hidden="true" viewBox="0 0 20 20" className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth="2.5"
      strokeLinecap="round" strokeLinejoin="round">
      <path d="M4.5 10.5l3.5 3.5 7.5-8" />
    </svg>
  )
}
