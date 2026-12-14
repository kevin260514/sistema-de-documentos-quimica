import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { AccionConfirmada } from '../../components/AccionConfirmada'
import type { EstadoAval, Expediente } from '../expediente/expediente'
import type { AlActualizar } from '../expediente/PaginaExpediente'
import { generarAval } from './solicitudes'

const DEVOLUCION: Partial<Record<EstadoAval, string>> = {
  RECHAZADO: 'El Subdecanato rechazó',
  ANULADO: 'Secretaría anuló',
}

interface Props {
  expediente: Expediente
  alGenerar: AlActualizar
  alRecargar: () => void
}

/** T12: con las evidencias aprobadas, Secretaría genera el aval y lo envía a la firma del Subdecanato. */
export function GeneracionAval({ expediente, alGenerar, alRecargar }: Props) {
  const generacion = useMutation({
    mutationFn: () => generarAval(expediente.tramite.id, expediente.tramite.version),
    onSuccess: (actualizado) => alGenerar(actualizado, 'Aval generado: queda pendiente de la firma del Subdecanato.'),
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) alRecargar()
    },
  })
  // Los avales vienen del más reciente al más antiguo: si el último se devolvió, este es un reintento.
  const ultimo = expediente.avales[0]
  const devuelto = ultimo && ultimo.estado in DEVOLUCION ? ultimo : undefined

  return (
    <section aria-labelledby="titulo-generar" className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id="titulo-generar" className="font-semibold">Aval de la pasantía</h3>
      <p className="text-sm text-slate-700">
        {devuelto
          ? `${DEVOLUCION[devuelto.estado]} el aval ${devuelto.numero}. Revisa el motivo y genera uno nuevo.`
          : 'Las evidencias están aprobadas. Genera el aval para enviarlo a la firma del Subdecanato.'}
      </p>
      {generacion.isError && (
        <p role="alert" className="text-sm text-red-700">
          {generacion.error instanceof ApiError && generacion.error.status !== 500
            ? generacion.error.message
            : 'No pudimos generar el aval. Inténtalo de nuevo.'}
        </p>
      )}
      <AccionConfirmada tono="principal" etiqueta="Generar aval" confirmar="Sí, generar" enCurso="Generando…"
        pregunta={'Se le asignará el siguiente número de aval del año y pasará a la firma del Subdecanato. '
          + '¿Generar ahora?'}
        ejecutando={generacion.isPending} alConfirmar={() => generacion.mutate()} />
    </section>
  )
}
