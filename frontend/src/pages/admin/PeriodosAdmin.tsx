import { type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { formatoFecha } from '../../components/formato'
import {
  cambiarPeriodoActivo, clavePeriodos, crearPeriodo, listarPeriodos, mensajeDeError, type PeriodoAcademico,
} from './academico'
import { boton, botonPrincipal, campo } from '../../components/estilos'

/** Períodos académicos: crear y elegir el activo, que es en el que se crean los borradores (SPEC-013). */
export function PeriodosAdmin() {
  const queryClient = useQueryClient()
  const periodos = useQuery({ queryKey: clavePeriodos, queryFn: ({ signal }) => listarPeriodos(signal) })
  const creacion = useMutation({
    mutationFn: crearPeriodo,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: clavePeriodos }),
  })
  const activacion = useMutation({
    mutationFn: ({ id, activo }: { id: string; activo: boolean }) => cambiarPeriodoActivo(id, activo),
    onSuccess: (lista) => queryClient.setQueryData(clavePeriodos, lista),
  })

  function crear(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const formulario = event.currentTarget
    const datos = new FormData(formulario)
    creacion.mutate({
      nombre: String(datos.get('nombre') ?? '').trim(),
      fechaInicio: String(datos.get('fechaInicio')),
      fechaFin: String(datos.get('fechaFin')),
    }, { onSuccess: () => formulario.reset() })
  }

  function cambiar(periodo: PeriodoAcademico) {
    const aviso = periodo.activo
      ? `¿Desactivar ${periodo.nombre}? Los estudiantes no podrán crear borradores hasta que actives otro período.`
      : `¿Activar ${periodo.nombre}? El período activo actual se desactivará.`
    if (window.confirm(aviso)) activacion.mutate({ id: periodo.id, activo: !periodo.activo })
  }

  return (
    <section aria-labelledby="titulo-periodos" className="space-y-4">
      <header>
        <h2 id="titulo-periodos" className="text-xl font-semibold">Períodos académicos</h2>
        <p className="text-sm text-slate-600">Solo puede haber un período activo: en él se crean los borradores nuevos.</p>
      </header>
      <form onSubmit={crear} className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 sm:grid-cols-4 sm:items-end">
        <label className="block text-sm sm:col-span-2">
          Nombre
          <input className={campo} name="nombre" required maxLength={60} placeholder="2027 - Semestre 1" />
        </label>
        <label className="block text-sm">
          Inicio
          <input className={campo} name="fechaInicio" type="date" required />
        </label>
        <label className="block text-sm">
          Fin
          <input className={campo} name="fechaFin" type="date" required />
        </label>
        <div className="sm:col-span-4">
          <button type="submit" className={botonPrincipal} disabled={creacion.isPending}>
            {creacion.isPending ? 'Creando…' : 'Crear período'}
          </button>
        </div>
        {creacion.isError && (
          <p role="alert" className="text-sm text-red-700 sm:col-span-4">
            {mensajeDeError(creacion.error, 'No pudimos crear el período.')}
          </p>
        )}
      </form>
      {activacion.isError && (
        <p role="alert" className="text-sm text-red-700">
          {mensajeDeError(activacion.error, 'No pudimos cambiar el período activo.')}
        </p>
      )}
      {periodos.isPending && <p role="status">Cargando períodos…</p>}
      {periodos.isError && <p role="alert">No pudimos cargar los períodos.</p>}
      {periodos.data?.length === 0 && <p className="text-sm text-slate-600">Aún no hay períodos.</p>}
      {periodos.data && periodos.data.length > 0 && (
        <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {periodos.data.map((periodo) => (
            <li key={periodo.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-2 text-sm">
              <span>
                <span className="font-medium">{periodo.nombre}</span>{' '}
                <span className="text-slate-600">
                  {formatoFecha(periodo.fechaInicio)} – {formatoFecha(periodo.fechaFin)}
                </span>
                {periodo.activo && <span className="ml-2 font-semibold text-green-700">Activo</span>}
              </span>
              <button type="button" className={boton} disabled={activacion.isPending} onClick={() => cambiar(periodo)}>
                {periodo.activo ? 'Desactivar' : 'Activar'}
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
