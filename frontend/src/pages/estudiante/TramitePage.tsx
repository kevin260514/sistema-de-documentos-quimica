import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useParams } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { AvisoCancelacion } from '../../components/AvisoCancelacion'
import { AvisoPlazo } from '../../components/AvisoPlazo'
import { BotonVolver } from '../../components/BotonVolver'
import { EstadoTramite } from '../../components/EstadoTramite'
import { ResumenTramite } from '../../components/ResumenTramite'
import { RutaTramite } from '../../components/RutaTramite'
import { boton } from '../../components/estilos'
import { formatoFechaHora } from '../../components/formato'
import { AvisoTramite } from './AvisoTramite'
import { CancelacionPropia } from './CancelacionPropia'
import { DocumentosEtapa } from './DocumentosEtapa'
import { EnvioEtapa } from './EnvioEtapa'
import { FormularioBorrador } from './FormularioBorrador'
import { claveTramite, obtenerTramite, tieneEvidencias, type DetalleTramite } from './tramite'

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
      <BotonVolver a="/estudiante" texto="Mis trámites" />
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
              {tramite.data.periodo} <EstadoTramite estado={tramite.data.estado} />
            </p>
          </header>
          <RutaTramite estado={tramite.data.estado} lector="ESTUDIANTE" />
          {tramite.data.observacion && (
            <div role="note" className="rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm">
              <p className="font-semibold">Observación de Secretaría</p>
              <p className="mt-1 whitespace-pre-wrap text-slate-800">{tramite.data.observacion}</p>
              {tramite.data.etapaEditable && (
                <p className="mt-2 text-slate-700">
                  Corrige lo indicado y vuelve a enviar
                  {tramite.data.etapaEditable === 'EVIDENCIAS' ? ' las evidencias.' : ' la solicitud.'}
                  {tramite.data.plazoCorreccion && (
                    <> Tienes hasta el <strong>{formatoFechaHora(tramite.data.plazoCorreccion)}</strong>; después, el
                      trámite vence.</>
                  )}
                </p>
              )}
            </div>
          )}
          {tramite.data.cancelacion && <AvisoCancelacion cancelacion={tramite.data.cancelacion} />}
          <AvisoPlazo estado={tramite.data.estado} plazo={tramite.data.plazoCorreccion} lector="estudiante" />
          <AvisoTramite id={tramite.data.id} estado={tramite.data.estado} />
          {guardado && <p role="status" className="text-sm text-green-700">Cambios guardados.</p>}
          {tramite.data.editable
            ? (
              <FormularioBorrador key={`borrador-${tramite.data.version}`} tramite={tramite.data} alGuardar={actualizar}
                alEditar={() => setGuardado(false)} alRecargar={() => void tramite.refetch()} />
            )
            : <ResumenTramite tramite={tramite.data} />}
          <DocumentosEtapa tramite={tramite.data.id} etapa="SOLICITUD"
            editable={tramite.data.etapaEditable === 'SOLICITUD'} />
          {tieneEvidencias(tramite.data.estado) && (
            <DocumentosEtapa tramite={tramite.data.id} etapa="EVIDENCIAS"
              editable={tramite.data.etapaEditable === 'EVIDENCIAS'} />
          )}
          {tramite.data.etapaEditable && (
            <EnvioEtapa tramite={tramite.data} etapa={tramite.data.etapaEditable} alEnviar={actualizar}
              alRecargar={() => void tramite.refetch()} />
          )}
          {tramite.data.cancelable && (
            <CancelacionPropia key={`cancelacion-${tramite.data.version}`} tramite={tramite.data} alCancelar={actualizar}
              alRecargar={() => void tramite.refetch()} />
          )}
        </>
      )}
    </section>
  )
}
