import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { Etapa } from '../../types'

const api = vi.hoisted(() => ({ get: vi.fn(), put: vi.fn(), post: vi.fn() }))
const descargarArchivo = vi.hoisted(() => vi.fn())
vi.mock('../../api/client', () => ({ api }))
vi.mock('../../api/descargas', () => ({ descargarArchivo }))

import {
  accionSobreTramite, cancelarTramite, descargarAvalFirmado, enviarEtapa, guardarBorrador,
  nombreEstado, nombreEtapa, obtenerTramite, tieneEvidencias,
} from './tramite'

describe('tramite', () => {
  beforeEach(() => vi.clearAllMocks())

  it('codifica el identificador al consultar el trámite', () => {
    obtenerTramite('id/uno')
    expect(api.get).toHaveBeenCalledWith('/pasantias/mias/id%2Funo', undefined)
  })

  it('envía cada etapa al endpoint correspondiente', () => {
    enviarEtapa('t-1', 'SOLICITUD', 2)
    enviarEtapa('t-1', 'EVIDENCIAS', 3)
    expect(api.post).toHaveBeenNthCalledWith(1, '/pasantias/mias/t-1/envio', { version: 2 })
    expect(api.post).toHaveBeenNthCalledWith(2, '/pasantias/mias/t-1/evidencias/envio', { version: 3 })
  })

  it('conserva versión y motivo al guardar o cancelar', () => {
    const datos = { entidad: null, tutorEmpresarial: null, tutorAcademico: null,
      fechaInicio: null, fechaFin: null, horas: null }
    guardarBorrador('t-1', 4, datos)
    cancelarTramite('t-1', 5, 'Motivo de prueba')
    expect(api.put).toHaveBeenCalledWith('/pasantias/mias/t-1', { version: 4, ...datos })
    expect(api.post).toHaveBeenCalledWith('/pasantias/mias/t-1/cancelacion', { version: 5, motivo: 'Motivo de prueba' })
  })

  it('describe acciones y evidencias según estado', () => {
    expect(accionSobreTramite('BORRADOR')).toBe('Completar borrador')
    expect(accionSobreTramite('FINALIZADA')).toBe('Descargar aval')
    expect(accionSobreTramite('CANCELADA')).toBe('Ver detalle')
    expect(tieneEvidencias('APROBADA')).toBe(true)
    expect(tieneEvidencias('CANCELADA')).toBe(false)
  })

  it('formatea estados y etapas para mostrarlos', () => {
    expect(nombreEstado('EVIDENCIAS_ENVIADAS')).toBe('evidencias enviadas')
    expect(nombreEtapa('SOLICITUD' satisfies Etapa)).toBe('Solicitud')
    expect(nombreEtapa('EVIDENCIAS')).toBe('Evidencias')
  })

  it('descarga el aval con nombre fijo', () => {
    descargarAvalFirmado('t-2')
    expect(descargarArchivo).toHaveBeenCalledWith('/pasantias/mias/t-2/aval/archivo', 'aval-firmado.pdf')
  })
})
