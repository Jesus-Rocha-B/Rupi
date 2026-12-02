import { useEffect, useRef, useState } from 'react'

/** Un esqueleto aparece solo si la carga dura más de esto (sin destellos en cargas rápidas)… */
export const SKELETON_DELAY_MS = 150
/** …y, una vez visible, se queda al menos esto para no parpadear. */
export const SKELETON_MIN_MS = 250

/**
 * true mientras debe verse el esqueleto de una carga: se enciende si `active` sigue en true tras `delay` ms y,
 * ya encendido, se apaga recién cuando `active` vuelve a false y pasaron al menos `minVisible` ms.
 * Cada cambio limpia su temporizador, así que varios cambios seguidos no dejan estados a medias.
 */
export function useDelayedVisibility(active: boolean, delay = SKELETON_DELAY_MS, minVisible = SKELETON_MIN_MS): boolean {
  const [visible, setVisible] = useState(false)
  const shownAt = useRef(0)
  useEffect(() => {
    if (active) {
      if (visible) return
      const timer = setTimeout(() => {
        shownAt.current = Date.now()
        setVisible(true)
      }, delay)
      return () => clearTimeout(timer)
    }
    if (!visible) return
    const remaining = minVisible - (Date.now() - shownAt.current)
    const timer = setTimeout(() => setVisible(false), Math.max(0, remaining))
    return () => clearTimeout(timer)
  }, [active, visible, delay, minVisible])
  return visible
}
