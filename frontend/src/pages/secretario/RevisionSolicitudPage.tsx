import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { DatosDocumento } from '../../components/DatosDocumento'
import { ResumenTramite } from '../../components/ResumenTramite'
import { boton } from '../../components/estilos'
import { formatoFechaHora } from '../../components/formato'
import type { DocumentoSubido, Requisito } from '../estudiante/documentos'
import { nombreEstado } from '../estudiante/tramite'
import { DecisionSolicitud } from './DecisionSolicitud'
import {
  claveExpediente, descargarDocumentoDeSolicitud, obtenerExpediente, type Expediente, type RevisionRegistrada,
} from './solicitudes'

export function RevisionSolicitudPage() {
  const { id = '' } = useParams()
  const queryClient = useQueryClient()
  const [decidida, setDecidida] = useState(false)
  const expediente = useQuery({
    queryKey: claveExpediente(id),
    queryFn: ({ signal }) => obtenerExpediente(id, signal),
    retry: (intentos, error) => !(error instanceof ApiError && error.status === 404) && intentos < 2,
  })
  const descarga = useMutation({
    mutationFn: (documento: DocumentoSubido) => descargarDocumentoDeSolicitud(id, documento),
  })

  function registrarDecision(actualizado: Expediente) {
    queryClient.setQueryData(claveExpediente(id), actualizado)
    void queryClient.invalidateQueries({ queryKey: ['bandeja-secretaria'] })
    setDecidida(true)
  }

  const datos = expediente.data
  return (
    <section className="space-y-4">
      <Link to="/secretario" className="text-sm text-slate-600 hover:underline">← Bandeja de revisión</Link>
      {expediente.isPending && <p role="status">Cargando solicitud…</p>}
      {expediente.isError && (
        expediente.error instanceof ApiError && expediente.error.status === 404
          ? <p role="alert">No encontramos esa solicitud.</p>
          : (
            <div className="space-y-2">
              <p role="alert">No pudimos cargar la solicitud.</p>
              <button className={boton} onClick={() => void expediente.refetch()}>Reintentar</button>
            </div>
          )
      )}
      {datos && (
        <>
          <header className="space-y-1">
            <h2 className="text-xl font-semibold">{datos.estudiante.nombres} {datos.estudiante.apellidos}</h2>
            <p className="text-sm text-slate-600">
              {datos.estudiante.cedula} · {datos.estudiante.carrera}, nivel {datos.estudiante.nivel} ·{' '}
              {datos.estudiante.correo}
            </p>
            <p className="text-sm text-slate-600">
              {datos.tramite.periodo} · <span className="font-semibold">{nombreEstado(datos.tramite.estado)}</span>
            </p>
          </header>
          {decidida && <p role="status" className="text-sm text-green-700">Decisión registrada.</p>}
          <ResumenTramite tramite={datos.tramite} />

          {descarga.isError && <p role="alert" className="text-sm text-red-700">No pudimos descargar el documento.</p>}
          <ListaDocumentos id="titulo-documentos" titulo="Documentos de la solicitud" requisitos={datos.documentos}
            descargando={descarga.isPending} alDescargar={descarga.mutate} />
          {datos.evidencias.length > 0 && (
            <ListaDocumentos id="titulo-evidencias" titulo="Evidencias de la pasantía" requisitos={datos.evidencias}
              descargando={descarga.isPending} alDescargar={descarga.mutate} />
          )}

          {datos.revisiones.length > 0 && (
            <section aria-labelledby="titulo-historial" className="space-y-2 rounded-lg border border-slate-200 bg-white p-4">
              <h3 id="titulo-historial" className="font-semibold">Historial de revisiones</h3>
              <ul className="space-y-2 text-sm">
                {datos.revisiones.map((revision) => (
                  <li key={`${revision.fecha}-${revision.etapa}-${revision.decision}`}>
                    <span className="font-medium">{resultado(revision)}</span>
                    {' '}por {revision.revisor} · {formatoFechaHora(revision.fecha)}
                    {revision.comentario && <p className="whitespace-pre-wrap text-slate-700">{revision.comentario}</p>}
                  </li>
                ))}
              </ul>
            </section>
          )}

          {datos.etapaEnRevision && (
            <DecisionSolicitud expediente={datos} etapa={datos.etapaEnRevision} alDecidir={registrarDecision}
              alRecargar={() => void expediente.refetch()} />
          )}
        </>
      )}
    </section>
  )
}

const RESULTADOS = {
  SOLICITUD: { APROBADO: 'Solicitud aprobada', OBSERVADO: 'Solicitud observada' },
  EVIDENCIAS: { APROBADO: 'Evidencias aprobadas', OBSERVADO: 'Evidencias observadas' },
} as const

function resultado(revision: RevisionRegistrada) {
  return RESULTADOS[revision.etapa][revision.decision]
}

interface ListaDocumentosProps {
  id: string
  titulo: string
  requisitos: Requisito[]
  descargando: boolean
  alDescargar: (documento: DocumentoSubido) => void
}

function ListaDocumentos({ id, titulo, requisitos, descargando, alDescargar }: ListaDocumentosProps) {
  return (
    <section aria-labelledby={id} className="space-y-2 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id={id} className="font-semibold">{titulo}</h3>
      <ul className="divide-y divide-slate-200">
        {requisitos.map((requisito) => (
          <li key={requisito.tipo} className="flex flex-wrap items-start justify-between gap-3 py-3">
            <div className="space-y-1">
              <p className="text-sm font-medium">{requisito.nombre}</p>
              <DatosDocumento documento={requisito.documento} />
            </div>
            {requisito.documento && (
              <button type="button" className={boton} disabled={descargando}
                onClick={() => alDescargar(requisito.documento!)}>
                Descargar
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
