export interface OpcionFiltro<T extends string> {
  valor: T
  etiqueta: string
  /** Cuántos elementos hay con esta opción; se omite si no se conoce. */
  cantidad?: number
}

interface Props<T extends string> {
  etiqueta: string
  opciones: OpcionFiltro<T>[]
  activo: T
  alCambiar: (valor: T) => void
}

/** Botones para cambiar de grupo con un clic, cada uno con su contador; el activo se distingue por color. */
export function FiltrosRapidos<T extends string>({ etiqueta, opciones, activo, alCambiar }: Props<T>) {
  return (
    <div role="group" aria-label={etiqueta} className="flex flex-wrap gap-2">
      {opciones.map((opcion) => {
        const seleccionado = opcion.valor === activo
        return (
          <button key={opcion.valor} type="button" aria-pressed={seleccionado} onClick={() => alCambiar(opcion.valor)}
            className={`inline-flex min-h-10 items-center gap-2 rounded-full border px-4 text-sm font-semibold ${seleccionado
              ? 'border-uce-azul bg-uce-azul text-white shadow-sm'
              : 'border-slate-300 bg-white text-slate-700 hover:border-uce-azul hover:text-uce-azul'}`}>
            {opcion.etiqueta}
            {opcion.cantidad !== undefined && (
              <span className={`min-w-6 rounded-full px-1.5 py-0.5 text-center text-xs ${seleccionado
                ? 'bg-white/20 text-white'
                : opcion.cantidad > 0 ? 'bg-uce-celeste-claro text-uce-azul-oscuro' : 'bg-slate-100 text-slate-500'}`}>
                {opcion.cantidad}
              </span>
            )}
          </button>
        )
      })}
    </div>
  )
}
