import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { CLAVE_AVISOS, listarAvisos } from '../pages/notificaciones/notificaciones'

const UN_MINUTO = 60_000

/** Enlace del encabezado a los avisos, con los no leídos; se actualiza cada minuto. */
export function EnlaceAvisos() {
  const contador = useQuery({
    queryKey: [CLAVE_AVISOS, 'contador'],
    // La primera página trae el total de no leídos; no hace falta un endpoint aparte.
    queryFn: ({ signal }) => listarAvisos(0, signal),
    select: (pagina) => pagina.noLeidas,
    refetchInterval: UN_MINUTO,
  })
  const noLeidas = contador.data ?? 0

  return (
    <Link to="/notificaciones" className="relative rounded-md px-2 py-1 text-slate-700 hover:bg-slate-100"
      aria-label={noLeidas > 0 ? `Avisos, ${noLeidas} sin leer` : 'Avisos'}>
      Avisos
      {noLeidas > 0 && (
        <span aria-hidden="true"
          className="ml-1 rounded-full bg-red-600 px-1.5 py-0.5 text-xs font-semibold text-white">
          {noLeidas > 99 ? '99+' : noLeidas}
        </span>
      )}
    </Link>
  )
}
