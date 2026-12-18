import { useMutation } from '@tanstack/react-query'
import { AlertasRevision } from '../../components/AlertasRevision'
import { AvisoCancelacion } from '../../components/AvisoCancelacion'
import { AvisoPlazo } from '../../components/AvisoPlazo'
import { DatosDocumento } from '../../components/DatosDocumento'
import { EstadoTramite } from '../../components/EstadoTramite'
import { ResumenTramite } from '../../components/ResumenTramite'
import { RutaTramite } from '../../components/RutaTramite'
import { boton } from '../../components/estilos'
import { formatoFechaHora, formatoSemestre } from '../../components/formato'
import type { DocumentoSubido, Requisito } from '../estudiante/documentos'
import { BASE_SUBDECANO } from '../subdecano/avales'
import {
  NOMBRE_ESTADO_AVAL, descargarAval, descargarDocumento, type AvalEmitido, type Expediente, type RevisionRegistrada,
} from './expediente'

interface Props {
  base: string
  expediente: Expediente
}

/** El expediente en solo lectura, con sus descargas; Secretaría y el Subdecanato añaden sus acciones debajo. */
export function VistaExpediente({ base, expediente }: Props) {
  const id = expediente.tramite.id
  const documento = useMutation({ mutationFn: (archivo: DocumentoSubido) => descargarDocumento(base, id, archivo) })
  const aval = useMutation({ mutationFn: (emitido: AvalEmitido) => descargarAval(base, id, emitido) })
  const { estudiante, tramite } = expediente

  return (
    <>
      <header className="space-y-1">
        <h2 className="text-xl font-semibold">{estudiante.nombres} {estudiante.apellidos}</h2>
        <p className="text-sm text-slate-600">
          {estudiante.cedula} · {estudiante.carrera}, {formatoSemestre(estudiante.nivel)} · {estudiante.correo}
        </p>
        <p className="text-sm text-slate-600">
          {tramite.periodo} <EstadoTramite estado={tramite.estado} />
        </p>
      </header>
      <RutaTramite estado={tramite.estado} lector={base === BASE_SUBDECANO ? 'SUBDECANATO' : 'SECRETARIA'} />
      {tramite.cancelacion && <AvisoCancelacion cancelacion={tramite.cancelacion} />}
      <AvisoPlazo estado={tramite.estado} plazo={tramite.plazoCorreccion} lector="secretaria" />
      <AlertasRevision alertas={expediente.alertas} />
      <ResumenTramite tramite={tramite} />
      {(documento.isError || aval.isError) && (
        <p role="alert" className="text-sm text-red-700">No pudimos descargar el archivo.</p>
      )}
      <ListaDocumentos id="titulo-documentos" titulo="Documentos de la solicitud" requisitos={expediente.documentos}
        descargando={documento.isPending} alDescargar={documento.mutate} />
      {expediente.evidencias.length > 0 && (
        <ListaDocumentos id="titulo-evidencias" titulo="Evidencias de la pasantía" requisitos={expediente.evidencias}
          descargando={documento.isPending} alDescargar={documento.mutate} />
      )}
      {expediente.avales.length > 0 && (
        <section aria-labelledby="titulo-avales" className="space-y-2 rounded-lg border border-slate-200 bg-white p-4">
          <h3 id="titulo-avales" className="font-semibold">Avales</h3>
          <ul className="divide-y divide-slate-200">
            {expediente.avales.map((emitido) => (
              <li key={emitido.id} className="flex flex-wrap items-start justify-between gap-3 py-3 text-sm">
                <div className="space-y-1">
                  <p className="font-medium">{emitido.numero} · {NOMBRE_ESTADO_AVAL[emitido.estado]}</p>
                  <p className="text-slate-600">
                    Generado {formatoFechaHora(emitido.generadoEn)}
                    {emitido.resueltoEn && ` · resuelto ${formatoFechaHora(emitido.resueltoEn)}`}
                  </p>
                  {emitido.motivo && <p className="whitespace-pre-wrap text-slate-700">Motivo: {emitido.motivo}</p>}
                </div>
                <button type="button" className={boton} disabled={aval.isPending} onClick={() => aval.mutate(emitido)}>
                  {emitido.estado === 'FIRMADO' ? 'Descargar firmado' : 'Descargar'}
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}
      {expediente.revisiones.length > 0 && (
        <section aria-labelledby="titulo-historial"
          className="space-y-2 rounded-lg border border-slate-200 bg-white p-4">
          <h3 id="titulo-historial" className="font-semibold">Historial de revisiones</h3>
          <ul className="space-y-2 text-sm">
            {expediente.revisiones.map((revision) => (
              <li key={`${revision.fecha}-${revision.etapa}-${revision.decision}`}>
                <span className="font-medium">{resultado(revision)}</span>
                {' '}por {revision.revisor} · {formatoFechaHora(revision.fecha)}
                {revision.comentario && <p className="whitespace-pre-wrap text-slate-700">{revision.comentario}</p>}
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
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
