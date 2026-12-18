import { useState, type FormEvent } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { EstadoTramite } from '../../components/EstadoTramite'
import { Paginacion } from '../../components/Paginacion'
import { formatoFechaHora } from '../../components/formato'
import { ESTADOS_PASANTIA, type EstadoPasantia } from '../../types'
import { nombreEstado } from '../estudiante/tramite'
import { NavegacionSecretaria } from './NavegacionSecretaria'
import { buscarTramites, listarPeriodos, parametrosDeFiltro, type FiltroTramites, type Volver } from './solicitudes'
import { boton, botonPrincipal, campo } from '../../components/estilos'

// Secretaría nunca ve borradores (SPEC-018).
const ESTADOS_VISIBLES = ESTADOS_PASANTIA.filter((estado) => estado !== 'BORRADOR')
const SIN_FILTRO: FiltroTramites = { texto: '', estado: '', periodo: '' }

/**
 * Todos los trámites enviados, en cualquier estado, el más reciente primero (SPEC-019). El filtro vive en la URL para
 * conservarlo al volver del expediente.
 */
export function TramitesPage() {
  const [parametros, setParametros] = useSearchParams()
  const location = useLocation()
  // El expediente vuelve aquí con el mismo filtro y la misma página.
  const aqui: Volver = { ruta: location.pathname + location.search, texto: 'Todos los trámites' }
  const filtro = leerFiltro(parametros)
  const pagina = Math.max(0, Number(parametros.get('pagina')) || 0)
  const tramites = useQuery({
    queryKey: ['tramites-secretaria', filtro, pagina],
    queryFn: ({ signal }) => buscarTramites(filtro, pagina, signal),
    placeholderData: keepPreviousData,
  })

  function aplicar(nuevo: FiltroTramites, paginaNueva = 0) {
    const siguientes = parametrosDeFiltro(nuevo)
    if (paginaNueva > 0) siguientes.set('pagina', String(paginaNueva))
    setParametros(siguientes)
  }

  return (
    <section className="space-y-4">
      <NavegacionSecretaria />
      <header>
        <h2 className="text-xl font-semibold">Todos los trámites</h2>
        <p className="text-sm text-slate-600">
          Trámites enviados en cualquier estado, el que cambió más recientemente primero.
        </p>
      </header>
      {/* La clave reinicia el formulario cuando la URL cambia por fuera de él (atrás, adelante). */}
      <FormularioBusqueda key={parametros.toString()} inicial={filtro} alBuscar={aplicar} />
      {tramites.isPending && <p role="status">Buscando trámites…</p>}
      {tramites.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar los trámites.</p>
          <button className={boton} onClick={() => void tramites.refetch()}>Reintentar</button>
        </div>
      )}
      {tramites.data && tramites.data.tramites.length === 0 && (
        <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm">
          No hay trámites que coincidan con la búsqueda.
        </p>
      )}
      {tramites.data && tramites.data.tramites.length > 0 && (
        <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-slate-600">
              <tr>
                <th scope="col" className="px-4 py-2 font-medium">Estudiante</th>
                <th scope="col" className="px-4 py-2 font-medium">Estado</th>
                <th scope="col" className="px-4 py-2 font-medium">Período</th>
                <th scope="col" className="px-4 py-2 font-medium">Entidad</th>
                <th scope="col" className="px-4 py-2 font-medium">Último cambio</th>
                <th scope="col" className="px-4 py-2"><span className="sr-only">Acción</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {tramites.data.tramites.map((tramite) => (
                <tr key={tramite.id}>
                  <td className="px-4 py-2">
                    <span className="font-medium">{tramite.estudiante}</span>
                    <span className="block text-slate-600">{tramite.cedula} · {tramite.carrera}</span>
                  </td>
                  <td className="px-4 py-2"><EstadoTramite estado={tramite.estado} /></td>
                  <td className="px-4 py-2">{tramite.periodo}</td>
                  <td className="px-4 py-2">{tramite.entidad ?? '—'}</td>
                  <td className="px-4 py-2">{formatoFechaHora(tramite.actualizadoEn)}</td>
                  <td className="px-4 py-2 text-right">
                    <Link to={`/secretario/solicitudes/${tramite.id}`} state={{ volver: aqui }} className="underline">
                      Abrir
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {tramites.data && (
        <Paginacion etiqueta="Páginas de trámites" pagina={pagina} haySiguiente={tramites.data.haySiguiente}
          alCambiar={(nueva) => aplicar(filtro, nueva)} />
      )}
    </section>
  )
}

interface PropsFormulario {
  inicial: FiltroTramites
  alBuscar: (filtro: FiltroTramites) => void
}

function FormularioBusqueda({ inicial, alBuscar }: PropsFormulario) {
  const [borrador, setBorrador] = useState(inicial)
  const periodos = useQuery({ queryKey: ['periodos-secretaria'], queryFn: ({ signal }) => listarPeriodos(signal) })

  function buscar(event: FormEvent) {
    event.preventDefault()
    alBuscar(borrador)
  }

  return (
    <form role="search" onSubmit={buscar}
      className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 sm:grid-cols-[2fr_1fr_1fr_auto]">
      <label className="block text-sm">
        Estudiante, cédula o entidad
        <input type="search" className={campo} maxLength={100} value={borrador.texto}
          onChange={(event) => setBorrador({ ...borrador, texto: event.target.value })} />
      </label>
      <label className="block text-sm">
        Estado
        <select className={campo} value={borrador.estado}
          onChange={(event) => setBorrador({ ...borrador, estado: event.target.value as EstadoPasantia | '' })}>
          <option value="">Todos</option>
          {ESTADOS_VISIBLES.map((estado) => <option key={estado} value={estado}>{nombreEstado(estado)}</option>)}
        </select>
      </label>
      <label className="block text-sm">
        Período
        <select className={campo} value={borrador.periodo} disabled={!periodos.data}
          onChange={(event) => setBorrador({ ...borrador, periodo: event.target.value })}>
          <option value="">Todos</option>
          {periodos.data?.map((periodo) => <option key={periodo.id} value={periodo.id}>{periodo.nombre}</option>)}
        </select>
      </label>
      <div className="flex items-end gap-2">
        <button type="submit" className={botonPrincipal}>Buscar</button>
        <button type="button" className={boton} onClick={() => alBuscar(SIN_FILTRO)}>Limpiar</button>
      </div>
    </form>
  )
}

function leerFiltro(parametros: URLSearchParams): FiltroTramites {
  const estado = parametros.get('estado') ?? ''
  return {
    texto: parametros.get('texto') ?? '',
    estado: (ESTADOS_VISIBLES as readonly string[]).includes(estado) ? estado as EstadoPasantia : '',
    periodo: parametros.get('periodo') ?? '',
  }
}
