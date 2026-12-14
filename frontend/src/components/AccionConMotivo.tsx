import { useState } from 'react'
import { AccionConfirmada } from './AccionConfirmada'
import { campo } from './estilos'

const MAX_MOTIVO = 2000

interface Props {
  /** Texto sobre el campo: qué se hace y por qué se pide el motivo. */
  indicacion: string
  etiqueta: string
  pregunta: string
  confirmar: string
  enCurso: string
  ejecutando: boolean
  deshabilitada?: boolean
  alConfirmar: (motivo: string) => void
}

/** Acción que deshace o devuelve algo: exige escribir el motivo y confirmar antes de ejecutarse. */
export function AccionConMotivo({ indicacion, ejecutando, deshabilitada, alConfirmar, ...textos }: Props) {
  const [motivo, setMotivo] = useState('')

  return (
    <div className="space-y-2">
      <label className="block text-sm">
        {indicacion}
        <textarea className={campo} rows={3} maxLength={MAX_MOTIVO} value={motivo}
          disabled={ejecutando || deshabilitada} onChange={(event) => setMotivo(event.target.value)} />
      </label>
      <AccionConfirmada {...textos} tono="peligro" ejecutando={ejecutando} deshabilitada={deshabilitada || !motivo.trim()}
        alConfirmar={() => alConfirmar(motivo.trim())} />
    </div>
  )
}
