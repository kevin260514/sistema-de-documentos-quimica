import { FACULTAD } from '../institucion'

const IMAGEN = '/escudo-fiq.webp'

/** Escudo de la Facultad. La imagen ya viene recortada en círculo, con el fondo transparente. */
export function Escudo({ tamano = 40, decorativo = false }: { tamano?: number; decorativo?: boolean }) {
  return (
    <img src={IMAGEN} width={tamano} height={tamano} alt={decorativo ? '' : `Escudo de la ${FACULTAD}`}
      className="shrink-0 rounded-full" />
  )
}

/**
 * El escudo grande y difuminado detrás del contenido, fijo al desplazarse. Va en el contenedor de la página: los
 * elementos sin posición quedan encima, así que no tapa nada ni recibe clics.
 */
export function MarcaAgua({ className = '' }: { className?: string }) {
  return (
    <div aria-hidden="true" className={`pointer-events-none fixed inset-0 -z-10 flex items-center justify-center overflow-hidden ${className}`}>
      <img src={IMAGEN} alt="" className="aspect-square w-[min(80vh,90vw,720px)] opacity-[0.13] blur-[1px] saturate-[0.9]" />
    </div>
  )
}
