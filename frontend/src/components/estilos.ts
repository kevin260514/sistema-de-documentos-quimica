/** Clases compartidas para que botones y campos se vean igual en todas las pantallas. */

const baseBoton =
  'inline-flex min-h-10 items-center justify-center rounded-lg px-4 py-2 text-sm font-semibold '
  + 'focus-visible:ring-2 focus-visible:ring-uce-azul/30 '
  + 'disabled:cursor-not-allowed disabled:opacity-50'

/** Acción secundaria: volver, reintentar, paginar. */
export const boton = `${baseBoton} border border-slate-300 bg-white text-slate-800 hover:border-uce-azul hover:text-uce-azul`

/** La acción principal de la pantalla: enviar, guardar, generar, firmar. Una por formulario. */
export const botonPrincipal =
  `${baseBoton} border border-uce-azul bg-uce-azul text-white hover:border-uce-azul-oscuro hover:bg-uce-azul-oscuro`

/** Acciones que no se deshacen o devuelven el trámite: cancelar, anular, rechazar. */
export const botonPeligro = `${baseBoton} border border-red-600 bg-white text-red-700 hover:bg-red-600 hover:text-white`

export const campo =
  'mt-1 block min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-slate-900 '
  + 'focus:border-uce-azul focus:outline-none focus:ring-2 focus:ring-uce-azul/20 disabled:bg-slate-50'

/** Fila de pestañas para cambiar de sección dentro de un rol. */
export const barraPestanas = 'flex gap-6 border-b border-slate-200 text-sm'

/** Pestaña de {@link barraPestanas}: la activa lleva el filete dorado. */
export const pestana = (activa: boolean) =>
  `-mb-px border-b-2 px-1 pb-2 no-underline ${activa
    ? 'border-uce-oro font-semibold text-uce-noche'
    : 'border-transparent text-slate-600 transition-colors hover:text-uce-azul'}`
