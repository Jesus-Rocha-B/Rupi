/**
 * Rutas legibles de la consola de administración (/admin).
 *
 * Esquema:
 *   /admin                              -> /admin/usuarios/cuentas (o la primera sección permitida)
 *   /admin/usuarios                     -> /admin/usuarios/cuentas
 *   /admin/usuarios/cuentas             -> gestión de cuentas
 *   /admin/usuarios/cuentas/:usuario    -> detalle de esa cuenta (por usuario, no por id numérico)
 *   /admin/usuarios/roles               -> roles y permisos
 *   /admin/usuarios/sesiones            -> sesiones activas
 *   /admin/usuarios/bloqueo             -> bloqueo por intentos
 *   /admin/usuarios/2fa                 -> doble factor (2FA)
 *   /admin/catalogo                     -> catálogo curricular MINEDU
 *   /admin/moderacion                   -> /admin/moderacion/reglas
 *   /admin/moderacion/reglas            -> reglas de lenguaje
 *   /admin/moderacion/pruebas           -> pruebas de respuestas
 *   /admin/moderacion/instrucciones     -> seguridad de instrucciones
 *   /admin/moderacion/anti-acoso        -> filtro anti-acoso
 *   /admin/moderacion/historial         -> historial de cambios
 *   /admin/moderacion/interacciones     -> historial IA
 *   /admin/monitoreo                    -> /admin/monitoreo/salud
 *   /admin/monitoreo/salud              -> salud del sistema
 *   /admin/monitoreo/uptime             -> tablero de uptime
 *   /admin/monitoreo/sincronizacion     -> sincronización web/móvil
 *   /admin/monitoreo/respaldos          -> respaldos automáticos
 */

export type AdminSectionId =
  | 'cuentas'
  | 'roles'
  | 'sesiones'
  | 'acceso'
  | '2fa'
  | 'catalogo'
  | 'moderacion'
  | 'salud'
  | 'tablero'
  | 'sincronizacion'
  | 'respaldos'

export type AdminModerationTab = 'rules' | 'tests' | 'prompts' | 'bullying' | 'history' | 'interactions'

export interface ParsedAdminPath {
  section: AdminSectionId
  moderationTab: AdminModerationTab
  accountUsername: string | null
}

const USUARIOS_SEGMENTS: Record<string, AdminSectionId> = {
  cuentas: 'cuentas',
  roles: 'roles',
  sesiones: 'sesiones',
  bloqueo: 'acceso',
  acceso: 'acceso',
  '2fa': '2fa',
}

const MODERATION_SEGMENTS: Record<string, AdminModerationTab> = {
  reglas: 'rules',
  pruebas: 'tests',
  instrucciones: 'prompts',
  'anti-acoso': 'bullying',
  historial: 'history',
  interacciones: 'interactions',
}

const MODERATION_TO_SEGMENT: Record<AdminModerationTab, string> = {
  rules: 'reglas',
  tests: 'pruebas',
  prompts: 'instrucciones',
  bullying: 'anti-acoso',
  history: 'historial',
  interactions: 'interacciones',
}

const MONITOREO_SEGMENTS: Record<string, AdminSectionId> = {
  salud: 'salud',
  uptime: 'tablero',
  tablero: 'tablero',
  sincronizacion: 'sincronizacion',
  respaldos: 'respaldos',
}

function safeDecode(segment: string): string {
  try {
    return decodeURIComponent(segment)
  } catch {
    return segment
  }
}

export function parseAdminPath(pathname: string): ParsedAdminPath | null {
  const parts = pathname.split('/').filter(Boolean).map(safeDecode)
  if (parts[0] !== 'admin') return null

  const rest = parts.slice(1)
  if (rest.length === 0) {
    return { section: 'cuentas', moderationTab: 'rules', accountUsername: null }
  }

  const [group, sub, detail] = rest

  if (group === 'usuarios') {
    if (rest.length === 1) {
      return { section: 'cuentas', moderationTab: 'rules', accountUsername: null }
    }
    const sec = USUARIOS_SEGMENTS[sub]
    if (!sec) return null
    if (sec === 'cuentas' && rest.length === 3 && detail) {
      return { section: 'cuentas', moderationTab: 'rules', accountUsername: detail }
    }
    if (rest.length === 2) {
      return { section: sec, moderationTab: 'rules', accountUsername: null }
    }
    return null
  }

  if (group === 'catalogo' && rest.length === 1) {
    return { section: 'catalogo', moderationTab: 'rules', accountUsername: null }
  }

  if (group === 'moderacion') {
    if (rest.length === 1) {
      return { section: 'moderacion', moderationTab: 'rules', accountUsername: null }
    }
    const tab = MODERATION_SEGMENTS[sub]
    if (rest.length === 2 && tab) {
      return { section: 'moderacion', moderationTab: tab, accountUsername: null }
    }
    return null
  }

  if (group === 'monitoreo') {
    if (rest.length === 1) {
      return { section: 'salud', moderationTab: 'rules', accountUsername: null }
    }
    const sec = MONITOREO_SEGMENTS[sub]
    if (rest.length === 2 && sec) {
      return { section: sec, moderationTab: 'rules', accountUsername: null }
    }
    return null
  }

  return null
}

export function buildAdminPath(
  section: AdminSectionId,
  options?: { moderationTab?: AdminModerationTab; accountUsername?: string | null },
): string {
  switch (section) {
    case 'cuentas': {
      const user = options?.accountUsername?.trim()
      return user ? `/admin/usuarios/cuentas/${encodeURIComponent(user)}` : '/admin/usuarios/cuentas'
    }
    case 'roles':
      return '/admin/usuarios/roles'
    case 'sesiones':
      return '/admin/usuarios/sesiones'
    case 'acceso':
      return '/admin/usuarios/bloqueo'
    case '2fa':
      return '/admin/usuarios/2fa'
    case 'catalogo':
      return '/admin/catalogo'
    case 'moderacion': {
      const tab = options?.moderationTab ?? 'rules'
      return `/admin/moderacion/${MODERATION_TO_SEGMENT[tab]}`
    }
    case 'salud':
      return '/admin/monitoreo/salud'
    case 'tablero':
      return '/admin/monitoreo/uptime'
    case 'sincronizacion':
      return '/admin/monitoreo/sincronizacion'
    case 'respaldos':
      return '/admin/monitoreo/respaldos'
  }
}
