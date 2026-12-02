import { httpRequest } from './http'
// Consola de administración: habla solo con la API Django (/api/admin/v1), nunca con Spring Boot.
const ADMIN_BASE = `${import.meta.env.VITE_ADMIN_API_BASE_URL || ''}/api/admin/v1`

export class AdminApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
    this.name = 'AdminApiError'
  }
}

export type AccountState = 'INVITADO' | 'ACTIVO' | 'BLOQUEADO' | 'DESHABILITADO'
export type SessionClient = 'WEB_ADMIN' | 'WEB_USUARIO' | 'MOVIL'

export interface Administrator {
  id: string
  usuario: string
  nombre: string
  permisos: string[]
}

export interface LanguageConfig { extras: Record<string, string[]>; alternativas: Record<string, string> }
export interface LanguageState {
  configuracion: LanguageConfig; revision: number; numero: number; borradores: { numero: number; revision: number }[]; versionPublicada: number; probada: boolean
  reglas: { codigo: string; nombre: string; descripcion: string }[]
  alternativas: string[]; casos: { nombre: string; texto: string }[]
  historial: { version: number; fecha: string; autor: string }[]
}
export interface LanguageDecision { permitida: boolean; reglas: string[]; alternativa: string | null; metodo: string; aviso: string }
export const fetchLanguageRules = (numero = 1, signal?: AbortSignal) => request<LanguageState>(`moderacion/reglas?numero=${numero}`, { signal })
export const saveLanguageRules = (numero: number | null, revision: number, configuracion: LanguageConfig) => request<LanguageState>('moderacion/reglas', { method: 'PUT', body: JSON.stringify(numero === null ? { nuevo: true, configuracion } : { numero, revision, configuracion }) })
export const evaluateLanguage = (numero: number, revision: number, texto: string) => post<LanguageDecision>('moderacion/evaluar', { numero, revision, texto })
export const testLanguageRules = (numero: number, revision: number) => post<{ estado: LanguageState; resultados: { caso: string; correcto: boolean }[] }>('moderacion/probar', { numero, revision })
export const publishLanguageRules = (numero: number, revision: number) => post<LanguageState>('moderacion/publicar', { numero, revision })
export interface PromptDecision { permitida: boolean; categoria: string | null; capas: string[]; aviso: string }
export const evaluatePrompt = (texto: string) => post<PromptDecision>('moderacion/validar-instrucciones', { texto })

export interface AccountSummary {
  id: string
  usuario: string
  nombre: string | null
  apellido: string | null
  nombrePreferido: string | null
  correo: string | null
  /** false si el rol no tiene `cuentas.datos_personales`: el correo llega enmascarado. */
  datosCompletos: boolean
  estado: AccountState
  bloqueada: boolean
  bloqueadoHasta: string | null
  /** HU-58: se bloqueó sola por intentos fallidos; termina en bloqueadoHasta o al desbloquearla. */
  bloqueoAutomatico?: boolean
  roles: string[]
  creadoEn: string | null
  desactivadoEn: string | null
  sesionActiva: { cliente: SessionClient; desde: string | null; actividad: string | null } | null
}

export interface AuditEntry {
  accion: string
  resultado: string
  fecha: string | null
  actor: string | null
}

export interface AccountDetail extends AccountSummary {
  ultimoIngreso: string | null
  claveCambiadaEn: string | null
  /** Fallos de ingreso en los últimos 15 minutos (Spring frena 5 minutos tras 5 seguidos). */
  intentosFallidos: number
  historial: AuditEntry[]
  claveTemporal?: string
  correoNotificado?: boolean
  correoDestino?: string | null
}

export interface AccountPage {
  items: AccountSummary[]
  total: number
  pagina: number
  porPagina: number
}

export interface AccountFilters {
  q?: string
  rol?: string
  estado?: string
  pagina?: number
}

export interface NewAccount {
  usuario: string
  nombre: string
  apellido: string
  nombrePreferido?: string
  correo?: string
  rol: 'ESTUDIANTE' | 'DOCENTE'
}

export type AccountChanges = Partial<Pick<NewAccount, 'usuario' | 'nombre' | 'apellido' | 'nombrePreferido' | 'correo'>>

function assertSafeAdminPath(path: string): void {
  const lowered = path.toLowerCase()
  if (
    !path ||
    path.startsWith('/') ||
    lowered.startsWith('http://') ||
    lowered.startsWith('https://') ||
    path.includes('..') ||
    lowered.includes('%2e') ||
    path.includes('\\') ||
    /[\r\n]/.test(path)
  ) {
    throw new AdminApiError(400, 'Ruta administrativa inválida.')
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  assertSafeAdminPath(path)
  const baseHeaders: Record<string, string> = { 'X-Requested-With': 'XMLHttpRequest' }
  if (options.body) baseHeaders['Content-Type'] = 'application/json'
  const response = await httpRequest(`${ADMIN_BASE}/${path}`, {
    credentials: 'same-origin',
    redirect: 'error',
    ...options,
    headers: { ...baseHeaders, ...options.headers },
    signal: options.signal
      ? AbortSignal.any([options.signal, AbortSignal.timeout(15000)])
      : AbortSignal.timeout(15000),
  })
  if (!response.ok) {
    let message = `No se pudo completar la acción (${response.status}).`
    try {
      const data = await response.json()
      if (typeof data?.detail === 'string') message = data.detail
    } catch {
      // La respuesta no era JSON: se queda el mensaje general.
    }
    throw new AdminApiError(response.status, message)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

const post = <T>(path: string, body?: unknown) =>
  request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })

export const fetchAdminSession = (signal?: AbortSignal) => request<Administrator>('sesion', { signal })
export type AdminLoginOutcome =
  | { kind: 'authenticated'; admin: Administrator }
  | {
      kind: 'challenge'
      configured: boolean
      challenge: string
      username: string
      otpauthUri?: string
      secretBase32?: string
    }

export async function adminLogin(usuario: string, clave: string, codigo?: string): Promise<AdminLoginOutcome> {
  const payload = await request<Administrator | {
    requiere2fa: true
    configurado: boolean
    desafio: string
    usuario: string
    otpauthUri?: string
    secretoBase32?: string
  }>('sesion', { method: 'POST', body: JSON.stringify(codigo ? { usuario, clave, codigo } : { usuario, clave }) })
  if ('requiere2fa' in payload) {
    return {
      kind: 'challenge',
      configured: payload.configurado,
      challenge: payload.desafio,
      username: payload.usuario,
      otpauthUri: payload.otpauthUri,
      secretBase32: payload.secretoBase32,
    }
  }
  return { kind: 'authenticated', admin: payload }
}

export const verifyAdminTwoFactor = (desafio: string, codigo: string) =>
  post<Administrator>('sesion/2fa', { desafio, codigo })

export interface TeacherTwoFactorInit {
  yaConfigurado: boolean
  usuario: string
  desafio?: string
  otpauthUri?: string
  secretoBase32?: string
}

export const startTeacherTwoFactorSetup = (usuario: string, clave: string) =>
  post<TeacherTwoFactorInit>('2fa/docente/iniciar', { usuario, clave })

export const confirmTeacherTwoFactorSetup = (desafio: string, codigo: string) =>
  post<{ verificado: boolean; usuario: string }>('2fa/docente/confirmar', { desafio, codigo })

export interface OwnTwoFactorState {
  requerido: boolean
  verificado: boolean
  activadoEn: string | null
  actualizadoEn: string | null
  secretoBase32?: string
  otpauthUri?: string
}

export interface TwoFactorAccountRow {
  id: string
  usuario: string
  nombre: string
  estadoCuenta: AccountState
  roles: string[]
  verificado: boolean
  pendienteQr: boolean
  activadoEn: string | null
}

export interface TwoFactorOverview {
  propio: OwnTwoFactorState
  puedeGestionar: boolean
  cuentas: TwoFactorAccountRow[]
}

export interface TwoFactorResetResult {
  cuentaId: string
  usuario: string
  verificado: boolean
  pendienteQr: boolean
  secretoBase32: string
  otpauthUri: string
}

export const fetchTwoFactorOverview = (signal?: AbortSignal) => request<TwoFactorOverview>('seguridad/2fa', { signal })
export const rotateMyTwoFactor = () => post<OwnTwoFactorState>('seguridad/2fa/mi-rotacion')
export const confirmMyTwoFactor = (codigo: string) => post<OwnTwoFactorState>('seguridad/2fa/mi-confirmacion', { codigo })
export const resetAccountTwoFactor = (accountId: string) =>
  post<TwoFactorResetResult>(`seguridad/2fa/cuentas/${encodeURIComponent(accountId)}/reiniciar`)

export const adminLogout = () => request<void>('sesion', { method: 'DELETE' })

export function fetchAccounts(filters: AccountFilters, signal?: AbortSignal) {
  const params = new URLSearchParams()
  if (filters.q?.trim()) params.set('q', filters.q.trim())
  if (filters.rol) params.set('rol', filters.rol)
  if (filters.estado) params.set('estado', filters.estado)
  if (filters.pagina && filters.pagina > 1) params.set('pagina', String(filters.pagina))
  const query = params.toString()
  return request<AccountPage>(`cuentas${query ? `?${query}` : ''}`, { signal })
}

export const fetchAccount = (id: string, signal?: AbortSignal) =>
  request<AccountDetail>(`cuentas/${encodeURIComponent(id)}`, { signal })
export const createAccount = (account: NewAccount) => post<AccountDetail>('cuentas', account)
export const updateAccount = (id: string, changes: AccountChanges) =>
  request<AccountDetail>(`cuentas/${encodeURIComponent(id)}`, { method: 'PATCH', body: JSON.stringify(changes) })
export const deactivateAccount = (id: string) => post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/baja`)
export const reactivateAccount = (id: string) => post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/reactivar`)

export interface RoleInfo {
  codigo: string
  nombre: string
  descripcion: string | null
  permisos: string[]
  consola: boolean
  cuentas: number
}

export interface RoleCatalog {
  roles: RoleInfo[]
  permisos: { codigo: string; descripcion: string | null }[]
}

export const fetchRoleCatalog = (signal?: AbortSignal) => request<RoleCatalog>('roles', { signal })
export const assignRoles = (id: string, roles: string[]) =>
  request<AccountDetail>(`cuentas/${encodeURIComponent(id)}/roles`, { method: 'PUT', body: JSON.stringify({ roles }) })

export interface ActiveSession {
  cuentaId: string
  usuario: string
  nombre: string
  roles: string[]
  cliente: SessionClient
  desde: string
  actividad: string
  expira: string
}

export interface ActiveSessions {
  totales: Record<SessionClient, number>
  items: ActiveSession[]
}

export const fetchActiveSessions = (client: SessionClient | '', signal?: AbortSignal) =>
  request<ActiveSessions>(`sesiones${client ? `?cliente=${client}` : ''}`, { signal })
export const closeAccountSession = (id: string) => post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/cerrar-sesion`)

/** Sin `clave`, la API genera una temporal y la devuelve en `claveTemporal`. */
export const resetPassword = (id: string, clave?: string) =>
  post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/clave`, clave ? { clave } : {})
export const lockAccount = (id: string) => post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/bloquear`)
export const unlockAccount = (id: string) => post<AccountDetail>(`cuentas/${encodeURIComponent(id)}/desbloquear`)

export type ServiceState = 'OK' | 'LENTO' | 'CAIDO' | 'SIN_CONFIGURAR'

export interface RouteTiming {
  route: string
  requests: number
  p50Ms: number
  p95Ms: number
  maxMs: number
  serverErrors: number
  lastAt: string
}

export interface RequestWindow {
  requests: number
  p50Ms: number
  p95Ms: number
  maxMs: number
  serverErrors: number
  perMinute: number
}

export interface ServiceHealth {
  clave: 'base' | 'api' | 'ia' | 'consola'
  nombre: string
  estado: ServiceState
  latenciaMs: number | null
  detalle: Record<string, unknown>
  peticiones?: { ventana: RequestWindow; total: number; rutasLentas: RouteTiming[] }
}

export interface HealthAlert {
  id: string
  nivel: 'CRITICA' | 'ADVERTENCIA'
  servicio: 'base' | 'api' | 'ia' | 'consola'
  titulo: string
  mensaje: string
  impacto?: string
  sugerencia?: string
}

export interface PlatformHealth {
  estado: 'OK' | 'ATENCION' | 'FALLA'
  revisadoEn: string
  umbrales: {
    latenciaLentaMs: number
    p95LentoMs: number
    erroresAlerta: number
    cpuAlertaPercent?: number
    cpuCriticaPercent?: number
    memoriaAlertaPercent?: number
    memoriaCriticaPercent?: number
  }
  alertas: HealthAlert[]
  servicios: ServiceHealth[]
}

export const fetchPlatformHealth = (signal?: AbortSignal) => request<PlatformHealth>('salud', { signal })

export type IncidentSeverity = 'CRITICA' | 'ALTA' | 'MEDIA' | 'BAJA'
export type IncidentState = 'ABIERTO' | 'EN_ATENCION' | 'RESUELTO' | 'CERRADO'

export interface IncidentDto {
  id: string
  servicio: string
  categoria: string
  severidad: IncidentSeverity
  estado: IncidentState
  resumen: string
  detalleError?: string | null
  iniciadoEn: string
  resueltoEn?: string | null
  duracionSegundos?: number | null
  duracionTexto?: string | null
}

export interface AlertChannelsConfig {
  emailResponsable: string
  smsNumero: string | null
  webhookConfigurado: boolean
  autoreinicioHabilitado: boolean
}

export interface IncidentsResponse {
  incidentes: IncidentDto[]
  total: number
  abiertos: number
  canalesAlerta: AlertChannelsConfig
}

export interface TestAlertResponse {
  emailEnviado: boolean
  destinatarioEmail: string
  errorEmail?: string | null
  smsEnviado: boolean
  destinatarioSms?: string | null
  mensaje: string
}

export interface RestartServiceResponse {
  servicio: string
  accion: string
  exito: boolean
  tiempoMs: number
  mensaje: string
  puertos?: { puerto: number; abierto: boolean }[]
}

export const fetchIncidents = (params?: { estado?: string; limite?: number }, signal?: AbortSignal) => {
  const query = new URLSearchParams()
  if (params?.estado) query.set('estado', params.estado)
  if (params?.limite) query.set('limite', String(params.limite))
  const qs = query.toString()
  return request<IncidentsResponse>(`incidentes${qs ? `?${qs}` : ''}`, { signal })
}

export const resolveIncident = (incidentId: string, comentario?: string) =>
  request<{ id: string; servicio: string; estado: string; resueltoEn: string; mensaje: string }>(
    `incidentes/${incidentId}/resolver`,
    {
      method: 'POST',
      body: JSON.stringify({ comentario: comentario ?? '' }),
    }
  )

export const triggerMonitoringCycle = () =>
  request<{
    revisadoEn: string
    estadoGeneral: string
    servicios: ServiceHealth[]
    alertas: HealthAlert[]
    novedades: { servicio: string; evento: string; incidenteId?: string; autoreinicio?: string }[]
    accionesTomadas: { servicio: string; accion: string; exito: boolean; detalle?: string }[]
    incidentesAbiertos: IncidentDto[]
    totalIncidentesAbiertos: number
  }>('monitoreo/ciclo', {
    method: 'POST',
    body: JSON.stringify({}),
  })

export const testAlertChannels = () =>
  request<TestAlertResponse>('alertas/probar', {
    method: 'POST',
    body: JSON.stringify({}),
  })

export const restartService = (servicio: string, forzar: boolean = true) =>
  request<RestartServiceResponse>(`servicios/${servicio}/reiniciar`, {
    method: 'POST',
    body: JSON.stringify({ forzar }),
  })

// =====================================================================
// Tablero Centralizado de Arquitectura, Uptime y Errores (HU-48)
// =====================================================================

export interface ArchitectureSummary {
  uptime24h: number
  uptime7d: number
  uptime30d: number
  segundosCaida24h: number
  tiempoCaidaTexto24h: string
  totalErroresReportados: number
  errores24h: number
  incidentesAbiertos: number
  estadoServidor: 'OPERATIVO' | 'DEGRADADO' | 'CAIDO'
  slaCalidad: 'EXCELENTE' | 'BUENO' | 'EN_RIESGO'
  latenciaPromedioMs: number
}

export interface TimeSeriesPoint {
  etiqueta: string
  timestamp: string
  uptimePercent: number
  errores: number
  latenciaMs: number
}

export interface ErrorCategoryBreakdown {
  categoria: string
  cantidad: number
  porcentaje: number
  descripcion: string
  color: string
}

export interface ServerOutageRecord {
  id: string
  servidor: string
  tipoEvento: 'CAIDA' | 'DEGRADACION' | 'RECUPERACION'
  iniciadoEn: string
  restablecidoEn: string | null
  duracionSegundos: number | null
  duracionTexto: string
  motivo: string
  codigoError?: string | null
  impactoColegios: string
  registradoEn: string
}

export interface ArchitectureDashboardData {
  revisadoEn: string
  resumen: ArchitectureSummary
  serieTemporal24h: TimeSeriesPoint[]
  serieTemporal7d: TimeSeriesPoint[]
  desgloseErrores: ErrorCategoryBreakdown[]
  historialCaidas: ServerOutageRecord[]
  totalHistorialCaidas: number
}

export const fetchArchitectureDashboard = (signal?: AbortSignal) =>
  request<ArchitectureDashboardData>('tablero-arquitectura', { signal })

export const recordServerOutage = (data: {
  servidor?: string
  tipoEvento?: string
  motivo: string
  codigoError?: string
  impactoColegios?: string
  duracionSegundos?: number
}) =>
  request<ServerOutageRecord>('tablero-arquitectura/caidas', {
    method: 'POST',
    body: JSON.stringify(data),
  })

export interface SyncTrafficSummary {
  totalTrafico: number
  traficoWeb: number
  traficoMovil: number
  eventosAplicados: number
  eventosDuplicados: number
  eventosError: number
  discrepanciasDetectadas: number
  tasaExitoPercent: number
}

export interface SyncAlert {
  id: string
  nivel: 'CRITICA' | 'ADVERTENCIA'
  titulo: string
  mensaje: string
  impacto?: string
  sugerencia?: string
}

export interface SyncTrafficEvent {
  id: string
  usuarioId: string
  usuario: string
  nombre: string
  clienteTipo: 'WEB' | 'MOVIL'
  tipoEvento: string
  puntajeXp: number
  leccionesCompletadas: number
  estado: 'RECIBIDO' | 'APLICADO' | 'DUPLICADO' | 'RECHAZADO' | 'ERROR'
  codigoResultado: string | null
  discrepanciaDetectada: boolean
  recibidoEn: string
}

export interface SyncDeviceComparison {
  usuarioId: string
  usuario: string
  nombreCompleto: string
  puntajeBd: number
  leccionesBd: number
  reporteWeb: {
    puntajeXp: number
    lecciones: number
    fecha: string | null
  }
  reporteMovil: {
    puntajeXp: number
    lecciones: number
    fecha: string | null
  }
  estado: 'SINCRONIZADO' | 'DISCREPANCIA' | 'ALINEADO'
  diferenciaXp: number
  diferenciaLecciones: number
}

export interface SyncAuditData {
  revisadoEn: string
  resumen: SyncTrafficSummary
  alertas: SyncAlert[]
  comparaciones: SyncDeviceComparison[]
  eventosRecientes: SyncTrafficEvent[]
}

export const fetchSyncAudit = (signal?: AbortSignal) => request<SyncAuditData>('sincronizacion', { signal })

// Catálogo general de grados, áreas y competencias del MINEDU (HU-49)
export type CatalogState = 'BORRADOR' | 'ACTIVO' | 'RETIRADO'

export interface CatalogVersion {
  id: string
  etiqueta: string
  referencia: string | null
  vigenteDesde: string | null
  estado: CatalogState
}

export interface CurriculumCapacity {
  id: string
  orden: number
  nombre: string
}

export interface CurriculumCompetency {
  id: string
  codigo: string
  numeroCneb: number | null
  nombre: string
  descripcion: string | null
  /** Unidades del catálogo que desarrollan esta competencia. */
  unidades: number
  capacidades: CurriculumCapacity[]
}

export interface CurriculumArea {
  id: string
  codigo: string
  nombre: string
  orden: number | null
  unidades: number
  competencias: CurriculumCompetency[]
}

export interface CurriculumCatalog {
  versiones: CatalogVersion[]
  version: CatalogVersion | null
  /** false si la versión está RETIRADA: queda como registro. */
  editable: boolean
  grados: { id: string; numero: number; nombre: string }[]
  areas: CurriculumArea[]
  resumen: { grados: number; areas: number; competencias: number; capacidades: number }
}

export interface AreaInput {
  version: string
  codigo: string
  nombre: string
  orden: number | null
}

export interface CurriculumUnit { id: string; codigo: string; titulo: string; gradoId: string; areaId: string; grado: string; area: string; estado: string }
export interface CurriculumGoal { id: string; codigo: string; descripcion: string; competenciaId: string; competencia: string; tipo: 'META' | 'ESTANDAR'; revision: string; unidadesVinculadas: number; historial: { anterior: string | null; nueva: string; motivo: string; fecha: string; autor: string }[] }
export interface UnitGoals { competencias: { id: string; codigo: string; nombre: string }[]; registros: CurriculumGoal[]; editable: boolean }
export interface GoalInput { tipo: 'META' | 'ESTANDAR'; codigo: string; descripcion: string; competenciaId: string }
export const fetchCurriculumUnits = (version: string, signal?: AbortSignal) => request<CurriculumUnit[]>(`curriculo/unidades?version=${encodeURIComponent(version)}`, { signal })
export const fetchUnitGoals = (unit: string, signal?: AbortSignal) => request<UnitGoals>(`curriculo/unidades/${encodeURIComponent(unit)}/registros`, { signal })
export const createUnitGoal = (unit: string, data: GoalInput) => post<UnitGoals>(`curriculo/unidades/${encodeURIComponent(unit)}/registros`, data)
export const updateUnitGoal = (unit: string, record: CurriculumGoal, descripcion: string, motivo: string) => request<UnitGoals>(`curriculo/unidades/${encodeURIComponent(unit)}/registros/${encodeURIComponent(record.tipo)}/${encodeURIComponent(record.id)}`, { method: 'PATCH', body: JSON.stringify({ descripcion, motivo, revision: record.revision }) })

export interface CompetencyInput {
  area: string
  codigo: string
  numeroCneb: number | null
  nombre: string
  descripcion: string
  capacidades: string[]
}

export interface SchoolPeriod { nombre: string; comienza: string; termina: string }
export interface PeriodCalendar { id: string | null; tipo: 'BIMESTRE' | 'TRIMESTRE'; periodos: SchoolPeriod[]; revision: number; editable: boolean }
export interface PeriodOptions {
  calendarios: { id: string; anio: number; comienza: string | null; termina: string | null; estado: string; institucion: string }[]
  grados: { id: string; nombre: string }[]
  areas: { id: string; nombre: string }[]
}
export interface PeriodPreview { token: string; revision: number; aplicables: number; planificaciones: { id: string; titulo: string; aula: string; ruta: string; periodo: SchoolPeriod | null }[] }
export const fetchPeriodOptions = (signal?: AbortSignal) => request<PeriodOptions>('curriculo/periodos/opciones', { signal })
export const fetchPeriods = (year: string, signal?: AbortSignal) => request<PeriodCalendar>(`curriculo/periodos/${encodeURIComponent(year)}`, { signal })
export const savePeriods = (year: string, data: Pick<PeriodCalendar, 'tipo' | 'periodos' | 'revision'>) => request<PeriodCalendar>(`curriculo/periodos/${encodeURIComponent(year)}`, { method: 'PUT', body: JSON.stringify(data) })
export const previewPeriods = (year: string, grado: string, areas: string[]) => post<PeriodPreview>(`curriculo/periodos/${encodeURIComponent(year)}/revisar`, { grado, areas })
export const applyPeriods = (year: string, grado: string, areas: string[], token: string) => post<{ aplicadas: number; omitidas: number }>(`curriculo/periodos/${encodeURIComponent(year)}/aplicar`, { grado, areas, token })

export const fetchCurriculumCatalog = (version: string | null, signal?: AbortSignal) =>
  request<CurriculumCatalog>(`curriculo/catalogo${version ? `?version=${encodeURIComponent(version)}` : ''}`, { signal })
export const createCurriculumArea = (area: AreaInput) => post<CurriculumCatalog>('curriculo/areas', area)
export const updateCurriculumArea = (id: string, changes: Pick<AreaInput, 'nombre' | 'orden'>) =>
  request<CurriculumCatalog>(`curriculo/areas/${encodeURIComponent(id)}`, { method: 'PATCH', body: JSON.stringify(changes) })
export const createCompetency = (competency: CompetencyInput) => post<CurriculumCatalog>('curriculo/competencias', competency)
export const updateCompetency = (id: string, changes: Omit<CompetencyInput, 'area' | 'codigo'>) =>
  request<CurriculumCatalog>(`curriculo/competencias/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    body: JSON.stringify(changes),
  })


export const CLIENT_LABELS: Record<SessionClient, string> = {
  WEB_USUARIO: 'Web',
  MOVIL: 'Celular',
  WEB_ADMIN: 'Consola',
}

export const ROLE_LABELS: Record<string, string> = {
  ESTUDIANTE: 'Estudiante',
  DOCENTE: 'Docente',
  SOPORTE: 'Mesa de ayuda',
  ADMINISTRADOR: 'Administración',
}

export const PERMISSION_LABELS: Record<string, string> = {
  'interacciones.ver': 'Consultar historial restringido de IA',
  'interacciones.revisar': 'Revisar interacciones de IA',
  'moderacion.ver': 'Consultar reglas y probar respuestas de IA',
  'moderacion.gestionar': 'Configurar y publicar reglas de lenguaje',
  'consola.ingresar': 'Entrar a la consola',
  'cuentas.ver': 'Ver cuentas',
  'cuentas.gestionar': 'Crear, editar y dar de baja cuentas',
  'cuentas.datos_personales': 'Ver correos y datos personales completos',
  'roles.asignar': 'Asignar y retirar roles',
  'sesiones.gestionar': 'Ver y cerrar sesiones abiertas',
  'credenciales.restablecer': 'Restablecer contraseñas y desbloquear cuentas',
  'plataforma.monitorear': 'Ver la salud de los servidores',
  'sincronizacion.auditar': 'Auditar sincronización web y celular',
  'curriculo.ver': 'Consultar el catálogo curricular',
  'curriculo.gestionar': 'Registrar y corregir el catálogo curricular',
  'acceso.ver': 'Consultar la política de bloqueo y las cuentas bloqueadas',
  'acceso.configurar': 'Configurar el límite de intentos y el bloqueo automático',
  'respaldos.ver': 'Consultar la programación de respaldos e historial',
  'respaldos.gestionar': 'Programar respaldos nocturnos, alertas y copias manuales',
}

export const STATE_LABELS: Record<AccountState, string> = {
  INVITADO: 'Invitado',
  ACTIVO: 'Activo',
  BLOQUEADO: 'Bloqueado',
  DESHABILITADO: 'Desactivado',
}

export const AUDIT_LABELS: Record<string, string> = {
  CUENTA_CREADA: 'Cuenta creada',
  CUENTA_MODIFICADA: 'Datos modificados',
  CUENTA_DADA_DE_BAJA: 'Cuenta desactivada',
  CUENTA_REACTIVADA: 'Cuenta activada',
  SESION_CERRADA: 'Sesión cerrada desde la consola',
  CLAVE_RESTABLECIDA: 'Contraseña restablecida',
  CUENTA_BLOQUEADA: 'Cuenta bloqueada',
  CUENTA_DESBLOQUEADA: 'Cuenta desbloqueada',
  POLITICA_ACCESO_ACTUALIZADA: 'Política de bloqueo actualizada',
  POLITICA_RESPALDO_ACTUALIZADA: 'Programación de respaldos actualizada',
  RESPALDO_PROGRAMADO_COMPLETADO: 'Respaldo nocturno completado',
  RESPALDO_MANUAL_COMPLETADO: 'Respaldo manual completado',
  RESPALDO_PROGRAMADO_FALLIDO: 'Fallo en respaldo nocturno',
  RESPALDO_MANUAL_FALLIDO: 'Fallo en respaldo manual',
}

export function auditLabel(action: string) {
  const [base, role] = action.split(':')
  if (role && base === 'ROL_ASIGNADO') return `Rol asignado: ${ROLE_LABELS[role] ?? role}`
  if (role && base === 'ROL_RETIRADO') return `Rol retirado: ${ROLE_LABELS[role] ?? role}`
  return AUDIT_LABELS[action] ?? action
}

export function displayName(account: Pick<AccountSummary, 'nombre' | 'apellido' | 'nombrePreferido' | 'usuario'>) {
  const full = [account.nombre, account.apellido].filter(Boolean).join(' ')
  return full || account.nombrePreferido || account.usuario
}

export function formatDateTime(value: string | null) {
  if (!value) return '—'
  return new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima' })
    .format(new Date(value))
}


export interface InteractionRow {
  id: string; recurso: string; origen: string; permitida: boolean; creada_en: string
  revisada_en: string | null; duracion_ms: number | null
}
export interface InteractionDetail extends InteractionRow {
  proveedor: string | null; modelo: string | null; pregunta: string | null; respuesta: string
  alternativa: string | null; reglas: string[]; version_reglas: number; revisor_id: string | null
  traza: { accion: string; fecha: string }[]
}
export interface InteractionPage { items: InteractionRow[]; total: number; pendientes: number; promedio: number | null; pagina: number; porPagina: number }
export const fetchInteractions = (params: URLSearchParams, signal?: AbortSignal) => request<InteractionPage>(`moderacion/interacciones?${params}`, { signal })
export const fetchInteraction = (id: string, signal?: AbortSignal) => request<InteractionDetail>(`moderacion/interacciones/${encodeURIComponent(id)}`, { signal })
export const reviewInteraction = (id: string) => post<InteractionDetail>(`moderacion/interacciones/${encodeURIComponent(id)}`)

// HU-51 · Resoluciones ministeriales y correspondencia curricular
export type CorrespondenceChange = 'SE_MANTIENE' | 'MODIFICADA' | 'RETIRADA' | 'NUEVA'
export type CorrespondenceType = 'AREA' | 'COMPETENCIA' | 'UNIDAD'
export interface Resolution {
  id: string; numero: string; fechaEmision: string; resumen: string; enlace: string | null
  origen: { id: string; etiqueta: string; estado: CatalogState }
  destino: { id: string; etiqueta: string; estado: CatalogState; vigenteDesde: string | null }
  estado: 'BORRADOR' | 'PUBLICADA'; creadoEn: string; publicadoEn: string | null
}
export interface ResolutionList {
  resoluciones: Resolution[]; vigente: { id: string; etiqueta: string; vigenteDesde: string | null } | null; puedeRegistrar: boolean
}
export interface CorrespondenceItem {
  id: string | null; codigo: string; grado: string | null; origen: string | null; destino: string | null
  cambio: CorrespondenceChange; nota: string | null; editable: boolean
}
export interface ResolutionDetail {
  resolucion: Resolution; editable: boolean
  elementos: Record<CorrespondenceType, CorrespondenceItem[]>
  resumen: Record<CorrespondenceType, Record<CorrespondenceChange, number>>
  impacto: { rutas: number; rutasPublicadas: number; paradasSinUnidad: number }
}
export interface ResolutionInput { numero: string; fechaEmision: string; resumen: string; enlace?: string; etiqueta: string; vigenteDesde: string }
export interface CorrespondenceInput { accion: 'MANTENER' | 'CORREGIR' | 'RETIRAR'; titulo?: string; nota?: string }
export const fetchResolutions = (signal?: AbortSignal) => request<ResolutionList>('curriculo/resoluciones', { signal })
export const fetchResolution = (id: string, signal?: AbortSignal) => request<ResolutionDetail>(`curriculo/resoluciones/${encodeURIComponent(id)}`, { signal })
export const registerResolution = (data: ResolutionInput) => post<ResolutionDetail>('curriculo/resoluciones', data)
export const updateCorrespondence = (resolution: string, item: string, data: CorrespondenceInput) =>
  request<ResolutionDetail>(`curriculo/resoluciones/${encodeURIComponent(resolution)}/correspondencias/${encodeURIComponent(item)}`, { method: 'PATCH', body: JSON.stringify(data) })
export const publishResolution = (resolution: string, confirmacion: string) =>
  post<ResolutionDetail>(`curriculo/resoluciones/${encodeURIComponent(resolution)}/publicar`, { confirmacion })

// HU-58 · Límite de intentos y bloqueo automático
export interface AccessPolicy {
  ventanaMinutos: number
  maxFallosEquipoCuenta: number
  maxFallosEquipo: number
  bloqueoAutomatico: boolean
  maxFallosCuenta: number
  minutosBloqueo: number
}
export type AccessPolicyNumber = Exclude<keyof AccessPolicy, 'bloqueoAutomatico'>
export interface AutoLockedAccount { id: string; usuario: string; nombre: string; roles: string[]; bloqueadoHasta: string }
export interface AccessPolicyState {
  politica: AccessPolicy
  limites: Record<AccessPolicyNumber, { min: number; max: number }>
  actualizadoEn: string | null
  actualizadoPor: string | null
  cuentasBloqueadas: AutoLockedAccount[]
  ultimas24h: { fallidos: number; frenados: number; correctos: number }
}
/** Los valores con los que nace la política (V46): los límites de siempre y el bloqueo de 10 fallos por 15 minutos. */
export const RECOMMENDED_ACCESS_POLICY: AccessPolicy = {
  ventanaMinutos: 5, maxFallosEquipoCuenta: 5, maxFallosEquipo: 20, bloqueoAutomatico: true, maxFallosCuenta: 10, minutosBloqueo: 15,
}
export const fetchAccessPolicy = (signal?: AbortSignal) => request<AccessPolicyState>('acceso/politica', { signal })
export const saveAccessPolicy = (policy: AccessPolicy) =>
  request<AccessPolicyState>('acceso/politica', { method: 'PUT', body: JSON.stringify(policy) })

// HU-57 · Respaldos automáticos nocturnos, almacenamiento externo y alertas por fallo
export type BackupFrequency = 'DIARIO' | 'SEMANAL'
export type BackupStorageType = 'CARPETA_SEGURA' | 'S3_COMPATIBLE' | 'SFTP_REMOTO'
export type BackupStatus = 'EN_CURSO' | 'CORRECTO' | 'FALLIDO' | 'VERIFICADO'

export interface BackupPolicy {
  habilitado: boolean
  horaProgramada: string
  frecuencia: BackupFrequency
  diaSemana: number | null
  retencionDias: number
  almacenamientoExternoTipo: BackupStorageType
  almacenamientoExternoRuta: string
  cifradoActivo: boolean
  alertarSiFalla: boolean
  emailAlerta: string
  ultimaEjecucionEn?: string | null
  proximoRespaldoEn?: string | null
  actualizadoEn?: string | null
}

export interface BackupRecord {
  id: string
  tipo: 'COMPLETO' | 'INCREMENTAL' | 'BINLOG'
  origen: 'PROGRAMADO' | 'MANUAL'
  estado: BackupStatus
  iniciadoEn: string
  finalizadoEn: string | null
  duracionSegundos: number | null
  ubicacionReferencia: string | null
  almacenamientoExterno: string | null
  checksumSha256: string | null
  tamanoBytes: number | null
  versionEsquema: string | null
  detalleError: string | null
  alertaEnviada: boolean
}

export interface BackupServerTask {
  cronExpresion: string
  cronLinea: string
  comandoDjango: string
  windowsScript: string
  windowsInstalador: string
  programacionResumen: string
  frecuenciaEtiqueta: string
}

export interface BackupsState {
  politica: BackupPolicy
  limites: {
    horaMadrugada: { min: string; max: string; zonaHoraria: string }
    retencionDias: { min: number; max: number }
    frecuencias: BackupFrequency[]
    tiposAlmacenamiento: BackupStorageType[]
  }
  tareaServidor: BackupServerTask
  canalesAlerta: {
    emailResponsable: string
    smsNumero: string | null
    webhookConfigurado: boolean
  }
  estadisticas: {
    total30d: number
    exitosos30d: number
    fallidos30d: number
    tasaExitoPercent: number
    ultimoRespaldo: BackupRecord | null
  }
  historial: BackupRecord[]
}

export const fetchBackups = (signal?: AbortSignal) => request<BackupsState>('respaldos', { signal })
export const saveBackupPolicy = (policy: Omit<BackupPolicy, 'ultimaEjecucionEn' | 'proximoRespaldoEn' | 'actualizadoEn'>) =>
  request<BackupsState>('respaldos/politica', { method: 'PUT', body: JSON.stringify(policy) })
export const runBackupNow = () => post<BackupRecord>('respaldos/ejecutar')
export const testBackupAlert = () => post<TestAlertResponse>('respaldos/probar-alerta')

export interface RecoveryDrillReport {
  id: string
  respaldoId: string
  inicioEn: string
  finEn: string
  estado: 'SUPERADO' | 'FALLIDO'
  etapa: string
  aislamiento: string
  checksumVerificado: boolean
  tablasComprobadas: number
  relacionesComprobadas: number
  filasClave: Record<string, number>
  antiguedadHoras: number
  duracionSegundos: number | null
  entorno?: string
  comprobacionAplicacion?: string
  detalle?: string
}
export const fetchRecoveryDrills = (signal?: AbortSignal) => request<{ simulacros: RecoveryDrillReport[] }>('respaldos/simulacros', { signal })
export const runRecoveryDrill = (respaldoId: string) => post<RecoveryDrillReport>('respaldos/simulacros', { respaldoId })


// S14: cabecera/detalle de materiales educativos. Reutiliza sesión y transporte seguro.
export type CategoriaMaterial = { id: string; nombre: string }
export type MaterialInput = { categoria: string; titulo: string; descripcion: string; estado: 'BORRADOR' | 'PUBLICADO'; actividades: { id?: string; orden: number; consigna: string }[] }
export type MaterialEducativo = MaterialInput & { id: string; categoria_nombre: string; creado_en: string; actualizado_en: string }
export const listMaterials = (search: string, signal?: AbortSignal) => request<MaterialEducativo[]>(`curriculo/materiales?search=${encodeURIComponent(search)}`, { signal })
export const getMaterial = (id: string) => request<MaterialEducativo>(`curriculo/materiales/${encodeURIComponent(id)}`)
export const saveMaterial = (id: string | null, data: MaterialInput) => request<MaterialEducativo>(`curriculo/materiales${id ? '/' + encodeURIComponent(id) : ''}`, { method: id ? 'PATCH' : 'POST', body: JSON.stringify(data) })
export const deleteMaterial = (id: string) => request<void>(`curriculo/materiales/${encodeURIComponent(id)}`, { method: 'DELETE' })
export const listMaterialCategories = (signal?: AbortSignal) => request<CategoriaMaterial[]>('curriculo/categorias-material', { signal })
export const createMaterialCategory = (nombre: string) => post<CategoriaMaterial>('curriculo/categorias-material', { nombre })

// HU-56 · Filtro anti-acoso escolar y alertas a tutoría
export interface BullyingTerm {
  id: string
  termino: string
  categoria: 'INSULTO' | 'EXCLUSION' | 'AMENAZA' | 'MODISMO'
  severidad: 'MEDIA' | 'ALTA'
  activo: boolean
  creado_en: string
}
export interface BullyingCheckResult {
  permitida: boolean
  bloqueado: boolean
  detectados: { termino: string; categoria: string; severidad: string }[]
  alertaId?: string
  alertaTutoria: boolean
  reincidencias: number
  mensajeAlternativo: string | null
}
export interface BullyingAlert {
  id: string
  usuario_id: string | null
  nombre_usuario: string | null
  canal: string
  mensaje_bloqueado: string
  terminos_detectados: { termino: string; categoria: string; severidad: string }[]
  reincidencias: number
  estado: 'PENDIENTE' | 'ATENDIDA'
  atendida_en: string | null
  creado_en: string
}
export const fetchBullyingTerms = (signal?: AbortSignal) => request<{ terminos: BullyingTerm[] }>('moderacion/acoso/terminos', { signal })
export const createBullyingTerm = (termino: string, categoria: BullyingTerm['categoria'], severidad: BullyingTerm['severidad']) =>
  post<{ terminos: BullyingTerm[] }>('moderacion/acoso/terminos', { termino, categoria, severidad })
export const deleteBullyingTerm = (id: string) =>
  request<{ terminos: BullyingTerm[] }>(`moderacion/acoso/terminos/${encodeURIComponent(id)}`, { method: 'DELETE' })
export const verifyBullyingMessage = (texto: string, canal = 'PRUEBA') =>
  post<BullyingCheckResult>('moderacion/acoso/verificar', { texto, canal })
export const fetchBullyingAlerts = (signal?: AbortSignal) => request<{ alertas: BullyingAlert[] }>('moderacion/acoso/alertas', { signal })
export const attendBullyingAlert = (id: string) => post<{ alertas: BullyingAlert[] }>(`moderacion/acoso/alertas/${encodeURIComponent(id)}/atender`)
