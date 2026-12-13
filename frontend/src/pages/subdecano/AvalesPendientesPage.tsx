import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { boton } from '../../components/estilos'
import { formatoFechaHora } from '../../components/formato'
import { claveBandejaAvales, listarAvalesPendientes } from './avales'

/** Avales que esperan la firma del Subdecanato, el más antiguo primero (SPEC-016). */
export function AvalesPendientesPage() {
  const [pagina, setPagina] = useState(0)
  const bandeja = useQuery({
    queryKey: claveBandejaAvales(pagina),
    queryFn: ({ signal }) => listarAvalesPendientes(pagina, signal),
    placeholderData: keepPreviousData,
  })

  return (
    <section className="space-y-4">
      <header>
        <h2 className="text-xl font-semibold">Avales pendientes de firma</h2>
        <p className="text-sm text-slate-600">
          Descarga cada aval, fírmalo a mano y sube el escaneo en PDF. El más antiguo aparece primero.
        </p>
      </header>
      {bandeja.isPending && <p role="status">Cargando avales…</p>}
      {bandeja.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar los avales.</p>
          <button className={boton} onClick={() => void bandeja.refetch()}>Reintentar</button>
        </div>
      )}
      {bandeja.data && bandeja.data.avales.length === 0 && (
        <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm">No hay avales pendientes de firma.</p>
      )}
      {bandeja.data && bandeja.data.avales.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-slate-600">
              <tr>
                <th scope="col" className="px-4 py-2 font-medium">Aval</th>
                <th scope="col" className="px-4 py-2 font-medium">Estudiante</th>
                <th scope="col" className="px-4 py-2 font-medium">Carrera</th>
                <th scope="col" className="px-4 py-2 font-medium">Entidad</th>
                <th scope="col" className="px-4 py-2 font-medium">Generado</th>
                <th scope="col" className="px-4 py-2"><span className="sr-only">Acción</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {bandeja.data.avales.map((aval) => (
                <tr key={aval.numero}>
                  <td className="px-4 py-2 font-medium">{aval.numero}</td>
                  <td className="px-4 py-2">
                    {aval.estudiante}
                    <span className="block text-slate-600">{aval.cedula}</span>
                  </td>
                  <td className="px-4 py-2">{aval.carrera}</td>
                  <td className="px-4 py-2">{aval.entidad}</td>
                  <td className="px-4 py-2">{formatoFechaHora(aval.generadoEn)}</td>
                  <td className="px-4 py-2 text-right">
                    <Link to={`/subdecano/tramites/${aval.tramite}`} className="underline">Abrir</Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {bandeja.data && (pagina > 0 || bandeja.data.haySiguiente) && (
        <nav aria-label="Páginas de avales" className="flex gap-2">
          <button className={boton} disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</button>
          <button className={boton} disabled={!bandeja.data.haySiguiente} onClick={() => setPagina(pagina + 1)}>
            Siguiente
          </button>
        </nav>
      )}
    </section>
  )
}
