import { Link } from 'react-router-dom'

/** Regreso a la página anterior del flujo, siempre arriba a la izquierda y con el mismo aspecto. */
export function BotonVolver({ a, texto }: { a: string; texto: string }) {
  return (
    <Link to={a} aria-label={`Volver a ${texto}`}
      className="group inline-flex min-h-10 items-center gap-2 rounded-full border border-uce-azul/40 bg-white py-1.5 pr-4 pl-1.5 text-sm font-semibold text-uce-azul no-underline shadow-sm transition-colors hover:border-uce-azul hover:bg-uce-azul hover:text-white">
      <span aria-hidden="true"
        className="flex h-7 w-7 items-center justify-center rounded-full bg-uce-celeste-claro text-uce-azul transition-colors group-hover:bg-white/20 group-hover:text-white">
        <svg viewBox="0 0 20 20" className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth="2.2"
          strokeLinecap="round" strokeLinejoin="round">
          <path d="M16 10H4m0 0l5-5m-5 5l5 5" />
        </svg>
      </span>
      {texto}
    </Link>
  )
}
