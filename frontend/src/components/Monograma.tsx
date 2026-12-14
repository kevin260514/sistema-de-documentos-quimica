/**
 * Marca del sistema con los colores del escudo de la UCE: aro dorado sobre azul institucional. Si la Facultad
 * autoriza el uso del escudo oficial, se reemplaza solo este componente.
 */
export function Monograma({ tamano = 40 }: { tamano?: number }) {
  return (
    <svg width={tamano} height={tamano} viewBox="0 0 48 48" aria-hidden="true" focusable="false">
      <circle cx="24" cy="24" r="23" fill="#b38a2e" />
      <circle cx="24" cy="24" r="20.5" fill="#1d4f9e" />
      <circle cx="24" cy="24" r="17.5" fill="none" stroke="#e9dcb4" strokeWidth="0.8" />
      <text x="24" y="29.5" textAnchor="middle" fill="#ffffff" fontFamily="'Source Serif 4 Variable', Georgia, serif"
        fontSize="15" fontWeight="600" letterSpacing="0.5">FQ</text>
    </svg>
  )
}
