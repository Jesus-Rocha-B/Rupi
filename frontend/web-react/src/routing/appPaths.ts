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
 *   /eventos/:codigo                    → un evento de Rupi (p. ej. /eventos/reto-de-los-incas); /eventos los lista
 *   /login                              → inicio de sesión (sin sesión, cualquier otra ruta termina aquí)
 *   /panel-docente                      → panel de autoría del docente
 *   /panel-docente/:roadmap/reportes[/:pestaña] → reportes del roadmap elegido en el panel (calificaciones, refuerzo o tutor; sin pestaña: resultados)
 *   /panel-docente/reportes[/:pestaña]  → enlaces antiguos sin roadmap: se pide elegirlo desde el panel
 *   /panel-docente/:ruta/ver-estudiante → vista de estudiante del docente (ruta = slug o versionRouteId)
 *   /panel-docente/:ruta/ver-estudiante/parada/:nodeId → una parada en esa vista
 *   /:slugDelRoadmap/edit               → edición de un roadmap del docente (slug, o routeId si el slug está reservado)
 *
 * Los nombres de primer nivel de la app (mi-camino, perfil, repaso, …) quedan reservados: /perfil/edit sigue siendo
 * el perfil con alias «edit», nunca la edición de un roadmap llamado «perfil».
 *
 * Los ids son los versionRouteId / node.id de la API (UUID), así que no chocan entre sí.
 * `/admin` y `/practica/lab14` se resuelven en main.tsx antes de llegar aquí.
 */

export type AppPathView =
  | 'inicio' | 'camino' | 'explorar' | 'perfil' | 'leccion' | 'repaso' | 'reto-diario' | 'eventos' | 'login' | 'register'
  | 'panel-docente' | 'editar-roadmap' | 'reportes-docente' | 'vista-docente'

export interface ParsedAppPath {
  view: AppPathView
  routeId: string
  nodeId: string
  /** Solo en la vista perfil: el alias que trae la URL ('' en /perfil). */
  alias?: string
  /** Solo en el reto diario: la fecha tal como viene en la URL ('' en /reto-diario). Se valida con normalizeChallengeDate. */
  date?: string
  /** Solo en el repaso: el slug de la parada ('' en /repaso). */
  slug?: string
  /** Solo en eventos: el código del evento ('' en /eventos, la lista). */
  event?: string
  /** Solo en los reportes del docente: la pestaña tal como va en la URL ('' = resultados). */
  tab?: string
}

/** Pestañas de los reportes del docente y su segmento en /panel-docente/reportes/<segmento>. */
export const TEACHER_REPORT_TABS = { results: '', grades: 'calificaciones', support: 'refuerzo', tutor: 'tutor' } as const
export type TeacherReportTab = keyof typeof TEACHER_REPORT_TABS

/** Segmento de la URL → pestaña; uno desconocido abre resultados. */
export function teacherReportTabFromSegment(segment: string | null | undefined): TeacherReportTab {
  const found = (Object.keys(TEACHER_REPORT_TABS) as TeacherReportTab[]).find(tab => TEACHER_REPORT_TABS[tab] === (segment ?? ''))
  return found ?? 'results'
}

const MAX_ALIAS_LENGTH = 30
const MAX_NODE_SLUG_LENGTH = 60

function slugify(text: string | null | undefined, maxLength: number): string {
  if (!text) return ''
  const slug = text
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
  return slug.length > maxLength ? slug.slice(0, maxLength).replace(/-+$/, '') : slug
}

/**
 * Alias legible para la URL: "Ana Gómez_2" → "ana-gomez-2".
 * Misma lógica que RouteSlugs.normalizeAlias del backend: minúsculas, sin tildes, todo lo demás pasa a guion,
 * sin guiones en los extremos y como máximo 30 caracteres.
 */
export function slugifyAlias(text: string | null | undefined): string {
  return slugify(text, MAX_ALIAS_LENGTH)
}

/** Slug de una parada para /repaso/<slug>: "Parada 1: Números mágicos" → "numeros-magicos". Sin título: parada-<n>. */
export function nodeSlug(title: string | null | undefined, sequence: number): string {
  const withoutPrefix = (title ?? '').replace(/^\s*parada\s*\d+\s*[:.\-–—]?\s*/i, '')
  return slugify(withoutPrefix, MAX_NODE_SLUG_LENGTH) || `parada-${sequence}`
}

/**
 * Slugs de todas las paradas de una ruta (id → slug), en el orden de las paradas: si dos dan el mismo slug,
 * la segunda y siguientes llevan -2, -3...
 */
export function buildNodeSlugs(nodes: ReadonlyArray<{ id: string; title: string; sequence: number }>): Map<string, string> {
  const result = new Map<string, string>()
  const used = new Set<string>()
  for (const node of [...nodes].sort((a, b) => a.sequence - b.sequence)) {
    const base = nodeSlug(node.title, node.sequence)
    let slug = base
    for (let n = 2; used.has(slug); n++) slug = `${base}-${n}`
    used.add(slug)
    result.set(node.id, slug)
  }
  return result
}

/**
 * Fecha del reto en la URL, formato D-M-YYYY sin ceros a la izquierda ("2-12-2026").
 * Acepta también "02-12-2026"; devuelve null si no es una fecha real (31-2-2026, 0-1-2026, texto).
 */
export function normalizeChallengeDate(raw: string | null | undefined): string | null {
  const match = /^(\d{1,2})-(\d{1,2})-(\d{4})$/.exec(raw ?? '')
  if (!match) return null
  const [day, month, year] = [Number(match[1]), Number(match[2]), Number(match[3])]
  if (month < 1 || month > 12 || day < 1) return null
  const daysInMonth = new Date(Date.UTC(year, month, 0)).getUTCDate()
  if (day > daysInMonth) return null
  return `${day}-${month}-${year}`
}

/** "2026-12-02" (fecha que envía la API) → "2-12-2026". Si no trae una fecha válida, usa la fecha local de hoy. */
export function challengeDateFromIso(iso: string | null | undefined, today: Date = new Date()): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso ?? '')
  const fromApi = match ? normalizeChallengeDate(`${match[3]}-${match[2]}-${match[1]}`) : null
  return fromApi ?? `${today.getDate()}-${today.getMonth() + 1}-${today.getFullYear()}`
}

const STANDALONE_VIEWS: Record<string, AppPathView> = {
  inicio: 'inicio',
  explorar: 'explorar',
  perfil: 'perfil',
  repaso: 'repaso',
  'reto-diario': 'reto-diario',
  eventos: 'eventos',
  login: 'login',
  register: 'register',
  'panel-docente': 'panel-docente',
}

const CAMINO_ROOT = 'mi-camino'
const EDIT_SEGMENT = 'edit'
const TEACHER_ROOT = 'panel-docente'
const REPORTS_SEGMENT = 'reportes'
const PREVIEW_SEGMENT = 'ver-estudiante'

/** Primer nivel de la URL que usa la app: un roadmap con ese slug se edita por su routeId. */
const RESERVED_ROOTS = new Set([CAMINO_ROOT, 'admin', 'practica', ...Object.keys(STANDALONE_VIEWS)])

export function isReservedRootSegment(segment: string): boolean {
  return RESERVED_ROOTS.has(segment)
}

/** Lo que va en /<ref>/edit: el slug del roadmap o, si no tiene o está reservado, su routeId. */
export function teacherEditRef(route: { routeId: string; slug?: string | null }): string {
  return route.slug && !isReservedRootSegment(route.slug) ? route.slug : route.routeId
}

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

  if (first === 'reto-diario') {
    if (rest.length === 0) return { view: 'reto-diario', routeId: '', nodeId: '', date: '' }
    if (rest.length === 1 && rest[0]) return { view: 'reto-diario', routeId: '', nodeId: '', date: rest[0] }
    return null
  }

  if (first === 'repaso') {
    if (rest.length === 0) return { view: 'repaso', routeId: '', nodeId: '', slug: '' }
    if (rest.length === 1 && rest[0]) return { view: 'repaso', routeId: '', nodeId: '', slug: rest[0] }
    return null
  }

  if (first === 'eventos') {
    if (rest.length === 0) return { view: 'eventos', routeId: '', nodeId: '', event: '' }
    if (rest.length === 1 && rest[0]) return { view: 'eventos', routeId: '', nodeId: '', event: rest[0] }
    return null
  }

  if (first === TEACHER_ROOT && rest.length > 0) {
    // Vista de estudiante del docente: /panel-docente/<ruta>/ver-estudiante[/parada/<nodeId>]
    if (rest[1] === PREVIEW_SEGMENT && rest[0]) {
      if (rest.length === 2) return { view: 'vista-docente', routeId: rest[0], nodeId: '' }
      if (rest.length === 4 && rest[2] === 'parada' && rest[3]) return { view: 'vista-docente', routeId: rest[0], nodeId: rest[3] }
      return null
    }
    // Reportes de un roadmap: /panel-docente/<roadmap>/reportes[/<pestaña>]
    if (rest[1] === REPORTS_SEGMENT && rest[0] && rest.length <= 3) {
      const tab = rest[2] ?? ''
      if (tab && !Object.values(TEACHER_REPORT_TABS).includes(tab as never)) return null
      return { view: 'reportes-docente', routeId: rest[0], nodeId: '', tab }
    }
    if (rest[0] === REPORTS_SEGMENT && rest.length <= 2) {
      const tab = rest[1] ?? ''
      if (tab && !Object.values(TEACHER_REPORT_TABS).includes(tab as never)) return null
      return { view: 'reportes-docente', routeId: '', nodeId: '', tab }
    }
    return null
  }

  if (rest.length === 0 && STANDALONE_VIEWS[first]) {
    return { view: STANDALONE_VIEWS[first], routeId: '', nodeId: '' }
  }

  // Edición de un roadmap del docente: /<slug o routeId>/edit, nunca con un nombre reservado.
  if (rest.length === 1 && rest[0] === EDIT_SEGMENT && !isReservedRootSegment(first)) {
    return { view: 'editar-roadmap', routeId: first, nodeId: '' }
  }

  return null
}

/**
 * Construye la ruta del navegador para una vista. Sin ruta, Mi Camino queda en /mi-camino.
 * En la vista perfil el segundo argumento es el alias: buildAppPath('perfil', 'ana-gomez') → /perfil/ana-gomez.
 */
export function buildAppPath(view: AppPathView, routeId = '', nodeId = ''): string {
  if (view === 'perfil') return routeId ? `/perfil/${encodeURIComponent(routeId)}` : '/perfil'
  // En el reto diario el segundo argumento es la fecha (D-M-YYYY) y en el repaso, el slug de la parada.
  if (view === 'reto-diario') return routeId ? `/reto-diario/${encodeURIComponent(routeId)}` : '/reto-diario'
  if (view === 'repaso') return routeId ? `/repaso/${encodeURIComponent(routeId)}` : '/repaso'
  // En eventos el segundo argumento es el código del evento; sin él, la lista.
  if (view === 'eventos') return routeId ? `/eventos/${encodeURIComponent(routeId)}` : '/eventos'
  // Edición del docente: el segundo argumento es el slug (o routeId) del roadmap; sin él, el panel.
  if (view === 'editar-roadmap') return routeId ? `/${encodeURIComponent(routeId)}/${EDIT_SEGMENT}` : '/panel-docente'
  // Reportes del docente: el segundo argumento es el roadmap (slug o id) y el tercero, el segmento de la pestaña ('' = resultados).
  if (view === 'reportes-docente') {
    const base = routeId ? `/${TEACHER_ROOT}/${encodeURIComponent(routeId)}/${REPORTS_SEGMENT}` : `/${TEACHER_ROOT}/${REPORTS_SEGMENT}`
    return nodeId ? `${base}/${encodeURIComponent(nodeId)}` : base
  }
  // Vista de estudiante del docente: ruta (slug o versionRouteId) y, si hay, la parada abierta.
  if (view === 'vista-docente') {
    if (!routeId) return `/${TEACHER_ROOT}`
    const base = `/${TEACHER_ROOT}/${encodeURIComponent(routeId)}/${PREVIEW_SEGMENT}`
    return nodeId ? `${base}/parada/${encodeURIComponent(nodeId)}` : base
  }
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
  if (!parsed || parsed.view === 'login' || parsed.view === 'register') return null
  return `${url.pathname}${url.search}${url.hash}`
}
