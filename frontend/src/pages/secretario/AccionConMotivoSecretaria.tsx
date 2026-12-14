import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { AccionConMotivo } from '../../components/AccionConMotivo'
import type { Expediente } from '../expediente/expediente'
import type { AlActualizar } from '../expediente/PaginaExpediente'
import { anularAval, cancelarTramite } from './solicitudes'

interface Props {
  expediente: Expediente
  alActualizar: AlActualizar
  alRecargar: () => void
}

interface Accion {
  id: string
  titulo: string
  descripcion: string
  etiqueta: string
  pregunta: string
  confirmar: string
  enCurso: string
  exito: string
  ejecutar: (id: string, version: number, motivo: string) => Promise<Expediente>
}

const ANULACION: Accion = {
  id: 'titulo-anular-aval',
  titulo: 'Anular el aval en firma',
  descripcion: 'Si encontraste un error en el aval, anúlalo antes de que el Subdecanato lo firme y genera uno nuevo.',
  etiqueta: 'Anular aval',
  pregunta: 'El Subdecanato ya no podrá firmarlo y recibirá el motivo. ¿Anular el aval?',
  confirmar: 'Sí, anular',
  enCurso: 'Anulando…',
  exito: 'Aval anulado: ya puedes generar uno nuevo.',
  ejecutar: anularAval,
}

const CANCELACION: Accion = {
  id: 'titulo-cancelar',
  titulo: 'Cancelar el trámite',
  descripcion: 'Úsalo solo si el estudiante desistió o el trámite no puede continuar. La cancelación es definitiva.',
  etiqueta: 'Cancelar trámite',
  pregunta: 'El trámite terminará sin aval y el estudiante recibirá el motivo. No se puede deshacer. ¿Cancelarlo?',
  confirmar: 'Sí, cancelar',
  enCurso: 'Cancelando…',
  exito: 'Trámite cancelado.',
  ejecutar: cancelarTramite,
}

/** T19 (A04): Secretaría anula el aval que espera la firma del Subdecanato. */
export function AnulacionAval(props: Props) {
  return <AccionSecretaria accion={ANULACION} {...props} />
}

/** T17: Secretaría cancela un trámite enviado que aún no tiene evidencias en revisión ni aval. */
export function CancelacionTramite(props: Props) {
  return <AccionSecretaria accion={CANCELACION} {...props} />
}

function AccionSecretaria({ accion, expediente, alActualizar, alRecargar }: Props & { accion: Accion }) {
  const { id, version } = expediente.tramite
  const mutacion = useMutation({
    mutationFn: (motivo: string) => accion.ejecutar(id, version, motivo),
    onSuccess: (actualizado) => alActualizar(actualizado, accion.exito),
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) alRecargar()
    },
  })

  return (
    <section aria-labelledby={accion.id} className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id={accion.id} className="font-semibold">{accion.titulo}</h3>
      <p className="text-sm text-slate-700">{accion.descripcion}</p>
      {mutacion.isError && (
        <p role="alert" className="text-sm text-red-700">
          {mutacion.error instanceof ApiError && mutacion.error.status !== 500
            ? mutacion.error.message
            : 'No pudimos registrar la acción. Inténtalo de nuevo.'}
        </p>
      )}
      <AccionConMotivo indicacion="Motivo (obligatorio)" etiqueta={accion.etiqueta} pregunta={accion.pregunta}
        confirmar={accion.confirmar} enCurso={accion.enCurso} ejecutando={mutacion.isPending}
        alConfirmar={mutacion.mutate} />
    </section>
  )
}
