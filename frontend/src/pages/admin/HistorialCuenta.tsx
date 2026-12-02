import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'

interface PaginaHistorial {
  eventos: {
    id: string
    actorId: string
    usuarioId: string | null
    rolEfectivo: string
    accion: string
    fecha: string
    motivoRechazo: string | null
  }[]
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
  ALTA_CUENTA: 'Alta de cuenta',
  EDICION_DATOS_PERSONALES: 'Edición de datos personales',
  CAMBIO_ESTADO: 'Cambio de estado',
  CAMBIO_ROLES: 'Cambio de roles',
  RESTABLECIMIENTO_CONTRASENA: 'Restablecimiento de contraseña',
}
const motivos: Record<string, string> = {
  DATOS_INVALIDOS: 'Datos inválidos',
  DATOS_DUPLICADOS: 'Datos duplicados',
  CUENTA_PROTEGIDA: 'Cuenta protegida',
  CUENTA_NO_ENCONTRADA: 'Cuenta no encontrada',
}
const fechaLocal = new Intl.DateTimeFormat('es-EC', { dateStyle: 'short', timeStyle: 'short' })
const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'

export function HistorialCuenta({ administradorId, id }: { administradorId: string; id?: string }) {
  const [pagina, setPagina] = useState(0)
  const titulo = id ? 'Historial de la cuenta' : 'Rechazos administrativos'
  const ruta = id ? `/admin/usuarios/${id}/auditoria` : '/admin/auditoria/usuarios/rechazos'
  const historial = useQuery({
    queryKey: ['admin', administradorId, 'auditoria', id ?? 'rechazos', pagina],
    queryFn: ({ signal }) => api.get<PaginaHistorial>(`${ruta}?page=${pagina}`, signal),
    gcTime: 0,
    retry: false,
  })

  return (
    <section aria-label={titulo} className="space-y-3 border-t border-slate-200 pt-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-semibold">{titulo}</p>
        <button className={boton} type="button" disabled={historial.isFetching}
          onClick={() => void historial.refetch()}>
          Actualizar historial
        </button>
      </div>
      {historial.isPending && <p role="status">Cargando historial…</p>}
      {historial.isError && <p role="alert">No se pudo consultar el historial.</p>}
      {historial.data && (
        <>
          {historial.data.eventos.length === 0 && <p>No hay operaciones registradas en esta página.</p>}
          <ol className="divide-y divide-slate-100">
            {historial.data.eventos.map((evento) => (
              <li key={evento.id} className="space-y-1 py-2 text-sm">
                <p className="font-medium">{acciones[evento.accion] ?? evento.accion}</p>
                {evento.motivoRechazo && (
                  <p className="text-red-700">Rechazado · {motivos[evento.motivoRechazo] ?? evento.motivoRechazo}</p>
                )}
                <time dateTime={evento.fecha}>{fechaLocal.format(new Date(evento.fecha))}</time>
                <p className="break-all text-slate-600">Actor {evento.rolEfectivo} · {evento.actorId}</p>
                {!id && evento.usuarioId && <p className="break-all text-slate-600">Cuenta · {evento.usuarioId}</p>}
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
