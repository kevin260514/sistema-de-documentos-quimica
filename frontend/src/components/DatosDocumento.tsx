import type { DocumentoSubido } from '../pages/estudiante/documentos'
import { formatoFechaHora, formatoKb } from './formato'

/** Nombre, versión, tamaño y fecha de un documento subido, o "Pendiente" si aún no existe. */
export function DatosDocumento({ documento }: { documento: DocumentoSubido | null }) {
  if (!documento) return <p className="text-sm text-slate-600">Pendiente</p>
  return (
    <p className="text-sm text-slate-600">
      {documento.nombreOriginal} · versión {documento.version} · {formatoKb(documento.tamanoBytes)} ·{' '}
      {formatoFechaHora(documento.subidoEn)}
    </p>
  )
}
