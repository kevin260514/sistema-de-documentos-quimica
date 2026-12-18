import { useMutation } from '@tanstack/react-query'
import { botonPrincipal } from '../../components/estilos'
import type { EstadoPasantia } from '../../types'
import { descargarAvalFirmado } from './tramite'

/** Descarga del aval firmado cuando la pasantía terminó; qué sigue en otros estados lo dice la ruta del trámite. */
export function AvisoTramite({ id, estado }: { id: string; estado: EstadoPasantia }) {
  const descarga = useMutation({ mutationFn: () => descargarAvalFirmado(id) })
  if (estado !== 'FINALIZADA') return null

  return (
    <div role="note" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-green-300 bg-green-50 p-4 text-sm">
      <p className="font-medium text-green-700">Tu aval firmado está listo.</p>
      <button type="button" className={botonPrincipal} disabled={descarga.isPending} onClick={() => descarga.mutate()}>
        {descarga.isPending ? 'Descargando…' : 'Descargar aval firmado'}
      </button>
      {descarga.isError && <p role="alert" className="w-full text-red-700">No pudimos descargar el aval.</p>}
    </div>
  )
}
