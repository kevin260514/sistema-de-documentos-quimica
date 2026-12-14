import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { AccionConMotivo } from '../../components/AccionConMotivo'
import { cancelarTramite, type DetalleTramite } from './tramite'

interface Props {
  tramite: DetalleTramite
  alCancelar: (actualizado: DetalleTramite) => void
  alRecargar: () => void
}

/** T17: el estudiante desiste de su trámite; después puede empezar otro. */
export function CancelacionPropia({ tramite, alCancelar, alRecargar }: Props) {
  const cancelacion = useMutation({
    mutationFn: (motivo: string) => cancelarTramite(tramite.id, tramite.version, motivo),
    onSuccess: alCancelar,
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) alRecargar()
    },
  })
  const enviado = tramite.estado !== 'BORRADOR'

  return (
    <details className="rounded-lg border border-slate-200 bg-white p-4">
      <summary className="cursor-pointer text-sm font-semibold">Cancelar este trámite</summary>
      <div className="mt-3 space-y-3">
        <p className="text-sm text-slate-700">
          La cancelación es definitiva: el trámite termina sin aval
          {enviado ? ' y Secretaría recibirá el motivo' : ''}. Después podrás crear un trámite nuevo.
        </p>
        {cancelacion.isError && (
          <p role="alert" className="text-sm text-red-700">
            {cancelacion.error instanceof ApiError && cancelacion.error.status !== 500
              ? cancelacion.error.message
              : 'No pudimos cancelar el trámite. Inténtalo de nuevo.'}
          </p>
        )}
        <AccionConMotivo indicacion="¿Por qué lo cancelas? (obligatorio)" etiqueta="Cancelar trámite"
          pregunta="No podrás retomarlo. ¿Cancelar el trámite?" confirmar="Sí, cancelar" enCurso="Cancelando…"
          ejecutando={cancelacion.isPending} alConfirmar={cancelacion.mutate} />
      </div>
    </details>
  )
}
