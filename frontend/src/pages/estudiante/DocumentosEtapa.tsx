import { useState, type ChangeEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import type { Etapa } from '../../types'
import { DatosDocumento } from '../../components/DatosDocumento'
import { boton } from '../../components/estilos'
import {
  MAXIMO_MB, claveDocumentos, descargarDocumento, obtenerRequisitos, subirDocumento, validarArchivo,
  type Requisito,
} from './documentos'
import { claveTramite } from './tramite'


const TITULOS: Record<Etapa, string> = {
  SOLICITUD: 'Documentos de la solicitud',
  EVIDENCIAS: 'Evidencias de la pasantía',
}

interface Props {
  tramite: string
  etapa: Etapa
  editable: boolean
}

/** Documentos de una etapa del trámite; se pueden subir solo si es la etapa editable. */
export function DocumentosEtapa({ tramite, etapa, editable }: Props) {
  const requisitos = useQuery({
    queryKey: claveDocumentos(tramite, etapa),
    queryFn: ({ signal }) => obtenerRequisitos(tramite, etapa, signal),
  })
  const titulo = `titulo-documentos-${etapa.toLowerCase()}`

  return (
    <section aria-labelledby={titulo} className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <div>
        <h3 id={titulo} className="font-semibold">{TITULOS[etapa]}</h3>
        {editable && (
          <p className="text-sm text-slate-600">
            Sube cada documento en PDF de hasta {MAXIMO_MB} MB. Si lo subes de nuevo, se guarda como una versión nueva.
          </p>
        )}
      </div>
      {requisitos.isPending && <p role="status">Cargando documentos…</p>}
      {requisitos.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar los documentos.</p>
          <button className={boton} onClick={() => void requisitos.refetch()}>Reintentar</button>
        </div>
      )}
      {requisitos.data && (
        <ul className="divide-y divide-slate-200">
          {requisitos.data.map((requisito) => (
            <FilaRequisito key={requisito.tipo} tramite={tramite} etapa={etapa} requisito={requisito}
              editable={editable} />
          ))}
        </ul>
      )}
    </section>
  )
}

function FilaRequisito({ tramite, etapa, requisito, editable }: Props & { requisito: Requisito }) {
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  const subida = useMutation({
    mutationFn: (archivo: File) => subirDocumento(tramite, requisito.tipo, archivo),
    // El detalle también cambia: los documentos obligatorios cuentan para poder enviar.
    onSuccess: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: claveDocumentos(tramite, etapa) }),
      queryClient.invalidateQueries({ queryKey: claveTramite(tramite) }),
    ]),
    onError: (e) => setError(e instanceof ApiError && e.status !== 500 ? e.message : 'No pudimos subir el documento.'),
  })
  const descarga = useMutation({
    mutationFn: () => descargarDocumento(tramite, requisito.documento!),
    onError: () => setError('No pudimos descargar el documento.'),
  })

  function elegirArchivo(event: ChangeEvent<HTMLInputElement>) {
    const archivo = event.target.files?.[0]
    event.target.value = ''
    if (!archivo) return
    const invalido = validarArchivo(archivo)
    setError(invalido)
    if (!invalido) subida.mutate(archivo)
  }

  const documento = requisito.documento
  return (
    <li className="flex flex-wrap items-start justify-between gap-3 py-3">
      <div className="space-y-1">
        <p className="text-sm font-medium">
          {requisito.nombre}{' '}
          <span className="font-normal text-slate-600">{requisito.obligatorio ? '(obligatorio)' : '(opcional)'}</span>
        </p>
        <DatosDocumento documento={documento} />
        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
      </div>
      <div className="flex gap-2">
        {documento && (
          <button type="button" className={boton} disabled={descarga.isPending} onClick={() => descarga.mutate()}>
            Descargar
          </button>
        )}
        {editable && (
          <label className={`${boton} cursor-pointer ${subida.isPending ? 'pointer-events-none opacity-50' : ''}`}>
            {subida.isPending ? 'Subiendo…' : documento ? 'Reemplazar' : 'Subir PDF'}
            <input type="file" accept="application/pdf,.pdf" className="sr-only" disabled={subida.isPending}
              aria-label={`Subir ${requisito.nombre}`} onChange={elegirArchivo} />
          </label>
        )}
      </div>
    </li>
  )
}
