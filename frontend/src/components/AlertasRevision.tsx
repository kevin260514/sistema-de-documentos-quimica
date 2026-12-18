import type { AlertaRevision } from '../pages/expediente/expediente'

/**
 * Documentos repetidos que conviene revisar antes de decidir (SPEC-021). Es una advertencia, no un bloqueo: solo
 * una persona puede juzgar si hay una explicación.
 */
export function AlertasRevision({ alertas }: { alertas: AlertaRevision[] }) {
  if (alertas.length === 0) return null
  return (
    <section aria-labelledby="titulo-alertas" className="rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm">
      <h3 id="titulo-alertas" className="font-semibold text-amber-700">Revisa estos documentos antes de decidir</h3>
      <ul className="mt-2 list-disc space-y-1 pl-5 text-slate-800">
        {alertas.map((alerta) => <li key={alerta.mensaje}>{alerta.mensaje}</li>)}
      </ul>
    </section>
  )
}
