// Las fechas sin hora (fecha de inicio, de fin) llegan como YYYY-MM-DD: se formatean en UTC para no cambiar de día.
const soloFecha = new Intl.DateTimeFormat('es-EC', { dateStyle: 'medium', timeZone: 'UTC' })
const fechaConHora = new Intl.DateTimeFormat('es-EC', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Guayaquil',
})
const enteros = new Intl.NumberFormat('es-EC', { maximumFractionDigits: 0 })

export const formatoFecha = (valor: string) => soloFecha.format(new Date(valor))
export const formatoFechaHora = (valor: string) => fechaConHora.format(new Date(valor))
export const formatoKb = (bytes: number) => `${enteros.format(bytes / 1024)} KB`
