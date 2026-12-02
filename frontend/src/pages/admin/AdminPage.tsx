import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'
import { useAuth } from '../../auth/useAuth'
import type { Rol } from '../../types'

interface ResumenUsuario {
  id: string
  nombres: string
  apellidos: string
  correo: string
  activo: boolean
}

interface PaginaUsuarios {
  usuarios: ResumenUsuario[]
  pagina: number
  haySiguiente: boolean
}

interface DetalleUsuario {
  usuario: ResumenUsuario
  roles: Rol[]
  debeCambiarPassword: boolean
}

const boton = 'rounded-md border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50'

export function AdminPage() {
  const { usuario } = useAuth()
  return usuario ? <ConsultaUsuarios key={usuario.usuarioId} administradorId={usuario.usuarioId} /> : null
}

function ConsultaUsuarios({ administradorId }: { administradorId: string }) {
  const [pagina, setPagina] = useState(0)
  const [seleccion, setSeleccion] = useState<string | null>(null)
  const listado = useQuery({
    queryKey: ['admin', administradorId, 'usuarios', pagina],
    queryFn: ({ signal }) => api.get<PaginaUsuarios>(`/admin/usuarios?page=${pagina}&size=20`, signal),
    gcTime: 0,
    retry: false,
  })

  function irA(paginaNueva: number) {
    setSeleccion(null)
    setPagina(paginaNueva)
  }

  return (
    <section className="space-y-4">
      <h2 className="text-xl font-semibold">Usuarios</h2>
      {listado.isPending && <p role="status">Cargando usuarios…</p>}
      {listado.isError && (
        <div className="space-y-2">
          <p role="alert">No se pudo consultar la lista de usuarios.</p>
          <button type="button" className={boton} onClick={() => void listado.refetch()}>Reintentar</button>
        </div>
      )}
      {listado.data && (
        <>
          {listado.data.usuarios.length === 0 ? <p>No hay usuarios en esta página.</p> : (
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-100">
                  <tr>
                    <th scope="col" className="p-3">Nombre</th>
                    <th scope="col" className="p-3">Correo</th>
                    <th scope="col" className="p-3">Estado</th>
                    <th scope="col" className="p-3">Detalle</th>
                  </tr>
                </thead>
                <tbody>
                  {listado.data.usuarios.map((cuenta) => (
                    <tr key={cuenta.id} className="border-b border-slate-100">
                      <td className="p-3">{cuenta.nombres} {cuenta.apellidos}</td>
                      <td className="p-3">{cuenta.correo}</td>
                      <td className="p-3">{cuenta.activo ? 'Activo' : 'Inactivo'}</td>
                      <td className="p-3">
                        <button type="button" className={boton} onClick={() => setSeleccion(cuenta.id)}
                          aria-label={`Ver detalle de ${cuenta.nombres} ${cuenta.apellidos}`}>
                          Ver detalle
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <nav aria-label="Páginas de usuarios" className="flex items-center gap-3">
            <button type="button" className={boton} disabled={pagina === 0} onClick={() => irA(pagina - 1)}>Anterior</button>
            <span>Página {listado.data.pagina + 1}</span>
            <button type="button" className={boton} disabled={!listado.data.haySiguiente} onClick={() => irA(pagina + 1)}>Siguiente</button>
          </nav>
        </>
      )}
      {seleccion && (
        <DetalleCuenta administradorId={administradorId} id={seleccion} alCerrar={() => setSeleccion(null)} />
      )}
    </section>
  )
}

function DetalleCuenta({ administradorId, id, alCerrar }: { administradorId: string; id: string; alCerrar: () => void }) {
  const detalle = useQuery({
    queryKey: ['admin', administradorId, 'usuario', id],
    queryFn: ({ signal }) => api.get<DetalleUsuario>(`/admin/usuarios/${id}`, signal),
    gcTime: 0,
    retry: false,
  })

  return (
    <section aria-label="Detalle de usuario" className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <div className="flex items-center justify-between gap-3">
        <h3 className="font-semibold">Detalle de usuario</h3>
        <button type="button" className={boton} onClick={alCerrar}>Cerrar detalle</button>
      </div>
      {detalle.isPending && <p role="status">Cargando detalle…</p>}
      {detalle.isError && <p role="alert">No se pudo consultar el detalle de la cuenta.</p>}
      {detalle.data && (
        <dl className="space-y-2 text-sm">
          <div><dt className="font-medium">Nombre</dt><dd>{detalle.data.usuario.nombres} {detalle.data.usuario.apellidos}</dd></div>
          <div><dt className="font-medium">Correo</dt><dd>{detalle.data.usuario.correo}</dd></div>
          <div><dt className="font-medium">Estado</dt><dd>{detalle.data.usuario.activo ? 'Activo' : 'Inactivo'}</dd></div>
          <div><dt className="font-medium">Roles</dt><dd>{detalle.data.roles.join(', ') || 'Sin roles'}</dd></div>
          <div><dt className="font-medium">Cambio de contraseña pendiente</dt><dd>{detalle.data.debeCambiarPassword ? 'Sí' : 'No'}</dd></div>
        </dl>
      )}
    </section>
  )
}
