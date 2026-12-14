import { useState } from 'react'
import { boton, botonPeligro, botonPrincipal } from './estilos'

const ESTILO = { normal: boton, principal: botonPrincipal, peligro: botonPeligro }

interface Props {
  /** Texto del botón inicial. */
  etiqueta: string
  /** Explicación de las consecuencias y pregunta final, p. ej. "Después… ¿Enviar ahora?". */
  pregunta: string
  confirmar: string
  enCurso: string
  ejecutando: boolean
  deshabilitada?: boolean
  alConfirmar: () => void
  /** "principal" para la acción central de la pantalla; "peligro" para cancelar, anular o rechazar. */
  tono?: keyof typeof ESTILO
}

/** Una acción que no se puede deshacer: el primer clic pide confirmación y el segundo la ejecuta. */
export function AccionConfirmada(
  { etiqueta, pregunta, confirmar, enCurso, ejecutando, deshabilitada, alConfirmar, tono = 'normal' }: Props,
) {
  const [confirmando, setConfirmando] = useState(false)

  if (!confirmando) {
    return (
      <button type="button" className={ESTILO[tono]} disabled={deshabilitada} onClick={() => setConfirmando(true)}>
        {etiqueta}
      </button>
    )
  }
  return (
    <div className="space-y-2">
      <p className="text-sm">{pregunta}</p>
      <div className="flex gap-2">
        <button type="button" className={ESTILO[tono]} disabled={ejecutando || deshabilitada} onClick={alConfirmar}>
          {ejecutando ? enCurso : confirmar}
        </button>
        <button type="button" className={boton} disabled={ejecutando} onClick={() => setConfirmando(false)}>
          No, volver
        </button>
      </div>
    </div>
  )
}
