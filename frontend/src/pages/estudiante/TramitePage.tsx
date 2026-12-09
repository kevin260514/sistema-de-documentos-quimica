import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../../api/client'
import { DocumentosSolicitud } from './DocumentosSolicitud'
import { EnvioSolicitud } from './EnvioSolicitud'
import { FormularioBorrador } from './FormularioBorrador'
import { claveTramite, nombreEstado, obtenerTramite, type DetalleTramite } from './tramite'

const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'
const fecha = new Intl.DateTimeFormat('es-EC', { dateStyle: 'medium', timeZone: 'UTC' })
const fechaHora = new Intl.DateTimeFormat('es-EC', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Guayaquil',
})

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
          {guardado && <p role="status" className="text-sm text-green-700">Borrador guardado.</p>}
          {tramite.data.editable
            ? (
              <FormularioBorrador key={tramite.data.version} tramite={tramite.data} alGuardar={actualizar}
                alEditar={() => setGuardado(false)} alRecargar={() => void tramite.refetch()} />
            )
            : <Resumen tramite={tramite.data} />}
          <DocumentosSolicitud tramite={tramite.data.id} editable={tramite.data.editable} />
          {tramite.data.editable && (
            <EnvioSolicitud tramite={tramite.data} alEnviar={actualizar} alRecargar={() => void tramite.refetch()} />
          )}
        </>
      )}
    </section>
  )
}

function Resumen({ tramite }: { tramite: DetalleTramite }) {
  const filas: [string, string | number | null][] = [
    ['RUC', tramite.entidad?.ruc ?? null],
    ['Tutor empresarial', tramite.tutorEmpresarial],
    ['Tutor académico', tramite.tutorAcademico],
    ['Fecha de inicio', tramite.fechaInicio && fecha.format(new Date(tramite.fechaInicio))],
    ['Fecha de fin', tramite.fechaFin && fecha.format(new Date(tramite.fechaFin))],
    ['Horas', tramite.horas],
    ['Enviada a Secretaría', tramite.enviadaEn && fechaHora.format(new Date(tramite.enviadaEn))],
  ]
  return (
    <dl className="grid gap-x-6 gap-y-2 rounded-lg border border-slate-200 bg-white p-4 text-sm sm:grid-cols-2">
      {filas.map(([etiqueta, valor]) => (
        <div key={etiqueta}>
          <dt className="text-slate-600">{etiqueta}</dt>
          <dd className="font-medium">{valor ?? '—'}</dd>
        </div>
      ))}
    </dl>
  )
}
