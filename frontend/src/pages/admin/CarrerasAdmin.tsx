import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { claveCarreras, crearCarrera, listarCarreras, mensajeDeError, renombrarCarrera, type Carrera } from './academico'
import { boton, botonPrincipal, campo } from '../../components/estilos'

/** Carreras de la facultad: crear y renombrar (SPEC-013). */
export function CarrerasAdmin() {
  const queryClient = useQueryClient()
  const carreras = useQuery({ queryKey: claveCarreras, queryFn: ({ signal }) => listarCarreras(signal) })
  const creacion = useMutation({
    mutationFn: crearCarrera,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: claveCarreras }),
  })

  function crear(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const formulario = event.currentTarget
    const nombre = String(new FormData(formulario).get('nombre') ?? '').trim()
    if (nombre) creacion.mutate(nombre, { onSuccess: () => formulario.reset() })
  }

  return (
    <section aria-labelledby="titulo-carreras" className="space-y-4">
      <h2 id="titulo-carreras" className="text-xl font-semibold">Carreras</h2>
      <form onSubmit={crear} className="flex flex-wrap items-end gap-2 rounded-lg border border-slate-200 bg-white p-4">
        <label className="block min-w-64 flex-1 text-sm">
          Nueva carrera
          <input className={campo} name="nombre" required maxLength={150} disabled={creacion.isPending} />
        </label>
        <button type="submit" className={botonPrincipal} disabled={creacion.isPending}>
          {creacion.isPending ? 'Creando…' : 'Crear carrera'}
        </button>
        {creacion.isError && (
          <p role="alert" className="w-full text-sm text-red-700">
            {mensajeDeError(creacion.error, 'No pudimos crear la carrera.')}
          </p>
        )}
      </form>
      {carreras.isPending && <p role="status">Cargando carreras…</p>}
      {carreras.isError && <p role="alert">No pudimos cargar las carreras.</p>}
      {carreras.data?.length === 0 && <p className="text-sm text-slate-600">Aún no hay carreras.</p>}
      {carreras.data && carreras.data.length > 0 && (
        <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {carreras.data.map((carrera) => <FilaCarrera key={carrera.id} carrera={carrera} />)}
        </ul>
      )}
    </section>
  )
}

function FilaCarrera({ carrera }: { carrera: Carrera }) {
  const queryClient = useQueryClient()
  const [editando, setEditando] = useState(false)
  const renombrado = useMutation({
    mutationFn: (nombre: string) => renombrarCarrera(carrera.id, nombre),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: claveCarreras })
      setEditando(false)
    },
  })

  function guardar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nombre = String(new FormData(event.currentTarget).get('nombre') ?? '').trim()
    if (nombre) renombrado.mutate(nombre)
  }

  if (!editando) {
    return (
      <li className="flex items-center justify-between gap-3 px-4 py-2 text-sm">
        <span>{carrera.nombre}</span>
        <button type="button" className={boton} onClick={() => setEditando(true)}>Renombrar</button>
      </li>
    )
  }
  return (
    <li className="px-4 py-2">
      <form onSubmit={guardar} className="flex flex-wrap items-end gap-2">
        <label className="block min-w-64 flex-1 text-sm">
          Nombre de la carrera
          <input className={campo} name="nombre" defaultValue={carrera.nombre} required maxLength={150} autoFocus />
        </label>
        <button type="submit" className={botonPrincipal} disabled={renombrado.isPending}>Guardar</button>
        <button type="button" className={boton} disabled={renombrado.isPending} onClick={() => setEditando(false)}>
          Cancelar
        </button>
        {renombrado.isError && (
          <p role="alert" className="w-full text-sm text-red-700">
            {mensajeDeError(renombrado.error, 'No pudimos renombrar la carrera.')}
          </p>
        )}
      </form>
    </li>
  )
}
