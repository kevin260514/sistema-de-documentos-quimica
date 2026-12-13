import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { boton } from '../../components/estilos'
import type { Etapa } from '../../types'
import { enviarEtapa, type DetalleTramite } from './tramite'

interface Textos {
  titulo: string
  completa: string
  aviso: string
  pregunta: string
  confirmar: string
  enCurso: string
}

function textos(etapa: Etapa, reenvio: boolean): Textos {
  const verbo = reenvio ? 'reenviar' : 'enviar'
  const Verbo = reenvio ? 'Reenviar' : 'Enviar'
  const comunes = { pregunta: `¿${Verbo} ahora?`, confirmar: `Sí, ${verbo}`, enCurso: reenvio ? 'Reenviando…' : 'Enviando…' }
  return etapa === 'EVIDENCIAS'
    ? {
      ...comunes,
      titulo: `${Verbo} evidencias a Secretaría`,
      completa: `Tus evidencias están completas. Revísalas antes de ${verbo}las.`,
      aviso: 'Después de enviarlas no podrás cambiar las evidencias.',
    }
    : {
      ...comunes,
      titulo: `${Verbo} a Secretaría`,
      completa: `Tu solicitud está completa. Revisa los datos antes de ${verbo}la.`,
      aviso: 'Después de enviarla no podrás cambiar los datos ni los documentos.',
    }
}

interface Props {
  tramite: DetalleTramite
  etapa: Etapa
  alEnviar: (enviado: DetalleTramite) => void
  alRecargar: () => void
}

/** Muestra lo que falta según el servidor y envía la etapa con la versión que el estudiante está viendo. */
export function EnvioEtapa({ tramite, etapa, alEnviar, alRecargar }: Props) {
  const [confirmando, setConfirmando] = useState(false)
  const envio = useMutation({
    mutationFn: () => enviarEtapa(tramite.id, etapa, tramite.version),
    onSuccess: alEnviar,
    // 409 y 422 significan que los datos del servidor cambiaron: se recargan para mostrar el estado real.
    onError: (error) => {
      setConfirmando(false)
      if (error instanceof ApiError && (error.status === 409 || error.status === 422)) alRecargar()
    },
  })
  const faltantes = tramite.faltantesParaEnviar
  // Solo un trámite observado tiene observación vigente: enviarlo de nuevo es un reenvío.
  const texto = textos(etapa, tramite.observacion !== null)

  return (
    <section aria-labelledby="titulo-envio" className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id="titulo-envio" className="font-semibold">{texto.titulo}</h3>
      {faltantes.length > 0
        ? (
          <div className="text-sm">
            <p>Antes de enviar completa:</p>
            <ul className="mt-1 list-disc pl-5 text-slate-700">
              {faltantes.map((faltante) => <li key={faltante}>{faltante}</li>)}
            </ul>
          </div>
        )
        : <p className="text-sm text-slate-700">{texto.completa}</p>}
      {envio.isError && (
        <p role="alert" className="text-sm text-red-700">
          {envio.error instanceof ApiError ? envio.error.message : 'No pudimos enviar. Inténtalo de nuevo.'}
        </p>
      )}
      {confirmando
        ? (
          <div className="space-y-2">
            <p className="text-sm">{texto.aviso} {texto.pregunta}</p>
            <div className="flex gap-2">
              <button type="button" className={boton} disabled={envio.isPending} onClick={() => envio.mutate()}>
                {envio.isPending ? texto.enCurso : texto.confirmar}
              </button>
              <button type="button" className={boton} disabled={envio.isPending} onClick={() => setConfirmando(false)}>
                Cancelar
              </button>
            </div>
          </div>
        )
        : (
          <button type="button" className={boton} disabled={faltantes.length > 0} onClick={() => setConfirmando(true)}>
            {texto.titulo}
          </button>
        )}
    </section>
  )
}
