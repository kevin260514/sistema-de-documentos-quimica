import { describe, expect, it } from 'vitest'
import { diasDeEspera, formatoFecha, formatoFechaHora, formatoKb, formatoSemestre } from './formato'

describe('formato', () => {
  it('conserva el día de las fechas sin hora', () => {
    expect(formatoFecha('2026-01-02')).toMatch(/^2\b/)
  })

  it('presenta las fechas con hora en el huso horario de Ecuador', () => {
    expect(formatoFechaHora('2026-01-02T01:00:00Z')).toMatch(/^1\b/)
  })

  it('redondea el tamaño del archivo a kilobytes enteros', () => {
    expect(formatoKb(1024)).toBe('1 KB')
    expect(formatoKb(1536)).toBe('2 KB')
  })

  it('presenta el nivel como semestre', () => {
    expect(formatoSemestre(8)).toBe('8.º semestre')
  })

  it('cuenta los días completos de espera', () => {
    const ahora = new Date('2026-12-17T12:00:00Z')
    expect(diasDeEspera('2026-12-17T08:00:00Z', ahora).texto).toBe('hoy')
    expect(diasDeEspera('2026-12-16T11:00:00Z', ahora).texto).toBe('hace 1 día')
    expect(diasDeEspera('2026-12-10T12:00:00Z', ahora)).toEqual({ dias: 7, texto: 'hace 7 días' })
  })
})
