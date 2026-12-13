import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { boton } from '../../components/estilos'
import { formatoFechaHora } from '../../components/formato'
import {
  CLAVE_AVISOS, claveAvisos, listarAvisos, marcarLeido, marcarTodosLeidos, rutaDelAviso, type Aviso,
} from './notificaciones'

/** Avisos del usuario, el más reciente primero (SPEC-017). */
export function NotificacionesPage() {
  const [pagina, setPagina] = useState(0)
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const avisos = useQuery({
    queryKey: claveAvisos(pagina),
    queryFn: ({ signal }) => listarAvisos(pagina, signal),
    placeholderData: keepPreviousData,
  })
  const recargar = () => queryClient.invalidateQueries({ queryKey: [CLAVE_AVISOS] })
  const lectura = useMutation({ mutationFn: marcarLeido, onSuccess: recargar })
  const todos = useMutation({ mutationFn: marcarTodosLeidos, onSuccess: recargar })

  async function abrir(aviso: Aviso) {
    if (!aviso.leida) await lectura.mutateAsync(aviso.id)
    const ruta = rutaDelAviso(aviso)
    if (ruta) navigate(ruta)
  }

  return (
    <section className="space-y-4">
      <header className="flex flex-wrap items-end justify-between gap-2">
        <div>
          <h2 className="text-xl font-semibold">Avisos</h2>
          <p className="text-sm text-slate-600">
            Cambios en los trámites que te corresponden. También llegan por correo.
          </p>
        </div>
        {avisos.data && avisos.data.noLeidas > 0 && (
          <button type="button" className={boton} disabled={todos.isPending} onClick={() => todos.mutate()}>
            Marcar todos como leídos
          </button>
        )}
      </header>
      {avisos.isPending && <p role="status">Cargando avisos…</p>}
      {(avisos.isError || lectura.isError || todos.isError) && (
        <div className="space-y-2">
          <p role="alert">No pudimos actualizar los avisos.</p>
          <button className={boton} onClick={() => void avisos.refetch()}>Reintentar</button>
        </div>
      )}
      {avisos.data && avisos.data.notificaciones.length === 0 && (
        <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm">No tienes avisos.</p>
      )}
      {avisos.data && avisos.data.notificaciones.length > 0 && (
        <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {avisos.data.notificaciones.map((aviso) => (
            <li key={aviso.id} className={`flex flex-wrap items-start justify-between gap-3 p-4 text-sm ${
              aviso.leida ? '' : 'bg-sky-50'}`}>
              <div className="space-y-1">
                <p className={aviso.leida ? 'font-medium' : 'font-semibold'}>
                  {!aviso.leida && <span className="sr-only">Sin leer: </span>}
                  {aviso.asunto}
                </p>
                <p className="text-slate-700">{aviso.mensaje}</p>
                <p className="text-slate-500">{formatoFechaHora(aviso.creadaEn)}</p>
              </div>
              {rutaDelAviso(aviso)
                ? (
                  <button type="button" className={boton} disabled={lectura.isPending}
                    onClick={() => void abrir(aviso)}>
                    Abrir
                  </button>
                )
                : !aviso.leida && (
                  <button type="button" className={boton} disabled={lectura.isPending}
                    onClick={() => lectura.mutate(aviso.id)}>
                    Marcar como leído
                  </button>
                )}
            </li>
          ))}
        </ul>
      )}
      {avisos.data && (pagina > 0 || avisos.data.haySiguiente) && (
        <nav aria-label="Páginas de avisos" className="flex gap-2">
          <button className={boton} disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</button>
          <button className={boton} disabled={!avisos.data.haySiguiente} onClick={() => setPagina(pagina + 1)}>
            Siguiente
          </button>
        </nav>
      )}
    </section>
  )
}
