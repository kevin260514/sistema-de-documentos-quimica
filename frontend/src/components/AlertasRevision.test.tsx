import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { AlertasRevision } from './AlertasRevision'

describe('AlertasRevision', () => {
  it('no muestra nada si no hay alertas', () => {
    const { container } = render(<AlertasRevision alertas={[]} />)

    expect(container).toBeEmptyDOMElement()
  })

  it('lista cada alerta bajo un título que pide revisar antes de decidir', () => {
    render(<AlertasRevision alertas={[
      { tipo: 'MISMO_ARCHIVO', mensaje: 'Se subió el mismo archivo para: Carta, Plan.' },
      { tipo: 'ARCHIVO_DE_OTRO_ESTUDIANTE', mensaje: '«Informe final» es idéntico a un documento de Luis Mora.' },
    ]} />)

    expect(screen.getByRole('heading', { name: 'Revisa estos documentos antes de decidir' })).toBeInTheDocument()
    expect(screen.getAllByRole('listitem')).toHaveLength(2)
    expect(screen.getByText('Se subió el mismo archivo para: Carta, Plan.')).toBeInTheDocument()
  })
})
