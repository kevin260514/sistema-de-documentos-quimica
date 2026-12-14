import { boton } from './estilos'

interface Props {
  /** Nombre accesible de la navegación, p. ej. "Páginas de trámites". */
  etiqueta: string
  /** Página actual, desde 0. */
  pagina: number
  haySiguiente: boolean
  alCambiar: (pagina: number) => void
}

/** Anterior y siguiente de una lista paginada; no se muestra si todo cabe en una página. */
export function Paginacion({ etiqueta, pagina, haySiguiente, alCambiar }: Props) {
  if (pagina === 0 && !haySiguiente) return null
  return (
    <nav aria-label={etiqueta} className="flex items-center gap-3">
      <button type="button" className={boton} disabled={pagina === 0} onClick={() => alCambiar(pagina - 1)}>
        Anterior
      </button>
      <span className="text-sm">Página {pagina + 1}</span>
      <button type="button" className={boton} disabled={!haySiguiente} onClick={() => alCambiar(pagina + 1)}>
        Siguiente
      </button>
    </nav>
  )
}
