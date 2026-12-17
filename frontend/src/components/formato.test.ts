import { describe, expect, it } from 'vitest'
import { formatoFecha, formatoFechaHora, formatoKb } from './formato'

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
})
