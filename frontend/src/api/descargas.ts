import { api } from './client'

/** Descarga un archivo protegido con el JWT de la sesión y lo guarda con el nombre indicado. */
export async function descargarArchivo(ruta: string, nombre: string) {
  const archivo = await api.blob(ruta)
  const url = URL.createObjectURL(archivo)
  const enlace = document.createElement('a')
  enlace.href = url
  enlace.download = nombre
  enlace.click()
  URL.revokeObjectURL(url)
}
