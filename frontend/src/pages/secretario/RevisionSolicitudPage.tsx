import { PaginaExpediente } from '../expediente/PaginaExpediente'
import { DecisionSolicitud } from './DecisionSolicitud'
import { GeneracionAval } from './GeneracionAval'
import { BASE_SECRETARIA } from './solicitudes'

/** Expediente para Secretaría: decide la etapa en revisión o genera el aval. */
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
        </>
      )} />
  )
}
