/**
 * Qué ruta escribir en /mi-camino/<ref> mientras Mi Camino carga o cambia de roadmap.
 *
 * Al cambiar de pestaña de área, resetView deja routeId = '' y selectedRoute = null hasta que llega la ruta nueva.
 * Antes eso escribía /mi-camino (sin slug) durante toda la carga y, con cambios rápidos o una carga lenta o fallida,
 * la URL se quedaba sin la ruta que se estaba viendo.
 */
export interface CaminoRefInput {
  /** Ruta pedida explícitamente (UUID o slug de la URL, un código de clase, Explorar); '' si se elige por área. */
  routeId: string
  /** Ruta cargada en pantalla, o null mientras carga. */
  route: { versionRouteId: string; slug?: string | null } | null
  loading: boolean
  /** La carga falló por red: no hay ruta nueva, pero tampoco se sabe que no exista. */
  failed: boolean
  /** Última ref que correspondía a una ruta realmente cargada. */
  stableRef: string
}

export interface CaminoRefDecision {
  ref: string
  /** true cuando la ref describe lo que de verdad se muestra (y puede guardarse como la nueva ref estable). */
  stable: boolean
}

export function decideCaminoRef({ routeId, route, loading, failed, stableRef }: CaminoRefInput): CaminoRefDecision {
  const shown = route && (!routeId || route.versionRouteId === routeId || route.slug === routeId) ? route : null
  // Ruta cargada: la URL usa su slug legible (el UUID sigue funcionando si no tiene slug).
  if (shown) return { ref: shown.slug || routeId || shown.versionRouteId, stable: true }
  // Ruta pedida explícitamente: se conserva tal cual mientras carga (y si no existe, se ve su error con esa URL).
  if (routeId) return { ref: routeId, stable: false }
  // Cambio de área en curso o fallo de red: se queda la última ruta estable en vez de /mi-camino.
  if (loading || failed) return { ref: stableRef, stable: false }
  // Terminó y no hay ruta para esa área ("Ruta en preparación"): /mi-camino es correcto.
  return { ref: '', stable: true }
}

/** Contador de peticiones: solo la última puede aplicar su respuesta (una tardía nunca pisa a la más reciente). */
export interface LatestGate {
  next(): number
  isCurrent(token: number): boolean
}

export function createLatestGate(): LatestGate {
  let latest = 0
  return {
    next: () => ++latest,
    isCurrent: token => token === latest,
  }
}

export function isAbortError(error: unknown): boolean {
  return error instanceof DOMException
    ? error.name === 'AbortError'
    : typeof error === 'object' && error !== null && (error as { name?: unknown }).name === 'AbortError'
}
