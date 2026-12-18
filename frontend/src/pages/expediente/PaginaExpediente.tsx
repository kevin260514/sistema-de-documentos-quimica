import { useState, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useParams } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { BotonVolver } from '../../components/BotonVolver'
import { boton } from '../../components/estilos'
import { claveExpediente, obtenerExpediente, type Expediente } from './expediente'
import { VistaExpediente } from './VistaExpediente'

/** Tras una acción: guarda el expediente que devolvió el servidor y muestra el aviso. */
export type AlActualizar = (actualizado: Expediente, aviso: string) => void

interface Props {
  base: string
  volver: { ruta: string; texto: string }
  /** Prefijo de la consulta de la bandeja que debe recargarse tras una acción. */
  bandeja: string
  acciones: (expediente: Expediente, alActualizar: AlActualizar, alRecargar: () => void) => ReactNode
}

/** Carga el expediente de la ruta, lo muestra y deja debajo las acciones del rol. */
export function PaginaExpediente({ base, volver, bandeja, acciones }: Props) {
  const { id = '' } = useParams()
  const queryClient = useQueryClient()
  const [aviso, setAviso] = useState<string | null>(null)
  const expediente = useQuery({
    queryKey: claveExpediente(base, id),
    queryFn: ({ signal }) => obtenerExpediente(base, id, signal),
    retry: (intentos, error) => !(error instanceof ApiError && error.status === 404) && intentos < 2,
  })

  const alActualizar: AlActualizar = (actualizado, texto) => {
    queryClient.setQueryData(claveExpediente(base, id), actualizado)
    void queryClient.invalidateQueries({ queryKey: [bandeja] })
    setAviso(texto)
  }

  return (
    <section className="space-y-4">
      <BotonVolver a={volver.ruta} texto={volver.texto} />
      {expediente.isPending && <p role="status">Cargando expediente…</p>}
      {expediente.isError && (
        expediente.error instanceof ApiError && expediente.error.status === 404
          ? <p role="alert">No encontramos ese trámite.</p>
          : (
            <div className="space-y-2">
              <p role="alert">No pudimos cargar el expediente.</p>
              <button className={boton} onClick={() => void expediente.refetch()}>Reintentar</button>
            </div>
          )
      )}
      {expediente.data && (
        <>
          <VistaExpediente base={base} expediente={expediente.data} />
          {aviso && <p role="status" className="text-sm text-green-700">{aviso}</p>}
          {acciones(expediente.data, alActualizar, () => void expediente.refetch())}
        </>
      )}
    </section>
  )
}
