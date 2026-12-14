import { PaginaExpediente } from '../expediente/PaginaExpediente'
import { BASE_SUBDECANO } from './avales'
import { ResolucionAval } from './ResolucionAval'

/** Expediente para el Subdecanato: firma o rechaza el aval pendiente. */
export function FirmaAvalPage() {
  return (
    <PaginaExpediente base={BASE_SUBDECANO} bandeja="bandeja-subdecano"
      volver={{ ruta: '/subdecano', texto: 'Avales pendientes' }}
      acciones={(expediente, alActualizar, alRecargar) => expediente.tramite.estado === 'AVAL_PENDIENTE_FIRMA' && (
        <ResolucionAval expediente={expediente} alResolver={alActualizar} alRecargar={alRecargar} />
      )} />
  )
}
