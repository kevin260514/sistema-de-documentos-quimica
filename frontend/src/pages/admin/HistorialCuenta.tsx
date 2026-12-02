import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'

interface PaginaHistorial {
  eventos: { id: string; actorId: string; rolEfectivo: string; accion: string; fecha: string }[]
  pagina: number
  haySiguiente: boolean
}

const acciones: Record<string, string> = {
  CUENTA_CREADA: 'Cuenta creada',
  DATOS_PERSONALES_EDITADOS: 'Datos personales editados',
  ROLES_MODIFICADOS: 'Roles modificados',
  CUENTA_DESACTIVADA: 'Cuenta desactivada',
  CUENTA_REACTIVADA: 'Cuenta reactivada',
  CONTRASENA_RESTABLECIDA: 'Contraseña restablecida',
}
const fechaLocal = new Intl.DateTimeFormat('es-EC', { dateStyle: 'short', timeStyle: 'short' })
const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'

export function HistorialCuenta({ administradorId, id }: { administradorId: string; id: string }) {
  const [pagina, setPagina] = useState(0)
  const historial = useQuery({
    queryKey: ['admin', administradorId, 'auditoria', id, pagina],
    queryFn: ({ signal }) => api.get<PaginaHistorial>(`/admin/usuarios/${id}/auditoria?page=${pagina}`, signal),
    gcTime: 0,
    retry: false,
  })

  return (
    <section aria-label="Historial de la cuenta" className="space-y-3 border-t border-slate-200 pt-3">
      <h4 className="font-semibold">Historial de la cuenta</h4>
      {historial.isPending && <p role="status">Cargando historial…</p>}
      {historial.isError && <p role="alert">No se pudo consultar el historial.</p>}
      {historial.data && (
        <>
          {historial.data.eventos.length === 0 && <p>No hay operaciones registradas en esta página.</p>}
          <ol className="divide-y divide-slate-100">
            {historial.data.eventos.map((evento) => (
              <li key={evento.id} className="space-y-1 py-2 text-sm">
                <p className="font-medium">{acciones[evento.accion] ?? evento.accion}</p>
                <time dateTime={evento.fecha}>{fechaLocal.format(new Date(evento.fecha))}</time>
                <p className="break-all text-slate-600">Actor {evento.rolEfectivo} · {evento.actorId}</p>
              </li>
            ))}
          </ol>
          <nav aria-label="Páginas del historial" className="flex items-center gap-3">
            <button className={boton} type="button" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</button>
            <span>Página {historial.data.pagina + 1}</span>
            <button className={boton} type="button" disabled={!historial.data.haySiguiente}
              onClick={() => setPagina(pagina + 1)}>Siguiente</button>
          </nav>
        </>
      )}
    </section>
  )
}
