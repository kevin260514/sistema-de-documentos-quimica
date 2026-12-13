import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { ApiError } from '../../api/client'
import { boton } from '../../components/estilos'
import { enviarSolicitud, type DetalleTramite } from './tramite'


const TEXTOS_ENVIO = {
  titulo: 'Enviar a Secretaría', verbo: 'enviar', pregunta: '¿Enviar ahora?', confirmar: 'Sí, enviar', enCurso: 'Enviando…',
}
const TEXTOS_REENVIO = {
  titulo: 'Reenviar a Secretaría', verbo: 'reenviar', pregunta: '¿Reenviar ahora?', confirmar: 'Sí, reenviar',
  enCurso: 'Reenviando…',
}

interface Props {
  tramite: DetalleTramite
  alEnviar: (enviado: DetalleTramite) => void
  alRecargar: () => void
}

/** Muestra lo que falta según el servidor y envía con la versión que el estudiante está viendo. */
export function EnvioSolicitud({ tramite, alEnviar, alRecargar }: Props) {
  const [confirmando, setConfirmando] = useState(false)
  const envio = useMutation({
    mutationFn: () => enviarSolicitud(tramite.id, tramite.version),
    onSuccess: alEnviar,
    // 409 y 422 significan que los datos del servidor cambiaron: se recargan para mostrar el estado real.
    onError: (error) => {
      setConfirmando(false)
      if (error instanceof ApiError && (error.status === 409 || error.status === 422)) alRecargar()
    },
  })
  const faltantes = tramite.faltantesParaEnviar
  const textos = tramite.estado === 'OBSERVADA' ? TEXTOS_REENVIO : TEXTOS_ENVIO

  return (
    <section aria-labelledby="titulo-envio" className="space-y-3 rounded-lg border border-slate-200 bg-white p-4">
      <h3 id="titulo-envio" className="font-semibold">{textos.titulo}</h3>
      {faltantes.length > 0
        ? (
          <div className="text-sm">
            <p>Antes de enviar completa:</p>
            <ul className="mt-1 list-disc pl-5 text-slate-700">
              {faltantes.map((faltante) => <li key={faltante}>{faltante}</li>)}
            </ul>
          </div>
        )
        : <p className="text-sm text-slate-700">Tu solicitud está completa. Revisa los datos antes de {textos.verbo}la.</p>}
      {envio.isError && (
        <p role="alert" className="text-sm text-red-700">
          {envio.error instanceof ApiError ? envio.error.message : 'No pudimos enviar la solicitud. Inténtalo de nuevo.'}
        </p>
      )}
      {confirmando
        ? (
          <div className="space-y-2">
            <p className="text-sm">Después de enviarla no podrás cambiar los datos ni los documentos. {textos.pregunta}</p>
            <div className="flex gap-2">
              <button type="button" className={boton} disabled={envio.isPending} onClick={() => envio.mutate()}>
                {envio.isPending ? textos.enCurso : textos.confirmar}
              </button>
              <button type="button" className={boton} disabled={envio.isPending} onClick={() => setConfirmando(false)}>
                Cancelar
              </button>
            </div>
          </div>
        )
        : (
          <button type="button" className={boton} disabled={faltantes.length > 0} onClick={() => setConfirmando(true)}>
            {textos.titulo}
          </button>
        )}
    </section>
  )
}
