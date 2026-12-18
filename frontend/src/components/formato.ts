// Las fechas sin hora (fecha de inicio, de fin) llegan como YYYY-MM-DD: se formatean en UTC para no cambiar de día.
const soloFecha = new Intl.DateTimeFormat('es-EC', { dateStyle: 'medium', timeZone: 'UTC' })
const fechaConHora = new Intl.DateTimeFormat('es-EC', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Guayaquil',
})
const enteros = new Intl.NumberFormat('es-EC', { maximumFractionDigits: 0 })

export const formatoFecha = (valor: string) => soloFecha.format(new Date(valor))
export const formatoFechaHora = (valor: string) => fechaConHora.format(new Date(valor))
export const formatoKb = (bytes: number) => `${enteros.format(bytes / 1024)} KB`
export const formatoSemestre = (nivel: number) => `${nivel}.º semestre`

const UN_DIA_MS = 86_400_000

/** Días completos que lleva esperando algo, para priorizar en las bandejas: "hoy", "hace 1 día", "hace 5 días". */
export function diasDeEspera(desde: string, ahora = new Date()) {
  const dias = Math.max(0, Math.floor((ahora.getTime() - new Date(desde).getTime()) / UN_DIA_MS))
  return { dias, texto: dias === 0 ? 'hoy' : `hace ${dias} ${dias === 1 ? 'día' : 'días'}` }
}
