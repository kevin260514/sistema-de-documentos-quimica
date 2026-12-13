import { useMutation } from '@tanstack/react-query'
import { boton } from '../../components/estilos'
import type { EstadoPasantia } from '../../types'
import { descargarAvalFirmado } from './tramite'

const AVISOS: Partial<Record<EstadoPasantia, string>> = {
  APROBADA: 'Secretaría aprobó tu solicitud. Al terminar la pasantía, sube tus evidencias y envíalas a revisión.',
  EVIDENCIAS_APROBADAS: 'Secretaría aprobó tus evidencias y está preparando tu aval.',
  AVAL_PENDIENTE_FIRMA: 'Tu aval está generado y espera la firma del Subdecanato.',
  FINALIZADA: 'Tu pasantía terminó: el Subdecanato firmó tu aval.',
}

/** Qué pasa con el trámite cuando el estudiante no tiene nada que hacer, o ya puede descargar su aval. */
export function AvisoTramite({ id, estado }: { id: string; estado: EstadoPasantia }) {
  const descarga = useMutation({ mutationFn: () => descargarAvalFirmado(id) })
  const aviso = AVISOS[estado]
  if (!aviso) return null

  return (
    <div role="note" className="space-y-2 rounded-lg border border-green-300 bg-green-50 p-4 text-sm">
      <p>{aviso}</p>
      {estado === 'FINALIZADA' && (
        <>
          <button type="button" className={boton} disabled={descarga.isPending} onClick={() => descarga.mutate()}>
            {descarga.isPending ? 'Descargando…' : 'Descargar aval firmado'}
          </button>
          {descarga.isError && <p role="alert" className="text-red-700">No pudimos descargar el aval.</p>}
        </>
      )}
    </div>
  )
}
