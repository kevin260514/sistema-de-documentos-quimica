import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  NIVEL_MAXIMO, claveCarreras, claveFicha, guardarFicha, listarCarreras, mensajeDeError, obtenerFicha,
} from './academico'
import { boton, botonPrincipal, campo } from '../../components/estilos'

const niveles = Array.from({ length: NIVEL_MAXIMO }, (_, indice) => indice + 1)

/** Carrera y nivel de una cuenta de estudiante. Sin ficha, el estudiante no puede crear un borrador. */
export function FichaEstudianteAdmin({ usuarioId }: { usuarioId: string }) {
  const queryClient = useQueryClient()
  const [editando, setEditando] = useState(false)
  const ficha = useQuery({ queryKey: claveFicha(usuarioId), queryFn: ({ signal }) => obtenerFicha(usuarioId, signal) })
  const carreras = useQuery({
    queryKey: claveCarreras,
    queryFn: ({ signal }) => listarCarreras(signal),
    enabled: editando,
  })
  const guardado = useMutation({
    mutationFn: ({ carreraId, nivel }: { carreraId: string; nivel: number }) =>
      guardarFicha(usuarioId, carreraId, nivel),
    onSuccess: (respuesta) => {
      queryClient.setQueryData(claveFicha(usuarioId), respuesta)
      setEditando(false)
    },
  })

  function guardar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const datos = new FormData(event.currentTarget)
    guardado.mutate({ carreraId: String(datos.get('carreraId')), nivel: Number(datos.get('nivel')) })
  }

  const actual = ficha.data?.ficha
  return (
    <section aria-labelledby="titulo-ficha" className="space-y-2 rounded-md border border-slate-200 p-3">
      <h4 id="titulo-ficha" className="font-medium">Ficha de estudiante</h4>
      {ficha.isPending && <p role="status" className="text-sm">Cargando ficha…</p>}
      {ficha.isError && <p role="alert" className="text-sm">No pudimos cargar la ficha.</p>}
      {ficha.data && !editando && (
        <>
          <p className="text-sm">
            {actual
              ? <>{actual.carrera}, nivel {actual.nivel}</>
              : <span className="text-amber-700">Sin ficha: este estudiante aún no puede crear trámites.</span>}
          </p>
          <button type="button" className={boton} onClick={() => setEditando(true)}>
            {actual ? 'Cambiar ficha' : 'Asignar ficha'}
          </button>
        </>
      )}
      {editando && (
        <form onSubmit={guardar} className="grid gap-2 sm:grid-cols-3 sm:items-end">
          <label className="block text-sm sm:col-span-2">
            Carrera
            <select className={campo} name="carreraId" required defaultValue={actual?.carreraId ?? ''}
              disabled={!carreras.data}>
              <option value="" disabled>{carreras.isPending ? 'Cargando…' : 'Elige una carrera'}</option>
              {carreras.data?.map((carrera) => <option key={carrera.id} value={carrera.id}>{carrera.nombre}</option>)}
            </select>
          </label>
          <label className="block text-sm">
            Nivel
            <select className={campo} name="nivel" required defaultValue={actual?.nivel ?? ''}>
              <option value="" disabled>Nivel</option>
              {niveles.map((nivel) => <option key={nivel} value={nivel}>{nivel}</option>)}
            </select>
          </label>
          {carreras.data?.length === 0 && (
            <p className="text-sm text-amber-700 sm:col-span-3">Primero crea una carrera en la sección Carreras.</p>
          )}
          {guardado.isError && (
            <p role="alert" className="text-sm text-red-700 sm:col-span-3">
              {mensajeDeError(guardado.error, 'No pudimos guardar la ficha.')}
            </p>
          )}
          <div className="flex gap-2 sm:col-span-3">
            <button type="submit" className={botonPrincipal} disabled={guardado.isPending}>Guardar ficha</button>
            <button type="button" className={boton} disabled={guardado.isPending} onClick={() => setEditando(false)}>
              Cancelar
            </button>
          </div>
        </form>
      )}
    </section>
  )
}
