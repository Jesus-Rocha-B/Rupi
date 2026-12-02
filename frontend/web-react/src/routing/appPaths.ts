/**
 * Rutas legibles de la aplicación del estudiante.
 *
 * Esquema (la raíz redirige a /inicio):
 *   /                                   → redirige a /inicio
 *   /mi-camino                          → Mi Camino
 *   /mi-camino/:routeId                 → mapa de esa ruta
 *   /mi-camino/:routeId/parada/:nodeId  → lección de esa parada
 *   /perfil/:alias                      → perfil del usuario (alias = nombre de usuario normalizado)
 *   /inicio, /explorar, /perfil, /repaso, /reto-diario → pantallas sueltas
 *   /login                              → inicio de sesión (sin sesión, cualquier otra ruta termina aquí)
 *
 * Los ids son los versionRouteId / node.id de la API (UUID), así que no chocan entre sí.
 * `/admin` y `/practica/lab14` se resuelven en main.tsx antes de llegar aquí.
 */

export type AppPathView = 'inicio' | 'camino' | 'explorar' | 'perfil' | 'leccion' | 'repaso' | 'reto-diario' | 'login'

export interface ParsedAppPath {
  view: AppPathView
  routeId: string
  nodeId: string
  /** Solo en la vista perfil: el alias que trae la URL ('' en /perfil). */
  alias?: string
}

const MAX_ALIAS_LENGTH = 30

/**
 * Alias legible para la URL: "Ana Gómez_2" → "ana-gomez-2".
 * Misma lógica que RouteSlugs.normalizeAlias del backend: minúsculas, sin tildes, todo lo demás pasa a guion,
 * sin guiones en los extremos y como máximo 30 caracteres.
 */
export function slugifyAlias(text: string | null | undefined): string {
  if (!text) return ''
  const slug = text
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
  return slug.length > MAX_ALIAS_LENGTH ? slug.slice(0, MAX_ALIAS_LENGTH).replace(/-+$/, '') : slug
}

const STANDALONE_VIEWS: Record<string, AppPathView> = {
  inicio: 'inicio',
  explorar: 'explorar',
  perfil: 'perfil',
  repaso: 'repaso',
  'reto-diario': 'reto-diario',
  login: 'login',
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

  if (first === 'perfil') {
    if (rest.length === 0) return { view: 'perfil', routeId: '', nodeId: '', alias: '' }
    if (rest.length === 1 && rest[0]) return { view: 'perfil', routeId: '', nodeId: '', alias: rest[0] }
    return null
  }

  if (rest.length === 0 && STANDALONE_VIEWS[first]) {
    return { view: STANDALONE_VIEWS[first], routeId: '', nodeId: '' }
  }

  return null
}

/**
 * Construye la ruta del navegador para una vista. Sin ruta, Mi Camino queda en /mi-camino.
 * En la vista perfil el segundo argumento es el alias: buildAppPath('perfil', 'ana-gomez') → /perfil/ana-gomez.
 */
export function buildAppPath(view: AppPathView, routeId = '', nodeId = ''): string {
  if (view === 'perfil') return routeId ? `/perfil/${encodeURIComponent(routeId)}` : '/perfil'
  if (view === 'camino') return routeId ? `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}` : `/${CAMINO_ROOT}`
  if (view === 'leccion') {
    if (!routeId) return `/${CAMINO_ROOT}`
    if (!nodeId) return `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}`
    return `/${CAMINO_ROOT}/${encodeURIComponent(routeId)}/parada/${encodeURIComponent(nodeId)}`
  }
  return `/${view}`
}

const RETURN_BASE = 'http://rupi.invalid'

/**
 * Ruta a la que se vuelve después de iniciar sesión. Solo acepta rutas internas de la app que parseAppPath
 * reconoce (nunca /login): empieza con una sola "/", sin "\" ni caracteres de control, y al resolverla no sale
 * del propio sitio (descarta //otro.sitio, https:..., javascript:...). Devuelve null si no sirve.
 */
export function sanitizeReturnPath(raw: string | null | undefined): string | null {
  if (!raw || raw[0] !== '/' || raw.startsWith('//')) return null
  if (raw.includes('\\') || [...raw].some(ch => ch.charCodeAt(0) < 32 || ch.charCodeAt(0) === 127)) return null
  let url: URL
  try {
    url = new URL(raw, RETURN_BASE)
  } catch {
    return null
  }
  if (url.origin !== RETURN_BASE) return null
  const parsed = parseAppPath(url.pathname)
  if (!parsed || parsed.view === 'login') return null
  return `${url.pathname}${url.search}${url.hash}`
}
