import { useState, type ChangeEvent } from 'react'
import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { AccionConfirmada } from '../../components/AccionConfirmada'
import { AccionConMotivo } from '../../components/AccionConMotivo'
import { campo } from '../../components/estilos'
import { validarArchivo } from '../estudiante/documentos'
import type { Expediente } from '../expediente/expediente'
import type { AlActualizar } from '../expediente/PaginaExpediente'
import { firmarAval, rechazarAval } from './avales'

interface Props {
  expediente: Expediente
  alResolver: AlActualizar
  alRecargar: () => void
}

/** T13 o T14: subir el aval firmado a mano, que termina el trámite, o devolverlo a Secretaría con un motivo. */
export function ResolucionAval({ expediente, alResolver, alRecargar }: Props) {
  const { id, version } = expediente.tramite
  const [escaneo, setEscaneo] = useState<File | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)
  const alFallar = (error: Error) => {
    setAviso(error instanceof ApiError && error.status !== 500 ? error.message : 'No pudimos registrar la acción.')
    if (error instanceof ApiError && error.status === 409) alRecargar()
  }
  const firma = useMutation({
    mutationFn: () => firmarAval(id, version, escaneo!),
    onSuccess: (actualizado) => alResolver(actualizado, 'Aval firmado: el trámite terminó.'),
    onError: alFallar,
  })
  const rechazo = useMutation({
    mutationFn: (motivo: string) => rechazarAval(id, version, motivo),
    onSuccess: (actualizado) => alResolver(actualizado, 'Aval rechazado: volvió a Secretaría.'),
    onError: alFallar,
  })
  const ocupado = firma.isPending || rechazo.isPending

  function elegirEscaneo(event: ChangeEvent<HTMLInputElement>) {
    const archivo = event.target.files?.[0] ?? null
    const invalido = archivo && validarArchivo(archivo)
    setAviso(invalido || null)
    setEscaneo(invalido ? null : archivo)
  }

  return (
    <section aria-labelledby="titulo-firma" className="space-y-4 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id="titulo-firma" className="font-semibold">Firma del aval</h3>
      {aviso && <p role="alert" className="text-sm text-red-700">{aviso}</p>}
      <div className="space-y-2">
        <p className="text-sm text-slate-700">
          Descarga el aval, imprímelo, fírmalo a mano y sube el escaneo en PDF. Con eso el trámite termina y el
          estudiante puede descargarlo.
        </p>
        <label className="block text-sm">
          Aval firmado y escaneado (PDF)
          <input type="file" accept="application/pdf,.pdf" className={campo} disabled={ocupado}
            onChange={elegirEscaneo} />
        </label>
        <AccionConfirmada tono="principal" etiqueta="Subir aval firmado" confirmar="Sí, subir" enCurso="Subiendo…"
          pregunta={`Se registrará ${escaneo?.name ?? 'el archivo'} como el aval firmado y el trámite terminará. `
            + '¿Continuar?'}
          ejecutando={firma.isPending} deshabilitada={!escaneo || ocupado} alConfirmar={() => firma.mutate()} />
      </div>
      <div className="border-t border-slate-200 pt-4">
        <AccionConMotivo indicacion="Si el aval tiene un error, recházalo con el motivo y volverá a Secretaría"
          etiqueta="Rechazar aval" confirmar="Sí, rechazar" enCurso="Rechazando…"
          pregunta="Secretaría recibirá el motivo y tendrá que generar un aval nuevo. ¿Rechazar el aval?"
          ejecutando={rechazo.isPending} deshabilitada={firma.isPending}
          alConfirmar={(motivo) => { setAviso(null); rechazo.mutate(motivo) }} />
      </div>
    </section>
  )
}
