import { useEffect, useState } from 'react'

const ESPERA_MS = 350

interface Props {
  etiqueta: string
  ayuda: string
  valor: string
  alBuscar: (texto: string) => void
}

/** Búsqueda que filtra mientras se escribe, tras una pausa breve para no consultar con cada tecla. */
export function BuscadorRapido({ etiqueta, ayuda, valor, alBuscar }: Props) {
  const [texto, setTexto] = useState(valor)

  useEffect(() => {
    if (texto.trim() === valor.trim()) return
    const espera = setTimeout(() => alBuscar(texto.trim()), ESPERA_MS)
    return () => clearTimeout(espera)
  }, [texto, valor, alBuscar])

  return (
    <div className="relative">
      <label htmlFor="buscador-rapido" className="sr-only">{etiqueta}</label>
      <svg aria-hidden="true" viewBox="0 0 20 20" fill="none" stroke="currentColor" strokeWidth="2"
        className="pointer-events-none absolute top-1/2 left-3.5 h-5 w-5 -translate-y-1/2 text-slate-500">
        <circle cx="9" cy="9" r="6" />
        <path d="M14 14l4 4" strokeLinecap="round" />
      </svg>
      <input id="buscador-rapido" type="search" value={texto} placeholder={ayuda} autoComplete="off"
        onChange={(evento) => setTexto(evento.target.value)}
        className="block min-h-12 w-full rounded-xl border border-slate-300 bg-white py-3 pr-4 pl-11 text-base text-slate-900 shadow-sm placeholder:text-slate-500 focus:border-uce-azul focus:outline-none focus:ring-2 focus:ring-uce-azul/20" />
    </div>
  )
}
