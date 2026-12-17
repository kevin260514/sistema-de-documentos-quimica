import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { AccionConfirmada } from './AccionConfirmada'

describe('AccionConfirmada', () => {
  it('pide confirmación antes de ejecutar y permite volver', () => {
    const alConfirmar = vi.fn()
    render(<AccionConfirmada etiqueta="Cancelar" pregunta="¿Cancelar el trámite?" confirmar="Sí, cancelar"
      enCurso="Cancelando" ejecutando={false} alConfirmar={alConfirmar} tono="peligro" />)

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }))
    expect(screen.getByText('¿Cancelar el trámite?')).toBeInTheDocument()
    expect(alConfirmar).not.toHaveBeenCalled()

    fireEvent.click(screen.getByRole('button', { name: 'No, volver' }))
    expect(screen.queryByText('¿Cancelar el trámite?')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeInTheDocument()
  })

  it('ejecuta solo al confirmar y bloquea acciones mientras se procesa', () => {
    const alConfirmar = vi.fn()
    const { rerender } = render(<AccionConfirmada etiqueta="Enviar" pregunta="¿Enviar ahora?" confirmar="Sí, enviar"
      enCurso="Enviando" ejecutando={false} alConfirmar={alConfirmar} tono="principal" />)

    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }))
    fireEvent.click(screen.getByRole('button', { name: 'Sí, enviar' }))
    expect(alConfirmar).toHaveBeenCalledOnce()

    rerender(<AccionConfirmada etiqueta="Enviar" pregunta="¿Enviar ahora?" confirmar="Sí, enviar"
      enCurso="Enviando" ejecutando alConfirmar={alConfirmar} tono="principal" />)
    expect(screen.getByRole('button', { name: 'Enviando' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'No, volver' })).toBeDisabled()
  })
})
