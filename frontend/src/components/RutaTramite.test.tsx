import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { RutaTramite } from './RutaTramite'

describe('RutaTramite', () => {
  it('marca el paso en curso y avisa a quien le toca actuar', () => {
    render(<RutaTramite estado="APROBADA" lector="ESTUDIANTE" />)

    expect(screen.getByText('Evidencias').closest('li')).toHaveAttribute('aria-current', 'step')
    expect(screen.getByText('Te toca')).toBeInTheDocument()
    expect(screen.getByText('Al terminar la pasantía, sube tus evidencias y envíalas a revisión.')).toBeInTheDocument()
  })

  it('dice a quién se espera cuando le toca a otro', () => {
    render(<RutaTramite estado="AVAL_PENDIENTE_FIRMA" lector="SECRETARIA" />)

    expect(screen.getByText('Espera al Subdecanato')).toBeInTheDocument()
  })

  it('no se muestra en un trámite cerrado', () => {
    const { container } = render(<RutaTramite estado="CANCELADA" lector="ESTUDIANTE" />)

    expect(container).toBeEmptyDOMElement()
  })
})
