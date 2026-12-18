import { useCallback } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router-dom'
import { BuscadorRapido } from '../../components/BuscadorRapido'
import { FiltrosRapidos, type OpcionFiltro } from '../../components/FiltrosRapidos'
import { Paginacion } from '../../components/Paginacion'
import { boton, botonPrincipal } from '../../components/estilos'
import { diasDeEspera, formatoFechaHora, formatoSemestre } from '../../components/formato'
import { NavegacionSecretaria } from './NavegacionSecretaria'
import { NOMBRE_TAREA, claveBandeja, listarPendientes, type FiltroBandeja, type Tarea } from './solicitudes'

const TAREAS = Object.keys(NOMBRE_TAREA) as Tarea[]

/** Lo que conviene atender primero: a partir de estos días la espera se resalta. */
const ESPERA_LARGA_DIAS = 5

/** Qué hace Secretaría al abrir el trámite, dicho en el botón de cada fila. */
const ACCION: Record<Tarea, string> = {
  REVISAR_SOLICITUD: 'Revisar',
  REVISAR_EVIDENCIAS: 'Revisar',
  GENERAR_AVAL: 'Generar aval',
}

const TONO_TAREA: Record<Tarea, string> = {
  REVISAR_SOLICITUD: 'bg-sky-50 text-uce-azul-oscuro ring-uce-azul/25',
  REVISAR_EVIDENCIAS: 'bg-uce-violeta-claro text-uce-noche ring-uce-violeta/30',
  GENERAR_AVAL: 'bg-green-50 text-green-700 ring-green-300',
}

/**
 * Trámites que esperan una acción de Secretaría, el que espera desde hace más tiempo primero (SPEC-012, 015, 016),
 * con búsqueda y filtro por tarea (SPEC-022). El filtro vive en la URL para conservarlo al volver del expediente.
 */
export function BandejaPage() {
  const [parametros, setParametros] = useSearchParams()
  const filtro = leerFiltro(parametros)
  const pagina = Math.max(0, Number(parametros.get('pagina')) || 0)
  const bandeja = useQuery({
    queryKey: claveBandeja(filtro, pagina),
    queryFn: ({ signal }) => listarPendientes(filtro, pagina, signal),
    placeholderData: keepPreviousData,
  })

  const aplicar = useCallback((cambios: Partial<FiltroBandeja>, paginaNueva = 0) => {
    setParametros((actuales) => {
      const siguientes = new URLSearchParams(actuales)
      for (const [clave, valor] of Object.entries(cambios)) {
        if (valor) siguientes.set(clave, valor)
        else siguientes.delete(clave)
      }
      if (paginaNueva > 0) siguientes.set('pagina', String(paginaNueva))
      else siguientes.delete('pagina')
      return siguientes
    })
  }, [setParametros])
  const buscar = useCallback((texto: string) => aplicar({ texto }), [aplicar])

  const totales = bandeja.data?.totales
  const opciones: OpcionFiltro<Tarea | ''>[] = [
    { valor: '', etiqueta: 'Todas', cantidad: totales && TAREAS.reduce((suma, tarea) => suma + totales[tarea], 0) },
    ...TAREAS.map((tarea) => ({ valor: tarea, etiqueta: NOMBRE_TAREA[tarea], cantidad: totales?.[tarea] })),
  ]
  const filtrando = filtro.texto !== '' || filtro.tarea !== ''

  return (
    <section className="space-y-5">
      <NavegacionSecretaria />
      <header className="space-y-1">
        <h2 className="text-2xl font-semibold text-uce-noche">Bandeja de revisión</h2>
        <p className="text-sm text-slate-600">
          Lo que espera una acción tuya. Lo que lleva más tiempo esperando aparece primero.
        </p>
      </header>
      <div className="tarjeta-superficie space-y-4 rounded-xl border p-4">
        <BuscadorRapido etiqueta="Buscar en la bandeja" ayuda="Busca por cédula, nombre del estudiante o entidad"
          valor={filtro.texto} alBuscar={buscar} />
        <FiltrosRapidos etiqueta="Filtrar por tarea" opciones={opciones} activo={filtro.tarea}
          alCambiar={(tarea) => aplicar({ tarea })} />
      </div>
      {bandeja.isPending && <p role="status">Cargando la bandeja…</p>}
      {bandeja.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar la bandeja.</p>
          <button className={boton} onClick={() => void bandeja.refetch()}>Reintentar</button>
        </div>
      )}
      {bandeja.data && bandeja.data.solicitudes.length === 0 && (
        <p className="rounded-xl border border-dashed border-slate-300 bg-white p-6 text-center text-slate-700">
          {filtrando ? 'No hay pendientes que coincidan con la búsqueda.' : 'Estás al día: no hay trámites pendientes.'}
        </p>
      )}
      {bandeja.data && bandeja.data.solicitudes.length > 0 && (
        <div className="tarjeta-superficie overflow-x-auto rounded-xl border">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-slate-700">
              <tr>
                <th scope="col" className="px-4 py-3 font-semibold">Estudiante</th>
                <th scope="col" className="px-4 py-3 font-semibold">Tarea</th>
                <th scope="col" className="px-4 py-3 font-semibold">Entidad</th>
                <th scope="col" className="px-4 py-3 font-semibold">Esperando</th>
                <th scope="col" className="px-4 py-3"><span className="sr-only">Acción</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {bandeja.data.solicitudes.map((solicitud) => {
                const espera = diasDeEspera(solicitud.desde)
                return (
                  <tr key={solicitud.id}>
                    <td className="px-4 py-3">
                      <span className="font-semibold text-slate-900">{solicitud.estudiante}</span>
                      <span className="block text-slate-600">
                        {solicitud.cedula} · {solicitud.carrera} · {formatoSemestre(solicitud.semestre)}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <span className={`inline-block rounded-full px-2.5 py-1 text-xs font-semibold whitespace-nowrap ring-1 ${TONO_TAREA[solicitud.tarea]}`}>
                        {NOMBRE_TAREA[solicitud.tarea]}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-slate-800">{solicitud.entidad ?? '—'}</td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      <span className={espera.dias >= ESPERA_LARGA_DIAS ? 'font-semibold text-amber-700' : 'text-slate-800'}>
                        {espera.texto}
                      </span>
                      <span className="block text-xs text-slate-500">{formatoFechaHora(solicitud.desde)}</span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link to={`/secretario/solicitudes/${solicitud.id}`} className={`${botonPrincipal} no-underline`}>
                        {ACCION[solicitud.tarea]}
                      </Link>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
      {bandeja.data && (
        <Paginacion etiqueta="Páginas de la bandeja" pagina={pagina} haySiguiente={bandeja.data.haySiguiente}
          alCambiar={(nueva) => aplicar({}, nueva)} />
      )}
    </section>
  )
}

function leerFiltro(parametros: URLSearchParams): FiltroBandeja {
  const tarea = parametros.get('tarea') ?? ''
  return {
    tarea: TAREAS.includes(tarea as Tarea) ? tarea as Tarea : '',
    texto: parametros.get('texto') ?? '',
  }
}
