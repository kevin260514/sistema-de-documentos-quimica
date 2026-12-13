import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { ResumenTramite } from '../../components/ResumenTramite'
import { boton } from '../../components/estilos'
import { DocumentosSolicitud } from './DocumentosSolicitud'
import { EnvioSolicitud } from './EnvioSolicitud'
import { FormularioBorrador } from './FormularioBorrador'
import { claveTramite, nombreEstado, obtenerTramite, type DetalleTramite } from './tramite'


export function TramitePage() {
  const { id = '' } = useParams()
  const queryClient = useQueryClient()
  const [guardado, setGuardado] = useState(false)
  const tramite = useQuery({
    queryKey: claveTramite(id),
    queryFn: ({ signal }) => obtenerTramite(id, signal),
    retry: (intentos, error) => !(error instanceof ApiError && error.status === 404) && intentos < 2,
  })

  function actualizar(actualizado: DetalleTramite) {
    queryClient.setQueryData(claveTramite(id), actualizado)
    void queryClient.invalidateQueries({ queryKey: ['mis-tramites'] })
    setGuardado(actualizado.editable)
  }

  return (
    <section className="space-y-4">
      <Link to="/estudiante" className="text-sm text-slate-600 hover:underline">← Mis trámites</Link>
      {tramite.isPending && <p role="status">Cargando trámite…</p>}
      {tramite.isError && (
        tramite.error instanceof ApiError && tramite.error.status === 404
          ? <p role="alert">No encontramos ese trámite.</p>
          : (
            <div className="space-y-2">
              <p role="alert">No pudimos cargar el trámite.</p>
              <button className={boton} onClick={() => void tramite.refetch()}>Reintentar</button>
            </div>
          )
      )}
      {tramite.data && (
        <>
          <header className="space-y-1">
            <h2 className="text-xl font-semibold">{tramite.data.entidad?.nombre ?? 'Pasantía sin entidad asignada'}</h2>
            <p className="text-sm text-slate-600">
              {tramite.data.periodo} · <span className="font-semibold">{nombreEstado(tramite.data.estado)}</span>
            </p>
          </header>
          {tramite.data.observacion && (
            <div role="note" className="rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm">
              <p className="font-semibold">Observación de Secretaría</p>
              <p className="mt-1 whitespace-pre-wrap text-slate-800">{tramite.data.observacion}</p>
              {tramite.data.editable && (
                <p className="mt-2 text-slate-700">Corrige lo indicado y vuelve a enviar la solicitud.</p>
              )}
            </div>
          )}
          {guardado && <p role="status" className="text-sm text-green-700">Cambios guardados.</p>}
          {tramite.data.editable
            ? (
              <FormularioBorrador key={tramite.data.version} tramite={tramite.data} alGuardar={actualizar}
                alEditar={() => setGuardado(false)} alRecargar={() => void tramite.refetch()} />
            )
            : <ResumenTramite tramite={tramite.data} />}
          <DocumentosSolicitud tramite={tramite.data.id} editable={tramite.data.editable} />
          {tramite.data.editable && (
            <EnvioSolicitud tramite={tramite.data} alEnviar={actualizar} alRecargar={() => void tramite.refetch()} />
          )}
        </>
      )}
    </section>
  )
}
