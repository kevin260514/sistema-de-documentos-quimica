import { PaginaExpediente } from '../expediente/PaginaExpediente'
import { AnulacionAval, CancelacionTramite } from './AccionConMotivoSecretaria'
import { DecisionSolicitud } from './DecisionSolicitud'
import { GeneracionAval } from './GeneracionAval'
import { BASE_SECRETARIA } from './solicitudes'

/** Expediente para Secretaría: decide la etapa en revisión, genera o anula el aval, o cancela el trámite. */
export function RevisionSolicitudPage() {
  return (
    <PaginaExpediente base={BASE_SECRETARIA} bandeja="bandeja-secretaria"
      volver={{ ruta: '/secretario', texto: 'Bandeja de revisión' }}
      acciones={(expediente, alActualizar, alRecargar) => (
        <>
          {expediente.etapaEnRevision && (
            <DecisionSolicitud expediente={expediente} etapa={expediente.etapaEnRevision} alDecidir={alActualizar}
              alRecargar={alRecargar} />
          )}
          {expediente.tramite.estado === 'EVIDENCIAS_APROBADAS' && (
            <GeneracionAval expediente={expediente} alGenerar={alActualizar} alRecargar={alRecargar} />
          )}
          {expediente.tramite.estado === 'AVAL_PENDIENTE_FIRMA' && (
            <AnulacionAval expediente={expediente} alActualizar={alActualizar} alRecargar={alRecargar} />
          )}
          {expediente.tramite.cancelable && (
            <CancelacionTramite expediente={expediente} alActualizar={alActualizar} alRecargar={alRecargar} />
          )}
        </>
      )} />
  )
}
