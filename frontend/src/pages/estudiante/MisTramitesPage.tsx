import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import { api, ApiError } from '../../api/client'
import { useAuth } from '../../auth/useAuth'
import { EstadoTramite } from '../../components/EstadoTramite'
import { Paginacion } from '../../components/Paginacion'
import { boton, botonPrincipal } from '../../components/estilos'
import type { EstadoPasantia } from '../../types'
import { accionSobreTramite } from './tramite'

interface Tramite {
  id: string
  periodo: string
  entidad: string | null
  estado: EstadoPasantia
  actualizadoEn: string
  observacion: string | null
}

interface PaginaTramites {
  tramites: Tramite[]
  haySiguiente: boolean
}

const fecha = new Intl.DateTimeFormat('es-EC', { dateStyle: 'medium', timeZone: 'America/Guayaquil' })

export function MisTramitesPage() {
  const { usuario } = useAuth()
  return usuario ? <Listado key={usuario.usuarioId} usuarioId={usuario.usuarioId} /> : null
}

function Listado({ usuarioId }: { usuarioId: string }) {
  const [pagina, setPagina] = useState(0)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const crear = useMutation({
    mutationFn: () => api.post<{ id: string }>('/pasantias/mias'),
    onSuccess: async ({ id }) => {
      await queryClient.invalidateQueries({ queryKey: ['mis-tramites', usuarioId] })
      navigate(`/estudiante/tramites/${id}`)
    },
  })
  const listado = useQuery({
    queryKey: ['mis-tramites', usuarioId, pagina],
    queryFn: ({ signal }) => api.get<PaginaTramites>(`/pasantias/mias?page=${pagina}`, signal),
    gcTime: 0,
    retry: false,
  })

  return (
    <section className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h2 className="text-2xl font-semibold text-uce-noche">Mis trámites</h2>
          <p className="text-sm text-slate-600">Tu solicitud de pasantía, sus evidencias y el aval, paso a paso.</p>
        </div>
        <button type="button" className={botonPrincipal} disabled={crear.isPending} onClick={() => crear.mutate()}>
          {crear.isPending ? 'Creando…' : 'Crear borrador'}
        </button>
      </div>
      {crear.isError && (
        <p role="alert" className="text-sm text-red-700">
          {crear.error instanceof ApiError && crear.error.status === 409
            ? 'Para crear un borrador necesitas una ficha de estudiante, un período activo y no tener otro trámite activo.'
            : 'No pudimos crear el borrador. Inténtalo de nuevo.'}
        </p>
      )}
      {listado.isPending && <p role="status">Cargando trámites…</p>}
      {listado.isError && (
        <div className="space-y-2">
          <p role="alert">No pudimos cargar tus trámites.</p>
          <button className={boton} onClick={() => void listado.refetch()}>Reintentar</button>
        </div>
      )}
      {listado.data && (
        <>
          {listado.data.tramites.length === 0
            ? (
              <p className="rounded-xl border border-dashed border-slate-300 bg-white/70 p-6 text-center text-slate-600">
                Aún no tienes trámites. Crea un borrador para empezar tu solicitud.
              </p>
            )
            : (
              <ul className="space-y-3">
                {listado.data.tramites.map((tramite) => (
                  <li key={tramite.id}
                    className="tarjeta-superficie tarjeta-interactiva space-y-3 rounded-xl border border-l-4 border-l-uce-celeste p-5">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div>
                        <h3 className="font-semibold text-uce-noche">{tramite.entidad ?? 'Pasantía sin entidad asignada'}</h3>
                        <p className="text-sm text-slate-600">
                          {tramite.periodo} · actualizado el {fecha.format(new Date(tramite.actualizadoEn))}
                        </p>
                      </div>
                      <EstadoTramite estado={tramite.estado} />
                    </div>
                    {tramite.observacion && (
                      <p className="rounded-lg bg-amber-50 px-3 py-2 text-sm whitespace-pre-wrap break-words text-slate-800">
                        {tramite.observacion}
                      </p>
                    )}
                    <Link to={`/estudiante/tramites/${tramite.id}`} className={`${boton} no-underline`}>
                      {accionSobreTramite(tramite.estado)}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          <Paginacion etiqueta="Páginas de trámites" pagina={pagina} haySiguiente={listado.data.haySiguiente}
            alCambiar={setPagina} />
        </>
      )}
    </section>
  )
}
