/**
 * Rutas legibles de la aplicación del estudiante.
 *
 * Esquema (la raíz redirige a /inicio):
 *   /                                   → redirige a /inicio
 *   /mi-camino                          → Mi Camino
 *   /mi-camino/:routeId                 → mapa de esa ruta
 *   /mi-camino/:routeId/parada/:nodeId  → lección de esa parada
 *   /inicio, /explorar, /perfil, /repaso, /reto-diario → pantallas sueltas
 *
 * Los ids son los versionRouteId / node.id de la API (UUID), así que no chocan entre sí.
 * `/admin` y `/practica/lab14` se resuelven en main.tsx antes de llegar aquí.
 */

export type AppPathView = 'inicio' | 'camino' | 'explorar' | 'perfil' | 'leccion' | 'repaso' | 'reto-diario'

export interface ParsedAppPath {
  view: AppPathView
  routeId: string
  nodeId: string
}

const STANDALONE_VIEWS: Record<string, AppPathView> = {
  inicio: 'inicio',
  explorar: 'explorar',
  perfil: 'perfil',
  repaso: 'repaso',
  'reto-diario': 'reto-diario',
}

const CAMINO_ROOT = 'mi-camino'

function safeDecode(segment: string): string {
  try {
    return decodeURIComponent(segment)
  } catch {
    return segment
  }
}

/** Convierte una ruta del navegador en una vista de la app. Devuelve null si no es una ruta conocida. */
export function parseAppPath(pathname: string): ParsedAppPath | null {
  const parts = pathname.split('/').filter(Boolean).map(safeDecode)

  if (parts.length === 0) return { view: 'inicio', routeId: '', nodeId: '' }

  const [first, ...rest] = parts

  if (first === CAMINO_ROOT) {
    if (rest.length === 0) return { view: 'camino', routeId: '', nodeId: '' }
    if (rest.length === 1 && rest[0]) return { view: 'camino', routeId: rest[0], nodeId: '' }
    if (rest.length === 3 && rest[0] && rest[1] === 'parada' && rest[2]) {
      return { view: 'leccion', routeId: rest[0], nodeId: rest[2] }
    }
    return null
  }

  if (rest.length === 0 && STANDALONE_VIEWS[first]) {
    return { view: STANDALONE_VIEWS[first], routeId: '', nodeId: '' }
  }

  return null
}

/** Construye la ruta del navegador para una vista. Sin ruta, Mi Camino queda en /mi-camino. */
export function buildAppPath(view: AppPathView, routeId = '', nodeId = ''): string {
  if (view === 'camino') return routeId ? `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}` : `/${CAMINO_ROOT}`
  if (view === 'leccion') {
    if (!routeId) return `/${CAMINO_ROOT}`
    if (!nodeId) return `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}`
    return `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}/parada/${encodeURIComponent(nodeId)}`
  }
  return `/${view}`
}
