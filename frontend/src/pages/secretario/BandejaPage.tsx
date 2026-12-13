import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { boton } from '../../components/estilos'
import { formatoFechaHora } from '../../components/formato'
import { nombreEtapa } from '../estudiante/tramite'
import { claveBandeja, listarPendientes } from './solicitudes'

/** Solicitudes y evidencias enviadas que esperan decisión, el envío más antiguo primero (SPEC-012, SPEC-015). */
export function BandejaPage() {
  const [pagina, setPagina] = useState(0)
  const bandeja = useQuery({
    queryKey: claveBandeja(pagina),
    queryFn: ({ signal }) => listarPendientes(pagina, signal),
    placeholderData: keepPreviousData,
  })

  return (
    <section className="space-y-4">
      <header>
        <h2 className="text-xl font-semibold">Bandeja de revisión</h2>
        <p className="text-sm text-slate-600">
          Solicitudes y evidencias enviadas por los estudiantes, el envío más antiguo primero.
        </p>
      </header>
      {bandeja.isPending && <p role="status">Cargando solicitudes…</p>}
      {bandeja.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar la bandeja.</p>
          <button className={boton} onClick={() => void bandeja.refetch()}>Reintentar</button>
        </div>
      )}
      {bandeja.data && bandeja.data.solicitudes.length === 0 && (
        <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm">No hay nada pendiente de revisión.</p>
      )}
      {bandeja.data && bandeja.data.solicitudes.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-slate-600">
              <tr>
                <th scope="col" className="px-4 py-2 font-medium">Estudiante</th>
                <th scope="col" className="px-4 py-2 font-medium">Etapa</th>
                <th scope="col" className="px-4 py-2 font-medium">Carrera</th>
                <th scope="col" className="px-4 py-2 font-medium">Entidad</th>
                <th scope="col" className="px-4 py-2 font-medium">Enviada</th>
                <th scope="col" className="px-4 py-2"><span className="sr-only">Acción</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {bandeja.data.solicitudes.map((solicitud) => (
                <tr key={solicitud.id}>
                  <td className="px-4 py-2">
                    <span className="font-medium">{solicitud.estudiante}</span>
                    <span className="block text-slate-600">{solicitud.cedula}</span>
                  </td>
                  <td className="px-4 py-2">{nombreEtapa(solicitud.etapa)}</td>
                  <td className="px-4 py-2">{solicitud.carrera}</td>
                  <td className="px-4 py-2">{solicitud.entidad ?? '—'}</td>
                  <td className="px-4 py-2">{formatoFechaHora(solicitud.enviadaEn)}</td>
                  <td className="px-4 py-2 text-right">
                    <Link to={`/secretario/solicitudes/${solicitud.id}`} className="underline">Revisar</Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {bandeja.data && (pagina > 0 || bandeja.data.haySiguiente) && (
        <nav aria-label="Páginas de la bandeja" className="flex gap-2">
          <button className={boton} disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</button>
          <button className={boton} disabled={!bandeja.data.haySiguiente} onClick={() => setPagina(pagina + 1)}>
            Siguiente
          </button>
        </nav>
      )}
    </section>
  )
}
