import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { EstadoTramite } from './EstadoTramite'

describe('EstadoTramite', () => {
  it.each([
    ['BORRADOR', 'bg-white'],
    ['ENVIADA', 'bg-sky-50'],
    ['OBSERVADA', 'bg-amber-50'],
    ['APROBADA', 'bg-green-50'],
    ['FINALIZADA', 'bg-uce-verde'],
    ['VENCIDA', 'bg-slate-100'],
    ['CANCELADA', 'bg-slate-100'],
  ] as const)('muestra el nombre y tono correcto para %s', (estado, clase) => {
    render(<EstadoTramite estado={estado} />)

    expect(screen.getByText(estado.replaceAll('_', ' ').toLocaleLowerCase('es-EC'))).toHaveClass(clase)
  })
})
