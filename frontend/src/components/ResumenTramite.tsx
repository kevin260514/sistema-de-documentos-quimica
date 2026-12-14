import type { DetalleTramite } from '../pages/estudiante/tramite'
import { formatoFecha, formatoFechaHora } from './formato'

/** Datos del trámite en solo lectura; lo usan el estudiante tras enviar y Secretaría al revisar. */
export function ResumenTramite({ tramite }: { tramite: DetalleTramite }) {
  const filas: [string, string | number | null][] = [
    ['Entidad receptora', tramite.entidad?.nombre ?? null],
    ['RUC o cédula', tramite.entidad?.identificacion ?? null],
    ['Contacto de la entidad', [tramite.entidad?.contactoNombre, tramite.entidad?.contactoCorreo,
      tramite.entidad?.contactoTelefono].filter(Boolean).join(' · ') || null],
    ['Tutor empresarial', tramite.tutorEmpresarial],
    ['Tutor académico', tramite.tutorAcademico],
    ['Fecha de inicio', tramite.fechaInicio && formatoFecha(tramite.fechaInicio)],
    ['Fecha de fin', tramite.fechaFin && formatoFecha(tramite.fechaFin)],
    ['Horas', tramite.horas],
    ['Enviada a Secretaría', tramite.enviadaEn && formatoFechaHora(tramite.enviadaEn)],
  ]
  return (
    <dl className="grid gap-x-6 gap-y-2 rounded-lg border border-slate-200 bg-white p-4 text-sm sm:grid-cols-2">
      {filas.map(([etiqueta, valor]) => (
        <div key={etiqueta}>
          <dt className="text-slate-600">{etiqueta}</dt>
          <dd className="font-medium">{valor ?? '—'}</dd>
        </div>
      ))}
    </dl>
  )
}
