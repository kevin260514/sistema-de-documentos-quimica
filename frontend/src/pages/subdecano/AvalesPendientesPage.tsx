import { useCallback } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router-dom'
import { BuscadorRapido } from '../../components/BuscadorRapido'
import { FiltrosRapidos, type OpcionFiltro } from '../../components/FiltrosRapidos'
import { Paginacion } from '../../components/Paginacion'
import { boton, botonPrincipal } from '../../components/estilos'
import { diasDeEspera, formatoFechaHora, formatoSemestre } from '../../components/formato'
import { NOMBRE_ESTADO_AVAL, type EstadoAval } from '../expediente/expediente'
import { claveBandejaAvales, listarAvales, type FiltroAvales } from './avales'

const ESTADOS = Object.keys(NOMBRE_ESTADO_AVAL) as EstadoAval[]

/** En la URL "todos" quita el filtro; sin parámetro se ven los pendientes, que es lo que el Subdecanato atiende. */
const TODOS = 'TODOS'

const PLURAL: Record<EstadoAval, string> = {
  PENDIENTE_FIRMA: 'Pendientes de firma',
  FIRMADO: 'Firmados',
  RECHAZADO: 'Rechazados',
  ANULADO: 'Anulados',
}

const TONO: Record<EstadoAval, string> = {
  PENDIENTE_FIRMA: 'bg-amber-50 text-amber-700 ring-amber-300',
  FIRMADO: 'bg-green-50 text-green-700 ring-green-300',
  RECHAZADO: 'bg-red-600/5 text-red-700 ring-red-600/30',
  ANULADO: 'bg-slate-100 text-slate-600 ring-slate-300',
}

/**
 * Avales del Subdecanato (SPEC-016, SPEC-022): de entrada los que esperan su firma, el más antiguo primero; con un
 * clic, los firmados, rechazados o anulados. Se buscan por cédula, estudiante, entidad o número.
 */
export function AvalesPendientesPage() {
  const [parametros, setParametros] = useSearchParams()
  const filtro = leerFiltro(parametros)
  const pagina = Math.max(0, Number(parametros.get('pagina')) || 0)
  const bandeja = useQuery({
    queryKey: claveBandejaAvales(filtro, pagina),
    queryFn: ({ signal }) => listarAvales(filtro, pagina, signal),
    placeholderData: keepPreviousData,
  })

  const aplicar = useCallback((cambios: { estado?: string; texto?: string }, paginaNueva = 0) => {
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
  const opciones: OpcionFiltro<EstadoAval | typeof TODOS>[] = [
    ...ESTADOS.map((estado) => ({ valor: estado, etiqueta: PLURAL[estado], cantidad: totales?.[estado] })),
    { valor: TODOS, etiqueta: 'Todos', cantidad: totales && ESTADOS.reduce((suma, estado) => suma + totales[estado], 0) },
  ]

  return (
    <section className="space-y-5">
      <header className="space-y-1">
        <h2 className="text-2xl font-semibold text-uce-noche">Avales</h2>
        <p className="text-sm text-slate-600">
          Para firmar: abre el aval, descárgalo, fírmalo a mano y sube el escaneo en PDF.
        </p>
      </header>
      <div className="tarjeta-superficie space-y-4 rounded-xl border p-4">
        <BuscadorRapido etiqueta="Buscar avales" ayuda="Busca por cédula, estudiante, entidad o número de aval"
          valor={filtro.texto} alBuscar={buscar} />
        <FiltrosRapidos etiqueta="Filtrar por estado" opciones={opciones} activo={filtro.estado || TODOS}
          alCambiar={(estado) => aplicar({ estado: estado === 'PENDIENTE_FIRMA' ? '' : estado })} />
      </div>
      {bandeja.isPending && <p role="status">Cargando avales…</p>}
      {bandeja.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar los avales.</p>
          <button className={boton} onClick={() => void bandeja.refetch()}>Reintentar</button>
        </div>
      )}
      {bandeja.data && bandeja.data.avales.length === 0 && (
        <p className="rounded-xl border border-dashed border-slate-300 bg-white p-6 text-center text-slate-700">
          {filtro.texto
            ? 'No hay avales que coincidan con la búsqueda.'
            : filtro.estado === 'PENDIENTE_FIRMA' ? 'Estás al día: no hay avales por firmar.' : 'No hay avales en este grupo.'}
        </p>
      )}
      {bandeja.data && bandeja.data.avales.length > 0 && (
        <div className="tarjeta-superficie overflow-x-auto rounded-xl border">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-slate-700">
              <tr>
                <th scope="col" className="px-4 py-3 font-semibold">Aval</th>
                <th scope="col" className="px-4 py-3 font-semibold">Estudiante</th>
                <th scope="col" className="px-4 py-3 font-semibold">Entidad</th>
                <th scope="col" className="px-4 py-3 font-semibold">Estado</th>
                <th scope="col" className="px-4 py-3"><span className="sr-only">Acción</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {bandeja.data.avales.map((aval) => {
                const pendiente = aval.estado === 'PENDIENTE_FIRMA'
                return (
                  <tr key={aval.id}>
                    <td className="px-4 py-3 font-semibold whitespace-nowrap text-slate-900">{aval.numero}</td>
                    <td className="px-4 py-3">
                      <span className="font-semibold text-slate-900">{aval.estudiante}</span>
                      <span className="block text-slate-600">
                        {aval.cedula} · {aval.carrera} · {formatoSemestre(aval.semestre)}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-slate-800">{aval.entidad}</td>
                    <td className="px-4 py-3">
                      <span className={`inline-block rounded-full px-2.5 py-1 text-xs font-semibold whitespace-nowrap ring-1 ${TONO[aval.estado]}`}>
                        {NOMBRE_ESTADO_AVAL[aval.estado]}
                      </span>
                      <span className="mt-1 block text-xs whitespace-nowrap text-slate-500">
                        {pendiente
                          ? `Generado ${diasDeEspera(aval.generadoEn).texto}`
                          : formatoFechaHora(aval.resueltoEn ?? aval.generadoEn)}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link to={`/subdecano/tramites/${aval.tramite}`}
                        className={`${pendiente ? botonPrincipal : boton} no-underline`}>
                        {pendiente ? 'Firmar' : 'Ver'}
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
        <Paginacion etiqueta="Páginas de avales" pagina={pagina} haySiguiente={bandeja.data.haySiguiente}
          alCambiar={(nueva) => aplicar({}, nueva)} />
      )}
    </section>
  )
}

function leerFiltro(parametros: URLSearchParams): FiltroAvales {
  const estado = parametros.get('estado')
  return {
    estado: estado === TODOS ? '' : ESTADOS.includes(estado as EstadoAval) ? estado as EstadoAval : 'PENDIENTE_FIRMA',
    texto: parametros.get('texto') ?? '',
  }
}
