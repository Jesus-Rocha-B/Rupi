import { ReviewLibrary } from './features/roadmap/ReviewLibrary'
import { DailyChallengeCard } from './features/dashboard/DailyChallengeCard'
import { EventView } from './features/events/EventView'
import { EventsSection } from './features/events/EventsSection'
import { useEffect, useRef, useState } from 'react'
import {
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Calculator,
  Check,
  ChevronDown,
  Compass,
  FlaskConical,
  Gamepad2,
  GraduationCap,
  Heart,
  House,
  KeyRound,
  LogOut,
  Palette,
  Puzzle,
  RefreshCw,
  Sparkles,
  Star,
  Trophy,
  Users,
  Volume2,
} from 'lucide-react'
import { Roadmap } from './features/roadmap/Roadmap'
import { RoadmapSkeleton, RouteHeadingSkeleton } from './features/roadmap/RoadmapSkeleton'
import {
  ApiError,
  fetchRouteDetail,
  enrollInRoute,
  fetchStudentRoutes,
  fetchStudentBadges,
  fetchStudentExperience,
  checkSession,
  fetchSession,
  fetchSessionOptions,
  login,
  loginDemo,
  logout,
  startActivity,
  type ActivityCompleteResult,
  type ActivityContent,
  type BadgeDto,
  type JoinByCodeResult,
  type RouteDetail,
  type RouteNode,
  type RouteSummary,
  type Student,
} from './services/learningRoutesApi'
import { RouteCompanion } from './components/RouteCompanion'
import { LoginView } from './features/auth/LoginView'
import { GradeSelectView } from './features/auth/GradeSelectView'
import { RupiCharacter } from './components/RupiCharacter'
import { LessonScreenView } from './features/roadmap/LessonScreenView'
import { StudentBadgesModal } from './components/StudentBadgesModal'
import { JoinClassModal } from './components/JoinClassModal'
import { TeacherReportsView } from './features/reports/TeacherReportsView'
import { TeacherAuthoringView } from './features/teacher/TeacherAuthoringView'
import { StudentAvatar } from './components/StudentAvatar'
import { ExploreRoadmapsView } from './features/roadmap/ExploreRoadmapsView'
import { StudentProfileView } from './features/profile/StudentProfileView'
import { ClassroomLeaderboardModal } from './components/ClassroomLeaderboardModal'
import { speakText } from './utils/speech'
import { sessionEndMessage } from './utils/sessionEnd'
import './App.css'
import { buildAppPath, isReservedRootSegment, normalizeChallengeDate, parseAppPath, sanitizeReturnPath, slugifyAlias, TEACHER_REPORT_TABS, teacherReportTabFromSegment, type AppPathView, type TeacherReportTab } from './routing/appPaths'
import { NotFoundPanel } from './components/NotFoundPanel'
import { createLatestGate, decideCaminoRef, isAbortError } from './routing/caminoRef'
import { useDelayedVisibility } from './hooks/useDelayedVisibility'

export type AppView = 'inicio' | 'camino' | 'explorar' | 'perfil' | 'leccion' | 'repaso' | 'reto-diario' | 'eventos'

// Ruta con la que se abrió la app (ver src/routing/appPaths.ts). Se lee una sola vez al cargar.
const INITIAL_PATH = typeof window !== 'undefined' ? parseAppPath(window.location.pathname) : null
// Compatibilidad: ?route=<id> de los enlaces viejos se trata igual que /mi-camino/<id>.
const LEGACY_ROUTE_PARAM = typeof window !== 'undefined' ? new URLSearchParams(window.location.search).get('route') ?? '' : ''
const INITIAL_ROUTE_ID = INITIAL_PATH?.routeId || LEGACY_ROUTE_PARAM
// Un enlace viejo ?route=<id> en la raíz debe abrir el mapa de esa ruta, no /inicio.
const ROOT_WITH_LEGACY_ROUTE = LEGACY_ROUTE_PARAM !== '' && window.location.pathname === '/'
// /login no es una pantalla del aula: con sesión se entra a /inicio; una lección se abre desde su mapa.
function toAppView(view: AppPathView): AppView {
  // Las vistas del docente (/panel-docente, /<slug>/edit) no son pantallas del aula; un estudiante cae en /inicio.
  if (view === 'login' || view === 'register' || view === 'panel-docente' || view === 'editar-roadmap' || view === 'reportes-docente') return 'inicio'
  // La vista de estudiante del docente muestra su roadmap (y la parada, si la URL la trae) dentro de Mi Camino.
  if (view === 'leccion' || view === 'vista-docente') return 'camino'
  return view
}
const INITIAL_VIEW: AppView = ROOT_WITH_LEGACY_ROUTE ? 'camino' : INITIAL_PATH ? toAppView(INITIAL_PATH.view) : 'camino'
const LOGIN_PATH = buildAppPath('login')
const REGISTER_PATH = buildAppPath('register')
const INITIAL_PENDING_NODE = (INITIAL_PATH?.view === 'leccion' || INITIAL_PATH?.view === 'vista-docente') && INITIAL_PATH.nodeId
  ? { routeId: INITIAL_PATH.routeId, nodeId: INITIAL_PATH.nodeId }
  : null
type TeacherViewMode = 'authoring' | 'student_preview' | 'reports'
// Al recargar /panel-docente/reportes o /panel-docente/<ruta>/ver-estudiante, el docente vuelve a esa misma pantalla.
const INITIAL_TEACHER_MODE: TeacherViewMode = INITIAL_PATH?.view === 'reportes-docente' ? 'reports'
  : INITIAL_PATH?.view === 'vista-docente' ? 'student_preview' : 'authoring'
const INITIAL_REPORT_TAB: TeacherReportTab = INITIAL_PATH?.view === 'reportes-docente' ? teacherReportTabFromSegment(INITIAL_PATH.tab) : 'results'
// Roadmap cuyos reportes se ven (slug o id), tal como va en /panel-docente/<roadmap>/reportes.
const INITIAL_REPORT_REF = INITIAL_PATH?.view === 'reportes-docente' ? INITIAL_PATH.routeId : ''
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
/** Edición a la que vuelve «Volver a Panel de Autoría» tras recargar la vista de estudiante: el slug de la ruta. */
function editRefFromPreview(ref: string): string {
  return ref && !UUID_PATTERN.test(ref) && !isReservedRootSegment(ref) ? ref : ''
}


const guideMessages = [
  'Cada parada muestra el avance que has guardado en tu ruta.',
  'Consulta los estados de tus actividades: disponible, en curso, completada o bloqueada.',
  '¡Tú marcas el ritmo! Cada paso cuenta.',
]
type Failure = 'NETWORK' | 'UNAUTHORIZED' | 'EMPTY' | 'NOT_FOUND' | 'CODE_REQUIRED' | null

function getCourseLabel(courseCode: string | null) {
  if (courseCode === 'COMUNICACION') return 'Comunicación'
  if (courseCode === 'MATEMATICA') return 'Matemática'
  if (courseCode === 'CYT') return 'Ciencia y Tecnología'
  if (courseCode === 'SOC') return 'Personal Social'
  if (courseCode === 'ART') return 'Arte y Cultura'
  return 'Aventura escolar'
}

const GRADE2_COURSES = [
  { code: 'COMUNICACION', area: 'COM', label: 'Comunicación', cls: 'comunicacion', routeId: 'b0000000-0000-4000-8000-000000000002' },
  { code: 'MATEMATICA', area: 'MAT', label: 'Matemática', cls: 'matematica', routeId: 'b0000000-0000-4000-8000-000000000001' },
  { code: 'CYT', area: 'CYT', label: 'Ciencia y Tecnología', cls: 'cyt', routeId: 'b0000000-0000-4000-8000-000000000003' },
  { code: 'SOC', area: 'SOC', label: 'Personal Social', cls: 'soc', routeId: 'b0000000-0000-4000-8000-000000000004' },
  { code: 'ART', area: 'ART', label: 'Arte y Cultura', cls: 'art', routeId: 'b0000000-0000-4000-8000-000000000005' },
] as const

function renderCourseIcon(code: string) {
  if (code === 'COMUNICACION') return <BookOpen size={18} aria-hidden="true" />
  if (code === 'MATEMATICA') return <Calculator size={18} aria-hidden="true" />
  if (code === 'CYT') return <FlaskConical size={18} aria-hidden="true" />
  if (code === 'SOC') return <Users size={18} aria-hidden="true" />
  return <Palette size={18} aria-hidden="true" />
}

// Preferencias de navegación de esta pestaña. El grado escolar del alumno lo decide siempre el servidor.
const NAVIGATION_KEYS = ['rupi_selected_grade', 'rupi_selected_course']
// Claves antiguas que guardaban el grado en la tableta y lo heredaba el siguiente alumno.
const LEGACY_GRADE_KEYS = ['rupi_student_manual_grade', 'rupi_student_enrolled_grade']
const SLOW_LOADING_MS = 8000

function readStorage(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function writeStorage(key: string, value: string | null) {
  try {
    if (value == null) localStorage.removeItem(key)
    else localStorage.setItem(key, value)
  } catch {
    // Sin almacenamiento local (modo privado o bloqueado): la navegación sigue funcionando.
  }
}

// Ruta protegida que se quiso abrir sin sesión: se guarda fuera de la URL (nada de ?next) y solo para esta pestaña.
const RETURN_PATH_KEY = 'rupi_return_path'

function saveReturnPath(path: string) {
  const safe = sanitizeReturnPath(path)
  if (!safe) return
  try {
    sessionStorage.setItem(RETURN_PATH_KEY, safe)
  } catch {
    // Sin sessionStorage: tras entrar se va a /inicio.
  }
}

function clearReturnPath() {
  try {
    sessionStorage.removeItem(RETURN_PATH_KEY)
  } catch {
    // Nada que limpiar si el almacenamiento no está disponible.
  }
}

/** Lee y borra la ruta guardada; se vuelve a validar por si alguien la cambió a mano. */
function takeReturnPath(): string | null {
  let saved: string | null
  try {
    saved = sessionStorage.getItem(RETURN_PATH_KEY)
  } catch {
    saved = null
  }
  clearReturnPath()
  return sanitizeReturnPath(saved)
}

function clearStoredNavigation() {
  ;[...NAVIGATION_KEYS, ...LEGACY_GRADE_KEYS].forEach(key => writeStorage(key, null))
}

function parseGrade(value: string | number | null | undefined): number | null {
  const parsed = typeof value === 'number' ? value : Number.parseInt(value ?? '', 10)
  return Number.isInteger(parsed) && parsed >= 1 && parsed <= 6 ? parsed : null
}

function App() {
  const [student, setStudent] = useState<Student | null>(null)
  // Alias que trae la URL del perfil (/perfil/<alias>); '' significa "mi perfil".
  const [profileAlias, setProfileAlias] = useState(INITIAL_PATH?.view === 'perfil' ? INITIAL_PATH.alias ?? '' : '')
  // Reto diario: fecha que trae la URL (tal cual) y fecha del reto que devolvió la API (D-M-YYYY).
  const [retoUrlDate, setRetoUrlDate] = useState(INITIAL_PATH?.view === 'reto-diario' ? INITIAL_PATH.date ?? '' : '')
  const [retoLoadedDate, setRetoLoadedDate] = useState('')
  // Repaso: slug de la parada abierta (/repaso/<slug>); '' es la lista de temas.
  const [repasoSlug, setRepasoSlug] = useState(INITIAL_PATH?.view === 'repaso' ? INITIAL_PATH.slug ?? '' : '')
  // Eventos: código del evento abierto (/eventos/<codigo>); '' es la lista de eventos.
  const [eventoCodigo, setEventoCodigo] = useState(INITIAL_PATH?.view === 'eventos' ? INITIAL_PATH.event ?? '' : '')
  // Panel docente: roadmap que se edita según la URL (/<slug>/edit); '' es /panel-docente.
  const [teacherEdit, setTeacherEdit] = useState(INITIAL_PATH?.view === 'editar-roadmap' ? INITIAL_PATH.routeId
    : INITIAL_PATH?.view === 'vista-docente' || INITIAL_PATH?.view === 'reportes-docente' ? editRefFromPreview(INITIAL_PATH.routeId) : '')
  const [reportsTab, setReportsTab] = useState<TeacherReportTab>(INITIAL_REPORT_TAB)
  // Con el reto cargado la URL lleva su fecha (normaliza 02-12-2026 → 2-12-2026); una fecha sin reto se deja tal cual.
  const retoPathDate = retoLoadedDate && (!retoUrlDate || normalizeChallengeDate(retoUrlDate) === retoLoadedDate)
    ? retoLoadedDate
    : retoUrlDate
  // Alias de la cuenta con sesión: el nombre de usuario normalizado, nunca el nombre para mostrar.
  const myAlias = slugifyAlias(student?.username)
  const foreignProfile = Boolean(myAlias && profileAlias && slugifyAlias(profileAlias) !== myAlias)
  const [demoAvailable, setDemoAvailable] = useState(false)
  const [routes, setRoutes] = useState<RouteSummary[]>([])
  const [badges, setBadges] = useState<BadgeDto[]>([])
  const [ledgerXp, setLedgerXp] = useState<number | null>(null)
  const [routeId, setRouteId] = useState(INITIAL_ROUTE_ID)
  // Parada pedida por la URL que aún no se puede abrir porque su ruta no ha cargado.
  const [pendingNode, setPendingNode] = useState<{ routeId: string; nodeId: string } | null>(INITIAL_PENDING_NODE)
  const [selectedRoute, setSelectedRoute] = useState<RouteDetail | null>(null)
  const [selectedNode, setSelectedNode] = useState<RouteNode | null>(null)
  const [activity, setActivity] = useState<ActivityContent | null>(null)
  const [activityLoading, setActivityLoading] = useState(false)
  const [activityError, setActivityError] = useState<string | null>(null)
  const [badgesModalOpen, setBadgesModalOpen] = useState(false)
  const [highlightBadge, setHighlightBadge] = useState<BadgeDto | null>(null)
  const [joinModalOpen, setJoinModalOpen] = useState(false)
  const [grade2MenuOpen, setGrade2MenuOpen] = useState(false)
  const grade2MenuRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!grade2MenuOpen) return
    function handleOutside(e: MouseEvent) {
      if (grade2MenuRef.current && !grade2MenuRef.current.contains(e.target as Node)) {
        setGrade2MenuOpen(false)
      }
    }
    function handleEsc(e: KeyboardEvent) {
      if (e.key === 'Escape') setGrade2MenuOpen(false)
    }
    document.addEventListener('mousedown', handleOutside)
    document.addEventListener('keydown', handleEsc)
    return () => {
      document.removeEventListener('mousedown', handleOutside)
      document.removeEventListener('keydown', handleEsc)
    }
  }, [grade2MenuOpen])
  const [showLeaderboard, setShowLeaderboard] = useState(false)
  const [loading, setLoading] = useState(true)
  // Turno de la carga de ruta vigente (ver la carga en el efecto de abajo).
  const [loadGate] = useState(createLatestGate)
  const [slowLoading, setSlowLoading] = useState(false)
  const [currentView, setCurrentView] = useState<AppView>(INITIAL_VIEW)
  const [dailyGoalRefreshKey, setDailyGoalRefreshKey] = useState(0)
  const [teacherViewMode, setTeacherViewMode] = useState<TeacherViewMode>(INITIAL_TEACHER_MODE)
  const [reportsTarget, setReportsTarget] = useState<{ ref: string; routeId?: string; grade?: number }>({ ref: INITIAL_REPORT_REF })

  const [errorType, setErrorType] = useState<Failure>(null)
  const [guideIndex, setGuideIndex] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)
  const [sessionBusy, setSessionBusy] = useState(false)
  const [sessionNotice, setSessionNotice] = useState<string | null>(null)
  // Grado escolar real del alumno (aula activa); solo se actualiza con la respuesta de la sesión.
  const [studentEnrolledGrade, setStudentEnrolledGrade] = useState<number>(2)
  const [selectedGrade, setSelectedGrade] = useState<number | null>(() => {
    if (typeof window !== 'undefined') {
      const params = new URLSearchParams(window.location.search)
      const urlGrade = params.get('grade') || params.get('grades')
      const fromUrl = parseGrade(urlGrade?.split(',')[0])
      if (fromUrl != null) return fromUrl
    }
    return parseGrade(readStorage('rupi_selected_grade'))
  })
  const [selectedCourse, setSelectedCourse] = useState<string | null>(() => {
    if (typeof window !== 'undefined') {
      const params = new URLSearchParams(window.location.search)
      const urlArea = params.get('area') || params.get('areas')
      if (urlArea) {
        const cleaned = urlArea.split(',')[0].toUpperCase()
        if (cleaned.includes('COM')) return 'COMUNICACION'
        if (cleaned.includes('CYT')) return 'CYT'
        if (cleaned.includes('MAT')) return 'MATEMATICA'
        return cleaned
      }
    }
    return readStorage('rupi_selected_course')
  })
  function handleOpenBadges(badge?: BadgeDto) {
    if (badge) {
      setHighlightBadge(badge)
    }
    setBadgesModalOpen(true)
    // El total se lee del servidor al abrir la vitrina; si falla, se usa la estimación por paradas.
    void fetchStudentExperience().then(r => setLedgerXp(r.totalXp)).catch(() => setLedgerXp(null))
  }

  async function handleOpenNode(node: RouteNode) {
    if (!selectedRoute) return
    if (node.state === 'BLOQUEADO') {
      speakText('Esta parada aún está bloqueada. Completa las paradas anteriores en tu camino para abrirla.')
      return
    }

    setSelectedNode(node)
    setCurrentView('leccion')
    setActivity(null)
    setActivityError(null)
    setActivityLoading(true)

    try {
      const act = await startActivity(selectedRoute.versionRouteId, node.id)
      setActivity(act)
      if (node.state === 'DISPONIBLE') {
        setSelectedRoute(prev => {
          if (!prev) return prev
          return {
            ...prev,
            nodes: prev.nodes.map(n => n.id === node.id ? { ...n, state: 'EN_CURSO' } : n)
          }
        })
      }
    } catch (err: unknown) {
      if (err instanceof ApiError && err.status === 403) {
        setActivityError('Esta parada aún está bloqueada. Avanza en las paradas previas para abrirla.')
      } else {
        setActivityError('No se pudo abrir la lección. Revisa tu conexión a internet e intenta de nuevo.')
      }
    } finally {
      setActivityLoading(false)
    }
  }

  function handleActivityCompleted(result: ActivityCompleteResult) {
    setDailyGoalRefreshKey(k => k + 1)
    if (!selectedRoute) return
    if (result.badgeEarned) {
      setBadges(prev => {
        if (prev.some(b => b.code === result.badgeEarned!.code)) return prev
        return [...prev, result.badgeEarned!]
      })
    }
    setSelectedRoute(prev => {
      if (!prev) return prev
      const updatedNodes = prev.nodes.map(n => {
        if (n.id === result.nodeId) {
          return { ...n, state: 'COMPLETADO' as const }
        }
        if (result.nextUnlockedNode && n.id === result.nextUnlockedNode.id && n.state === 'BLOQUEADO') {
          return { ...n, state: 'DISPONIBLE' as const }
        }
        return n
      })
      const completedCount = updatedNodes.filter(n => n.state === 'COMPLETADO').length
      const nextNodeId = result.nextUnlockedNode?.id || (prev.enrollment ? prev.enrollment.lastVisitedNodeId : result.nodeId)
      return {
        ...prev,
        nodes: updatedNodes,
        enrollment: prev.enrollment ? {
          ...prev.enrollment,
          lastVisitedNodeId: nextNodeId,
        } : prev.enrollment,
        progress: {
          ...prev.progress,
          completedNodes: completedCount,
        },
        curriculum: prev.curriculum ? {
          ...prev.curriculum,
          units: prev.curriculum.units.map(unit => ({
            ...unit,
            completedNodes: (unit.nodes || []).filter(un =>
              un.id === result.nodeId ? true : updatedNodes.find(n => n.id === un.id)?.state === 'COMPLETADO'
            ).length,
            nodes: (unit.nodes || []).map(un => {
              const matching = updatedNodes.find(n => n.id === un.id)
              return matching ? { ...un, state: matching.state } : un
            })
          }))
        } : null
      }
    })
    setRoutes(prevList =>
      prevList.map(r =>
        r.versionRouteId === selectedRoute.versionRouteId
          ? { ...r, completedNodes: r.completedNodes + (result.experienceEarned > 0 ? 1 : 0) }
          : r
      )
    )
    if (result.isRouteCompleted) {
      void fetchStudentBadges().then(setBadges).catch(() => {})
    }
  }

  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    // Solo la carga más reciente aplica lo que recibe: una respuesta tardía de un roadmap anterior
    // (o una cancelada) nunca pisa la ruta que se eligió después.
    const token = loadGate.next()
    const stale = () => signal.aborted || !loadGate.isCurrent(token)
    async function load() {
      try {
        const options = await fetchSessionOptions(signal)
        if (stale()) return
        setDemoAvailable(options.demoAvailable)
        const current = await fetchSession(signal)
        if (stale()) return
        setStudent(current)
        const currentList = await fetchStudentRoutes(signal)
        if (stale()) return
        const enrolledGrade = parseGrade(current.gradeNumber) ?? 2
        setStudentEnrolledGrade(enrolledGrade)

        // Sin inscripciones no se inscribe a nadie al cargar: el alumno elige su ruta en «Explorar» o con un código de clase.
        setRoutes(currentList)
        // Con una ruta pedida (vista previa docente o código de clase) se carga aunque aún no haya inscripciones:
        // antes el docente sin inscripciones veía «Ruta en preparación» en vez del roadmap que abrió.
        if (!currentList.length && !routeId) {
          setErrorType('EMPTY')
          setLoading(false)
          return
        }
        // Determinar grado y materia escolar: si es la primera vez que ingresa el estudiante,
        // se inicia con su grado oficial matriculado y Matemática (la ruta principal de Rupi),
        // cargando inmediatamente sus nodos en vez de dejar el mapa vacío.
        const effectiveGrade = selectedGrade ?? (current.role === 'ESTUDIANTE' ? enrolledGrade : null)
        const effectiveCourse = selectedCourse ?? (current.role === 'ESTUDIANTE' ? 'MATEMATICA' : null)

        if (selectedGrade == null && effectiveGrade != null) {
          setSelectedGrade(effectiveGrade)
          writeStorage('rupi_selected_grade', String(effectiveGrade))
        }
        if (selectedCourse == null && effectiveCourse != null) {
          setSelectedCourse(effectiveCourse)
          writeStorage('rupi_selected_course', effectiveCourse)
        }

        // Buscar ruta que coincida con routeId, o con el curso y grado seleccionados
        let targetRoute = currentList.find(r => r.versionRouteId === routeId)
        if (!targetRoute && effectiveCourse) {
          const courseCode = effectiveCourse.toUpperCase()
          const matching = currentList.filter(r => {
            const matchesGrade = effectiveGrade == null || r.grade.number === effectiveGrade
            const matchesArea = r.area.code.toUpperCase().includes(courseCode) ||
              (courseCode === 'COMUNICACION' && r.area.code === 'COM') ||
              (courseCode === 'MATEMATICA' && r.area.code === 'MAT') ||
              (courseCode === 'CYT' && r.area.code === 'CYT')
            return matchesGrade && matchesArea
          })
          // Preferir rutas completas (con mayor número de nodos)
          matching.sort((a, b) => (b.totalNodes || 0) - (a.totalNodes || 0))
          targetRoute = matching[0]
        }
        if (!targetRoute && effectiveGrade) {
          const matching = currentList.filter(r => r.grade.number === effectiveGrade)
          matching.sort((a, b) => (b.totalNodes || 0) - (a.totalNodes || 0))
          targetRoute = matching[0]
        }
        const id = routeId || (targetRoute ? targetRoute.versionRouteId : (currentList.length > 0 ? currentList[0].versionRouteId : ''))
        if (!id) {
          setErrorType('EMPTY')
          setLoading(false)
          return
        }
        let detail: RouteDetail
        try {
          detail = await fetchRouteDetail(id, signal)
        } catch (error) {
          // Ruta publicada del catálogo en la que aún no está inscrito: la inscripción es una acción explícita.
          const notEnrolled = error instanceof ApiError && error.status === 404 && !currentList.some(r => r.versionRouteId === id)
          if (!notEnrolled || stale()) throw error
          detail = await enrollInRoute(id, signal)
        }
        if (stale()) return
        setSelectedRoute(detail)
        if (detail.grade?.number) {
          setSelectedGrade(detail.grade.number)
          writeStorage('rupi_selected_grade', String(detail.grade.number))
        }
        if (detail.area?.code) {
          const code = detail.area.code.toUpperCase()
          let normalized: string
          if (code.includes('COM')) normalized = 'COMUNICACION'
          else if (code.includes('CYT')) normalized = 'CYT'
          else if (code.includes('MAT')) normalized = 'MATEMATICA'
          else normalized = code
          setSelectedCourse(normalized)
          writeStorage('rupi_selected_course', normalized)
        }
        // Si la ruta obtenida fue auto-inscrita y no estaba en la lista previa, agregarla al estado
        if (!currentList.some(r => r.versionRouteId === detail.versionRouteId)) {
          setRoutes(prev => [
            ...prev,
            {
              versionRouteId: detail.versionRouteId,
              title: detail.title,
              grade: detail.grade,
              area: detail.area,
              enrollmentState: detail.enrollment.state,
              completedNodes: detail.progress.completedNodes,
              totalNodes: detail.progress.totalNodes,
              lastVisitedAt: new Date().toISOString(),
              category: detail.category ?? undefined,
            }
          ])
        }
        setErrorType(null)
        try {
          const earnedBadges = await fetchStudentBadges(signal)
          if (!stale()) setBadges(earnedBadges)
        } catch {
          // Si no hay insignias o falla la consulta, no interrumpe el aula
        }
      } catch (error) {
        // Una carga cancelada (cambio de ruta, grado o curso, o el doble montaje de StrictMode) no es un fallo:
        // marcarla como error de red mostraba el inicio de sesión a un alumno con sesión abierta.
        // Tampoco limpia la ruta ni cambia el error: eso lo decide la carga vigente.
        if (stale() || isAbortError(error)) return
        const status = error instanceof ApiError ? error.status : 0
        setErrorType(status === 401 ? 'UNAUTHORIZED' : status === 404 ? 'NOT_FOUND' : status === 403 ? 'CODE_REQUIRED' : 'NETWORK')
        if (status === 401) {
          setSessionNotice(sessionEndMessage(error))
          setStudent(null)
          setRoutes([])
          setSelectedRoute(null)
        }
        setSelectedRoute(null)
      } finally {
        // La carga que reemplazó a esta es la que decide cuándo termina.
        if (!stale()) setLoading(false)
      }
    }
    void load()
    return () => controller.abort()
    // loadGate es estable (se crea una sola vez con useState).
  }, [routeId, reloadKey, selectedGrade, selectedCourse, loadGate])

  // Con conexión lenta se ofrece reintentar sin salir de la pantalla de carga: ocultarla antes de tiempo
  // mostraba el inicio de sesión a un alumno que ya tenía sesión abierta. Cada petición expira a los 15 s.
  useEffect(() => {
    if (!loading) return
    const timer = setTimeout(() => setSlowLoading(true), SLOW_LOADING_MS)
    return () => clearTimeout(timer)
  }, [loading, reloadKey])

  // Cambio de ruta dentro del aula (pestañas de área, otra ruta, volver a mis rutas): el aula sigue en pantalla.
  // El esqueleto aparece solo si la carga pasa de 150 ms (sin destellos en cargas rápidas) y, una vez visible,
  // se queda al menos 250 ms. Mientras tanto el contenido anterior ya no se muestra: resetView lo limpia para no
  // dejar datos de la ruta anterior bajo el título de la nueva.
  const routeSkeletonVisible = useDelayedVisibility(loading)
  const routeBusy = loading || routeSkeletonVisible

  // Al terminar el cambio, si la persona había bajado, el inicio del contenido vuelve a quedar a la vista
  // (suave, o inmediato con movimiento reducido). Después Roadmap centra la parada actual como siempre.
  const wasRouteBusy = useRef(false)
  useEffect(() => {
    if (routeBusy) {
      wasRouteBusy.current = true
      return
    }
    if (!wasRouteBusy.current) return
    wasRouteBusy.current = false
    if (currentView !== 'camino') return
    const main = document.getElementById('main-content')
    if (!main || main.getBoundingClientRect().top >= 0) return
    const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    main.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth', block: 'start' })
  }, [routeBusy, currentView])

  // HU-43: una sola sesión por cuenta. Si la misma cuenta se abre en el celular u otra computadora, esta pantalla
  // se entera al volver a ella o en el siguiente minuto, aunque no esté pidiendo datos en ese momento.
  const studentId = student?.id
  useEffect(() => {
    if (!studentId) return
    let controller: AbortController | null = null
    const check = () => {
      if (document.visibilityState !== 'visible') return
      controller?.abort()
      controller = new AbortController()
      checkSession(controller.signal).catch(error => {
        if (!(error instanceof ApiError) || error.status !== 401) return
        setSessionNotice(sessionEndMessage(error))
        setStudent(null)
        setRoutes([])
        setSelectedRoute(null)
        setErrorType('UNAUTHORIZED')
      })
    }
    const timer = setInterval(check, 60_000)
    document.addEventListener('visibilitychange', check)
    return () => {
      clearInterval(timer)
      document.removeEventListener('visibilitychange', check)
      controller?.abort()
    }
  }, [studentId])

  // Abrir la parada de la URL (/mi-camino/:routeId/parada/:nodeId) cuando su ruta ya cargó.
  useEffect(() => {
    if (!pendingNode || !selectedRoute) return
    if (selectedRoute.versionRouteId !== pendingNode.routeId && selectedRoute.slug !== pendingNode.routeId) return
    const node = selectedRoute.nodes.find(n => n.id === pendingNode.nodeId)
    setPendingNode(null)
    if (node) {
      void handleOpenNode(node)
    } else {
      setCurrentView('camino')
    }
    // Solo interesa cuando llega la ruta o cambia la parada pendiente.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedRoute, pendingNode])

  // La URL refleja la pantalla. Un cambio de pantalla hecho por la persona agrega una entrada al historial
  // (así funcionan atrás y adelante); un cambio automático, como cargar la ruta por defecto, solo reemplaza.
  const lastSyncedKey = useRef(`${currentView}|`)
  // Última ruta de Mi Camino que estuvo realmente cargada (slug o UUID).
  const lastStableCaminoRef = useRef('')

  // Sin sesión se muestra el inicio de sesión, pero solo cuando la verificación ya terminó (loading en false):
  // mientras se comprueba el token la URL no se toca.
  const showLogin = !loading && (!student || errorType === 'UNAUTHORIZED')
  const showLoginRef = useRef(showLogin)
  // Vista de estudiante del docente: solo el roadmap que está editando (Mi Camino y sus lecciones), sin el resto
  // del aula (explorar, perfil, retos, eventos ni repasos).
  const teacherPreview = student?.role === 'DOCENTE' && teacherViewMode === 'student_preview'
  const teacherPreviewRef = useRef(teacherPreview)
  // Formas de nombrar en la URL el roadmap de la vista previa (UUID y slug): en ella no se puede cambiar de ruta.
  const previewRouteKeysRef = useRef<string[]>([])
  useEffect(() => {
    teacherPreviewRef.current = teacherPreview
    previewRouteKeysRef.current = teacherPreview
      ? [routeId, selectedRoute?.versionRouteId ?? '', selectedRoute?.slug ?? ''].filter(Boolean)
      : []
  }, [teacherPreview, routeId, selectedRoute])
  const previewBlocked = teacherPreview && currentView !== 'camino' && currentView !== 'leccion'
  // Al cerrar sesión no se recuerda la pantalla anterior: el siguiente ingreso va a /inicio.
  const skipReturnSave = useRef(false)

  useEffect(() => {
    showLoginRef.current = showLogin
    if (!showLogin) return
    const { pathname, search, hash } = window.location
    if (skipReturnSave.current) {
      skipReturnSave.current = false
      clearReturnPath()
    } else if (pathname !== LOGIN_PATH && pathname !== REGISTER_PATH) {
      saveReturnPath(`${pathname}${search}${hash}`)
    }
    if (pathname === REGISTER_PATH && !search && !hash) return
    if (pathname === LOGIN_PATH && search === '?registro=1' && !hash) {
      window.history.replaceState(null, '', REGISTER_PATH)
      return
    }
    if (pathname !== LOGIN_PATH || search || hash) {
      window.history.replaceState(null, '', LOGIN_PATH)
    }
  }, [showLogin])

  useEffect(() => {
    if (showLogin) return
    // Recargar /login o /register: mientras se verifica la sesión la URL se queda en esa ruta.
    if (loading && (window.location.pathname === LOGIN_PATH || window.location.pathname === REGISTER_PATH)) return
    // Hasta saber quién entró no se toca la URL: /panel-docente o /<slug>/edit no deben pasar a /inicio mientras
    // se verifica la sesión, ni la URL de un estudiante a la de un docente.
    if (!student) return

    // Docente en su panel o en los reportes: /panel-docente, /<slug>/edit mientras edita un roadmap y
    // /panel-docente/reportes[/pestaña]. La vista de estudiante se sincroniza más abajo, con sus propias URLs.
    if (student.role === 'DOCENTE' && teacherViewMode !== 'student_preview') {
      const reportSegment = TEACHER_REPORT_TABS[reportsTab]
      const target = teacherViewMode === 'reports'
        ? buildAppPath('reportes-docente', reportsTarget.ref, reportSegment)
        : teacherEdit
          ? buildAppPath('editar-roadmap', teacherEdit)
          : buildAppPath('panel-docente')
      const next = `${target}${window.location.hash}`
      const current = `${window.location.pathname}${window.location.search}${window.location.hash}`
      const key = teacherViewMode === 'reports' ? `docente|reportes:${reportsTarget.ref}:${reportSegment}` : `docente|${teacherEdit}`
      if (next !== current) {
        // Cambiar de pantalla del docente (panel, edición, reportes o volver desde la vista de estudiante) agrega una
        // entrada: atrás regresa a la anterior. Solo reemplazan: llegar desde /inicio u otra pantalla del aula,
        // cambiar de pestaña en los reportes y pasar del id al slug del mismo roadmap abierto.
        const previous = lastSyncedKey.current
        const isEdit = (k: string) => k.startsWith('docente|') && k !== 'docente|' && !k.startsWith('docente|reportes:')
        const fromTeacherScreen = previous.startsWith('docente|') || previous.startsWith('preview|')
        const tabChange = previous.startsWith('docente|reportes:') && key.startsWith('docente|reportes:')
        const sameRoadmap = isEdit(previous) && isEdit(key)
        if (key !== previous && fromTeacherScreen && !tabChange && !sameRoadmap) {
          window.history.pushState(null, '', next)
        } else {
          window.history.replaceState(null, '', next)
        }
      }
      lastSyncedKey.current = key
      return
    }

    // Vista de estudiante del docente en una pantalla que no le corresponde: vuelve al roadmap antes de tocar la URL.
    if (previewBlocked) return
    if (pendingNode) return
    if (currentView === 'leccion' && !(selectedNode && selectedRoute)) return

    // Mi Camino: la ruta mostrada usa su slug (el UUID también sigue funcionando). Mientras se cambia de área o
    // falla la red, la URL conserva la última ruta estable en vez de pasar por /mi-camino (ver routing/caminoRef.ts).
    const camino = decideCaminoRef({
      routeId,
      route: selectedRoute,
      loading,
      failed: errorType === 'NETWORK',
      stableRef: lastStableCaminoRef.current,
    })
    if (camino.stable) lastStableCaminoRef.current = camino.ref
    const routeRef = camino.ref

    const target = teacherPreview
      // Vista de estudiante del docente: /panel-docente/<ruta>/ver-estudiante[/parada/<id>], nunca las URLs del aula.
      ? currentView === 'leccion' && selectedNode && selectedRoute
        ? buildAppPath('vista-docente', selectedRoute.slug || selectedRoute.versionRouteId, selectedNode.id)
        : buildAppPath('vista-docente', routeRef)
      : currentView === 'leccion' && selectedNode && selectedRoute
      ? buildAppPath('leccion', selectedRoute.slug || selectedRoute.versionRouteId, selectedNode.id)
      : currentView === 'perfil'
        // Un alias ajeno se queda en la URL mientras se muestra el error; sin alias se usa el propio.
        ? buildAppPath('perfil', profileAlias || myAlias)
        : currentView === 'reto-diario'
          ? buildAppPath('reto-diario', retoPathDate)
          : currentView === 'repaso'
            ? buildAppPath('repaso', repasoSlug)
            : currentView === 'eventos'
              ? buildAppPath('eventos', eventoCodigo)
              : buildAppPath(currentView, currentView === 'camino' ? routeRef : '')

    const params = new URLSearchParams(window.location.search)
    params.delete('route')
    params.delete('grade')
    params.delete('area')
    const search = params.toString()
    const next = `${target}${search ? `?${search}` : ''}${window.location.hash}`
    const current = `${window.location.pathname}${window.location.search}${window.location.hash}`

    // Abrir o cerrar un repaso cuenta como cambio de pantalla: atrás vuelve a la lista de temas.
    const key = `${teacherPreview ? 'preview|' : ''}${currentView}|${currentView === 'leccion' ? selectedNode?.id ?? '' : currentView === 'repaso' ? repasoSlug : currentView === 'eventos' ? eventoCodigo : ''}`
    if (next !== current) {
      if (key !== lastSyncedKey.current) {
        window.history.pushState(null, '', next)
      } else {
        window.history.replaceState(null, '', next)
      }
    }
    lastSyncedKey.current = key
  }, [currentView, routeId, selectedRoute, selectedNode, pendingNode, profileAlias, myAlias, showLogin, loading, retoPathDate, repasoSlug, eventoCodigo, errorType, student, teacherViewMode, teacherEdit, previewBlocked, reportsTab, reportsTarget.ref, teacherPreview])

  useEffect(() => {
    if (previewBlocked) setCurrentView('camino')
  }, [previewBlocked])

  // Vista de estudiante del docente abierta desde su URL (recarga): el grado y la materia salen del roadmap cargado.
  useEffect(() => {
    if (!teacherPreview || !selectedRoute || (selectedGrade !== null && selectedCourse !== null)) return
    const code = (selectedRoute.area?.code ?? '').toUpperCase()
    setSelectedGrade(selectedRoute.grade.number)
    setSelectedCourse(code.includes('COM') ? 'COMUNICACION' : code.includes('CYT') ? 'CYT' : code.includes('MAT') ? 'MATEMATICA' : code)
  }, [teacherPreview, selectedRoute, selectedGrade, selectedCourse])

  // Botón atrás o adelante: la URL manda sobre la pantalla.
  useEffect(() => {
    function handlePopState() {
      // Sin sesión, atrás/adelante no abre pantallas del aula: la URL vuelve a /login (o se queda en /register).
      if (showLoginRef.current) {
        const isAuthPath = window.location.pathname === LOGIN_PATH || window.location.pathname === REGISTER_PATH
        if (!isAuthPath || window.location.search || window.location.hash) {
          window.history.replaceState(null, '', LOGIN_PATH)
        }
        return
      }
      const parsed = parseAppPath(window.location.pathname)
      if (!parsed) return
      // Con sesión, /login o /register lleva a /inicio sin dejar la ruta en el historial.
      if (parsed.view === 'login' || parsed.view === 'register') {
        window.history.replaceState(null, '', buildAppPath('inicio'))
        setPendingNode(null)
        setSelectedNode(null)
        setCurrentView('inicio')
        return
      }
      // Vista de estudiante del docente: atrás/adelante solo se mueve dentro del roadmap que abrió desde su panel
      // (sus lecciones) o vuelve al panel. Cualquier otra URL del aula (otra ruta, explorar, perfil…) se queda en
      // ese roadmap y la URL se corrige sin agregar entradas al historial.
      const isTeacherPath = parsed.view === 'panel-docente' || parsed.view === 'editar-roadmap'
        || parsed.view === 'reportes-docente' || parsed.view === 'vista-docente'
      if (teacherPreviewRef.current && !isTeacherPath) {
        const keys = previewRouteKeysRef.current
        setPendingNode(null)
        setSelectedNode(null)
        window.history.replaceState(null, '', buildAppPath('vista-docente', keys[keys.length - 1] ?? ''))
        lastSyncedKey.current = 'preview|camino|'
        setCurrentView('camino')
        return
      }
      // Atrás/adelante entre pantallas del docente: reportes (con su pestaña) o la vista de estudiante de un roadmap.
      if (parsed.view === 'reportes-docente') {
        setPendingNode(null)
        setSelectedNode(null)
        setReportsTab(teacherReportTabFromSegment(parsed.tab))
        setReportsTarget(old => old.ref === parsed.routeId ? old : { ref: parsed.routeId })
        if (parsed.routeId) setTeacherEdit(editRefFromPreview(parsed.routeId))
        setTeacherViewMode('reports')
        setCurrentView('inicio')
        return
      }
      if (parsed.view === 'vista-docente') {
        if (!previewRouteKeysRef.current.includes(parsed.routeId)) setRouteId(parsed.routeId)
        setSelectedNode(null)
        setPendingNode(parsed.nodeId ? { routeId: parsed.routeId, nodeId: parsed.nodeId } : null)
        setTeacherViewMode('student_preview')
        setCurrentView('camino')
        return
      }
      if (parsed.view === 'leccion') {
        setRouteId(parsed.routeId)
        setCurrentView('camino')
        setPendingNode({ routeId: parsed.routeId, nodeId: parsed.nodeId })
        return
      }
      setPendingNode(null)
      setSelectedNode(null)
      if (parsed.view === 'camino') setRouteId(parsed.routeId)
      if (parsed.view === 'perfil') setProfileAlias(parsed.alias ?? '')
      if (parsed.view === 'reto-diario') setRetoUrlDate(parsed.date ?? '')
      if (parsed.view === 'repaso') setRepasoSlug(parsed.slug ?? '')
      if (parsed.view === 'eventos') setEventoCodigo(parsed.event ?? '')
      // Atrás/adelante en el panel docente: abre o cierra el roadmap en edición (si es estudiante, no aplica).
      if (parsed.view === 'panel-docente' || parsed.view === 'editar-roadmap') {
        setTeacherEdit(parsed.view === 'editar-roadmap' ? parsed.routeId : '')
        setTeacherViewMode('authoring')
        setCurrentView('inicio')
        return
      }
      setCurrentView(parsed.view)
    }
    window.addEventListener('popstate', handlePopState)
    return () => window.removeEventListener('popstate', handlePopState)
  }, [])

  // Roadmap disponible si la ruta seleccionada tiene paradas cargadas para interactuar
  const isRoadmapAvailable = Boolean(selectedRoute && selectedRoute.nodes && selectedRoute.nodes.length > 0)
  const isCommunityRoadmap = selectedRoute?.category === 'COMUNIDAD'
    || routes.some(r => r.versionRouteId === selectedRoute?.versionRouteId && r.category === 'COMUNIDAD')

  // Toda pantalla de carga debe ir acompañada de una carga nueva. Si solo se activaba `loading` y la ruta,
  // el grado y el curso no cambiaban (p. ej., volver a elegir la misma ruta), el efecto no se repetía y la app
  // quedaba en el esqueleto hasta pulsar F5.
  function resetView() {
    setLoading(true)
    setSlowLoading(false)
    setReloadKey(value => value + 1)
    setErrorType(null)
    setSelectedRoute(null)
    setSelectedNode(null)
  }
  function retry() {
    resetView()
  }

  // Tras iniciar sesión: vuelve a la ruta protegida que se quiso abrir (guardada en sessionStorage) o a /inicio.
  function enterAfterLogin(officialCatalog = false) {
    const saved = takeReturnPath()
    const target = saved ?? buildAppPath(officialCatalog ? 'explorar' : 'inicio')
    const parsed = parseAppPath(new URL(target, window.location.origin).pathname)
    window.history.replaceState(null, '', target)
    setPendingNode(null)
    setRouteId('')
    if (parsed?.view === 'leccion') {
      setRouteId(parsed.routeId)
      setCurrentView('camino')
      setPendingNode({ routeId: parsed.routeId, nodeId: parsed.nodeId })
      return
    }
    if (parsed?.view === 'camino') setRouteId(parsed.routeId)
    if (parsed?.view === 'perfil') setProfileAlias(parsed.alias ?? '')
    if (parsed?.view === 'reto-diario') setRetoUrlDate(parsed.date ?? '')
    if (parsed?.view === 'repaso') setRepasoSlug(parsed.slug ?? '')
    if (parsed?.view === 'eventos') setEventoCodigo(parsed.event ?? '')
    setTeacherEdit(parsed?.view === 'editar-roadmap' ? parsed.routeId
      : parsed?.view === 'vista-docente' || parsed?.view === 'reportes-docente' ? editRefFromPreview(parsed.routeId) : '')
    // Un docente que inició sesión desde la URL de sus reportes o de su vista de estudiante vuelve a ella.
    if (parsed?.view === 'reportes-docente') {
      setReportsTab(teacherReportTabFromSegment(parsed.tab))
      setReportsTarget({ ref: parsed.routeId })
      setTeacherViewMode('reports')
    }
    if (parsed?.view === 'vista-docente') {
      setRouteId(parsed.routeId)
      if (parsed.nodeId) setPendingNode({ routeId: parsed.routeId, nodeId: parsed.nodeId })
      setTeacherViewMode('student_preview')
    }
    setCurrentView(parsed ? toAppView(parsed.view) : 'inicio')
  }

  // Repasar y jugar: abre la lista de temas (/repaso).
  function openReviewLibrary() {
    setRepasoSlug('')
    setCurrentView('repaso')
  }

  // El reto de hoy: /reto-diario, que pasa a /reto-diario/<fecha> en cuanto llega el reto.
  function openDailyChallenge() {
    setRetoUrlDate('')
    setCurrentView('reto-diario')
  }

  // Eventos de Rupi: /eventos (la lista) o /eventos/<codigo> (el evento). El avance vive en el servidor.
  function openEvent(codigo = '') {
    setEventoCodigo(codigo)
    setCurrentView('eventos')
  }

  // Mi perfil: la URL pasa a /perfil/<mi alias> (o /perfil si la sesión no trae nombre de usuario).
  function openMyProfile() {
    setProfileAlias('')
    setCurrentView('perfil')
  }

  function handleSelectGradeAndCourse(gradeNumber: number | null, courseCode: string | null) {
    setSelectedGrade(gradeNumber)
    setSelectedCourse(courseCode)
    setRouteId('')
    setCurrentView('camino')
    resetView()
    writeStorage('rupi_selected_grade', gradeNumber != null ? String(gradeNumber) : null)
    writeStorage('rupi_selected_course', courseCode)
  }

  function handleJoinedClass(result: JoinByCodeResult) {
    const areaUpper = result.area.code.toUpperCase()
    let courseCode = 'MATEMATICA'
    if (areaUpper.includes('COM')) {
      courseCode = 'COMUNICACION'
    } else if (areaUpper.includes('CYT')) {
      courseCode = 'CYT'
    }
    handleSelectGradeAndCourse(result.grade.number, courseCode)
    setRouteId(result.versionRouteId)
    setCurrentView('camino')
    setReloadKey(value => value + 1)
  }

  async function handleLogout() {

    setSessionBusy(true)
    resetView()
    setSessionNotice(null)
    try {
      await logout()
      // Termina en /login y el próximo ingreso no vuelve a la pantalla de esta sesión.
      skipReturnSave.current = true
      clearReturnPath()
      // En tabletas compartidas, el siguiente alumno no debe heredar grado ni curso.
      clearStoredNavigation()
      setStudent(null)
      setRoutes([])
      setBadges([])
      setRouteId('')
      setSelectedGrade(null)
      setSelectedCourse(null)
      setTeacherViewMode('authoring')
      setReportsTab('results')

      setErrorType('UNAUTHORIZED')
      setReloadKey(value => value + 1)
    } catch {
      setErrorType('NETWORK')
      setLoading(false)
    } finally {
      setSessionBusy(false)
    }
  }

  async function handleLogin(username: string, password: string, totpCode?: string) {
    setSessionBusy(true)
    setErrorType(null)
    try {
      const current = await login(username, password, totpCode)
      setSessionNotice(null)
      clearStoredNavigation()
      resetView()
      setStudent(current)
      setTeacherViewMode('authoring')
      setRoutes([]); setSelectedGrade(null); setSelectedCourse(null)
      enterAfterLogin(current.role === 'ESTUDIANTE' && !current.schoolName && !current.institutionName)
      setReloadKey(value => value + 1)
    } catch (error) {
      setLoading(false)
      throw error
    } finally {
      setSessionBusy(false)
    }
  }

  async function handleLoginDemo() {
    setSessionBusy(true)
    try {
      const current = await loginDemo()
      setSessionNotice(null)
      clearStoredNavigation()
      resetView()
      setStudent(current)
      setTeacherViewMode('authoring')
      setRoutes([]); setSelectedGrade(null); setSelectedCourse(null)
      enterAfterLogin()
      setReloadKey(value => value + 1)
    } catch {
      setErrorType('NETWORK')
      setLoading(false)
    } finally {
      setSessionBusy(false)
    }
  }

  // Estado de carga inicial (todavía no hay sesión cargada). Con el aula ya abierta, un cambio de ruta
  // se muestra dentro de Mi Camino y no reemplaza toda la pantalla.
  if (loading && !student) {
    return (
      <div className="app-loading-screen" aria-busy="true">
        <p role="status">Cargando tu aula y tu progreso…</p>
        {slowLoading && (
          <div className="app-loading-slow" role="alert">
            <p>La conexión está lenta. Tu avance sigue guardado.</p>
            <button type="button" className="status-action-btn" onClick={retry}>
              <RefreshCw aria-hidden="true" />Reintentar
            </button>
          </div>
        )}
        <RoadmapSkeleton />
      </div>
    )
  }

  // 1. Pantalla de inicio de sesión: sin barra de navegación escolar
  if (!student || errorType === 'UNAUTHORIZED') {
    return (
      <LoginView
        onLogin={handleLogin}
        onLoginDemo={handleLoginDemo}
        sessionBusy={sessionBusy}
        demoAvailable={demoAvailable}
        serviceError={errorType === 'NETWORK' ? 'No pudimos conectar con tu aula. Comprueba que el servidor esté disponible y vuelve a intentar.' : null}
        sessionNotice={sessionNotice}
      />
    )
  }

  if (student.role === 'DOCENTE' && teacherViewMode === 'reports') {
    return (
      <TeacherReportsView
        roadmapRef={reportsTarget.ref}
        initialRouteId={reportsTarget.routeId}
        initialGrade={reportsTarget.grade}
        teacherName={student.name}
        tab={reportsTab}
        onTabChange={setReportsTab}
        onBack={() => {
          setReportsTarget({ ref: '' })
          setTeacherViewMode('authoring')
        }}
        onLogout={handleLogout}
      />
    )
  }

  // 1.5 Panel de Autoría para Docentes (HU-05)
  if (student.role === 'DOCENTE' && teacherViewMode === 'authoring') {
    return (
      <TeacherAuthoringView
        editRef={teacherEdit}
        onEditRefChange={setTeacherEdit}
        onOpenReports={(versionRouteId, gradeNum) => {
          // Los reportes son del roadmap abierto en el panel: su slug (o id) queda en la URL.
          setReportsTarget({ ref: teacherEdit || versionRouteId || '', routeId: versionRouteId, grade: gradeNum })
          setReportsTab('results')
          setTeacherViewMode('reports')
        }}
        teacherName={student.name}
        schoolName={student.schoolName || student.institutionName || 'Aprendo por mi cuenta'}
        onLogout={handleLogout}
        onSwitchToStudentView={(targetRouteId, gradeNum, areaCode) => {
          setTeacherViewMode('student_preview')
          if (targetRouteId) {
            // Carga nueva aunque la ruta sea la misma de la vista previa anterior: sin esto quedaba la ruta vieja o el esqueleto.
            resetView()
            setRouteId(targetRouteId)
            if (gradeNum) setSelectedGrade(gradeNum)
            if (areaCode) {
              const code = areaCode.toUpperCase()
              let normalized = code
              if (code.includes('COM')) normalized = 'COMUNICACION'
              else if (code.includes('CYT')) normalized = 'CYT'
              else if (code.includes('MAT')) normalized = 'MATEMATICA'
              setSelectedCourse(normalized)
            }
            setCurrentView('camino')
          } else {
            if (selectedGrade === null) setSelectedGrade(2)
            if (selectedCourse === null) setSelectedCourse('MATEMATICA')
          }
        }}
      />
    )
  }

  // 2. Pantalla de selección de grado y materias de Primaria: aislada y enfocada
  // (no en la vista de estudiante del docente: al recargar su URL el grado sale del propio roadmap).
  if ((selectedGrade === null || selectedCourse === null) && !teacherPreview) {
    return (
      <>
        <GradeSelectView
          student={student}
          routes={routes}
          initialGrade={selectedGrade}
          onSelectGradeAndCourse={handleSelectGradeAndCourse}
          onSelectEnrolledRoute={(versionRouteId, gradeNumber, courseCode) => {
            // También fija el grado: con `selectedGrade` en null la app volvía a esta pantalla tras cargar la ruta.
            handleSelectGradeAndCourse(gradeNumber, courseCode)
            setRouteId(versionRouteId)
            setCurrentView('camino')
          }}
          onLogout={handleLogout}
          onOpenJoinModal={() => setJoinModalOpen(true)}
          onBackToTeacherAuthoring={student.role === 'DOCENTE' ? () => setTeacherViewMode('authoring') : undefined}
        />
        <JoinClassModal
          isOpen={joinModalOpen}
          onClose={() => setJoinModalOpen(false)}
          onJoined={handleJoinedClass}
        />
      </>
    )
  }


  const routeSwitchActions = (
                <div className="course-heading-meta route-switch-actions">
                  {student.role === 'ESTUDIANTE' && (
                    <>
                      <button
                        type="button"
                        className="course-switch-tab review-nav"
                        onClick={openDailyChallenge}
                      >
                        <Puzzle size={18} aria-hidden="true" />
                        <span>Reto diario</span>
                      </button>
                      <button
                        type="button"
                        className="course-switch-tab review-nav"
                        onClick={() => openEvent()}
                      >
                        <Sparkles size={18} aria-hidden="true" />
                        <span>Eventos</span>
                      </button>
                      <button
                        type="button"
                        className="course-switch-tab review-nav"
                        onClick={openReviewLibrary}
                      >
                        <Gamepad2 size={18} aria-hidden="true" />
                        <span>Repasar y jugar</span>
                      </button>
                    </>
                  )}
                  <button
                    type="button"
                    className="change-grade-btn"
                    onClick={() => setCurrentView('explorar')}
                    title="Explorar otros roadmaps de RUPI o Comunidad y Profesores"
                    aria-label="Cambiar roadmap"
                  >
                    <Compass size={16} aria-hidden="true" />
                    <span>Cambiar roadmap</span>
                  </button>
                </div>
  )

  // 3. Aula escolar con barra de navegación y control de acceso a roadmaps
  return (
    <div className="app-shell">
      <a href="#main-content" className="skip-link">
        Saltar al contenido principal
      </a>
      <aside className="sidebar">
        <a className="brand" href="#main-content" aria-label="Rupi, inicio">
          <img className="brand-logo" src="/rupi-logo.jpg" alt="" />
          <span>
            rupi<span className="brand-dot">.</span>
          </span>
        </a>
        {!teacherPreview && <div className="school-label">MI ESPACIO</div>}
        {/* En la vista de estudiante del docente no hay pestañas: solo se ve el roadmap que está editando. */}
        {!teacherPreview && (
        <nav className="main-nav" aria-label="Navegación principal">
          <button
            type="button"
            className={`nav-item ${currentView === 'camino' ? 'selected' : ''}`}
            onClick={() => setCurrentView('camino')}
            aria-current={currentView === 'camino' ? 'page' : undefined}
          >
            <House aria-hidden="true" />
            <span>Mi Camino</span>
          </button>
          <button
            type="button"
            className={`nav-item ${currentView === 'explorar' ? 'selected' : ''}`}
            onClick={() => setCurrentView('explorar')}
            aria-current={currentView === 'explorar' ? 'page' : undefined}
            aria-label="Explorar Roadmaps"
          >
            <Compass aria-hidden="true" />
            <span>Explorar<span className="nav-label-extra"> Roadmaps</span></span>
          </button>
          <button
            type="button"
            className="nav-item"
            onClick={() => setShowLeaderboard(true)}
            title="Ver la Tabla de Logros y Posiciones del Aula"
          >
            <Trophy aria-hidden="true" />
            <span>Tabla de Aula</span>
          </button>
        </nav>
        )}
        <div className="sidebar-bottom">
          <div className="profile-top-group">
            {teacherPreview ? (
              <div className="profile-student-card is-static">
                <StudentAvatar name={student.name} role={student.role} size="sm" showBadge />
                <span className="profile-text-col">
                  <b className="profile-student-name">{student.name}</b>
                  <small className="profile-school-name">Docente</small>
                </span>
              </div>
            ) : (
            <button
              type="button"
              className={`profile-student-card ${currentView === 'perfil' ? 'active-profile' : ''}`}
              onClick={openMyProfile}
              aria-label={`Ver perfil y panel de ${student.name}`}
              title={`Ver perfil y panel de ${student.name}`}
            >
              <StudentAvatar
                name={student.name}
                role={student.role}
                size="sm"
                showBadge
              />
              <span className="profile-text-col">
                <b className="profile-student-name">{student.name}</b>
                <small className="profile-school-name">
                  {student.role === 'DOCENTE' ? 'Docente' : `${studentEnrolledGrade}.° de Primaria`}
                </small>
              </span>
            </button>
            )}
            <button
              className="profile-logout-btn"
              type="button"
              disabled={loading || sessionBusy}
              onClick={() => void handleLogout()}
              aria-label={`Cerrar sesión de ${student.name}`}
              title="Cerrar sesión"
            >
              <LogOut size={16} aria-hidden="true" />
              <span>Cerrar sesión</span>
            </button>
          </div>
        </div>
      </aside>

      <main className="main-content" id="main-content">
        {student.role === 'DOCENTE' && (
          <div className="teacher-preview-topbar" role="status">
            <div className="teacher-preview-info">
              <GraduationCap size={18} aria-hidden="true" />
              <span>
                <strong>Modo Previsualización Docente:</strong> Estás probando la experiencia interactiva como un estudiante.
              </span>
            </div>
            <button
              type="button"
              className="back-to-authoring-btn"
              onClick={() => setTeacherViewMode('authoring')}
              title="Regresar a diseñar y editar tus roadmaps"
            >
              <Compass size={16} aria-hidden="true" />
              <span>Volver a Panel de Autoría</span>
            </button>
          </div>
        )}

        {/* Pantalla 1: Explorar Roadmaps (Oficial CNEB 1.°-6.° vs Comunidad/Profesores) */}
        {/* Cada pantalla entra con el mismo movimiento que el cambio de ruta y reserva alto (view-stage). */}
        {currentView === 'explorar' && (
          <div className="view-stage route-enter">
          <ExploreRoadmapsView
            currentGrade={studentEnrolledGrade}
            currentCourse={selectedCourse}
            enrolledRoutes={routes}
            onSelectRoute={(versionRouteId, gradeNumber, areaCode) => {
              if (gradeNumber != null) {
                setSelectedGrade(gradeNumber)
                writeStorage('rupi_selected_grade', String(gradeNumber))
              }
              if (areaCode) {
                const code = areaCode.toUpperCase()
                let normalized: string
                if (code.includes('COM')) normalized = 'COMUNICACION'
                else if (code.includes('CYT')) normalized = 'CYT'
                else if (code.includes('MAT')) normalized = 'MATEMATICA'
                else normalized = code
                setSelectedCourse(normalized)
                writeStorage('rupi_selected_course', normalized)
              }
              setRouteId(versionRouteId)
              resetView()
              setCurrentView('camino')
            }}
            onOpenJoinModal={() => setJoinModalOpen(true)}
          />
          </div>
        )}

        {/* Perfil de otra cuenta o inexistente: no se muestran los datos del usuario con sesión. */}
        {currentView === 'perfil' && foreignProfile && (
          <NotFoundPanel
            id="profile-not-found-title"
            title="No encontramos este perfil"
            message="Ese enlace no corresponde a tu cuenta o el perfil no existe."
            primary={{
              label: 'Ir a mi perfil',
              icon: <ArrowLeft size={16} aria-hidden="true" />,
              onClick: openMyProfile,
            }}
            secondary={{
              label: 'Ir a Mi Camino',
              icon: <House size={16} aria-hidden="true" />,
              onClick: () => setCurrentView('camino'),
            }}
          />
        )}

        {/* Pantalla 2: Mi Perfil y Panel Escolar Integrado */}
        {((currentView === 'perfil' && !foreignProfile) || currentView === 'inicio') && (
          <div className="view-stage route-enter">
          <StudentProfileView
            student={student}
            enrolledGrade={studentEnrolledGrade}
            earnedBadges={badges}
            enrolledRoutes={routes}
            refreshTrigger={dailyGoalRefreshKey}
            onChangeGrade={() => {
              setSelectedGrade(null)
              setSelectedCourse(null)
              writeStorage('rupi_selected_grade', null)
              writeStorage('rupi_selected_course', null)
            }}
            onOpenJoinModal={() => setJoinModalOpen(true)}
            onOpenLeaderboard={() => setShowLeaderboard(true)}
            onOpenEvent={openEvent}
            onLogout={() => void handleLogout()}
          />
          </div>
        )}

        {currentView === 'eventos' && (
          <div className="view-stage route-enter">
            {eventoCodigo ? (
              <EventView
                key={`${student.id}|${eventoCodigo}`}
                codigo={eventoCodigo}
                onBack={() => setEventoCodigo('')}
                onProgress={() => setDailyGoalRefreshKey(n => n + 1)}
              />
            ) : (
              <div className="event-page">
                <button type="button" className="event-back" onClick={() => setCurrentView('camino')}>
                  <ArrowLeft size={20} aria-hidden="true" />
                  <span>Volver a Mi Camino</span>
                </button>
                <EventsSection key={student.id} onOpen={openEvent} refreshTrigger={dailyGoalRefreshKey} />
              </div>
            )}
          </div>
        )}

        {currentView === 'repaso' && (
          <div className="view-stage route-enter">
          <ReviewLibrary
            key={student.id}
            student={student}
            topicSlug={repasoSlug}
            onTopicChange={setRepasoSlug}
            onGoCamino={() => setCurrentView('camino')}
            onGoExplore={() => setCurrentView('explorar')}
          />
          </div>
        )}
        {currentView === 'reto-diario' && (
          <div className="view-stage route-enter">
          <DailyChallengeCard
            refreshTrigger={dailyGoalRefreshKey}
            onBack={() => setCurrentView('camino')}
            requestedDate={retoUrlDate}
            onLoadedDate={setRetoLoadedDate}
            onGoToday={() => setRetoUrlDate('')}
            onCompleted={() => {
              setDailyGoalRefreshKey(n => n + 1)
              setReloadKey(value => value + 1)
            }}
          />
          </div>
        )}

        {/* Pantalla 3: Mi Camino (Mapa interactivo despejado y enfocado en la lección actual) */}
        {currentView === 'camino' && (
          <>
            {/* Mientras llega la ruta nueva, un encabezado esqueleto reserva el mismo alto. */}
            {routeBusy && <RouteHeadingSkeleton visible={routeSkeletonVisible} />}
            {/* Ruta inexistente: sin encabezado ni barra de materias, para no aparentar una ruta cargada. */}
            {errorType !== 'NOT_FOUND' && errorType !== 'CODE_REQUIRED' && !routeBusy && (
            <section className="course-heading route-enter" aria-labelledby="course-title">
              <div className="course-heading-layout">
                <div className="course-heading-main">
                  <div className="course-grade-strip">
                    <span className="current-grade-badge">
                      <GraduationCap size={16} aria-hidden="true" />
                      <span>{selectedGrade || studentEnrolledGrade}.° de Primaria</span>
                    </span>
                    {selectedRoute && (
                      <div className="course-stats-chip" aria-label="Progreso de estrellas y experiencia">
                        <span className="stat-pill stars" title="Estrellas ganadas en esta ruta">
                          <Star size={15} fill="#ffd26a" stroke="#dca331" aria-hidden="true" />
                          <strong>{selectedRoute.progress.completedNodes}</strong>
                          <span className="stat-sep">/</span>
                          <span>{selectedRoute.progress.totalNodes}</span>
                        </span>
                        <span className="stat-pill xp" title="Puntos de experiencia acumulados">
                          <Sparkles size={14} aria-hidden="true" />
                          <strong>{selectedRoute.progress.completedNodes * 50} XP</strong>
                        </span>
                      </div>
                    )}
                  </div>
                  <h1 id="course-title">
                    {selectedRoute ? selectedRoute.title : 'Mi ruta de aprendizaje'}
                  </h1>
                </div>
                {isCommunityRoadmap && !teacherPreview && routeSwitchActions}
              </div>
            </section>
            )}

            {/* Barra interactiva única para todas las rutas (RUPI y Comunidad): materias + Reto diario + Repasar y jugar + Cambiar roadmap */}
            {errorType !== 'NOT_FOUND' && errorType !== 'CODE_REQUIRED' && !isCommunityRoadmap && !teacherPreview && (
              <nav className="course-switch-bar route-switch-bar" aria-label="Cambiar de materia">
                {!isCommunityRoadmap && (selectedGrade === 2 ? (() => {
                  const activeGrade2 = GRADE2_COURSES.find((c) => c.code === selectedCourse) ?? GRADE2_COURSES[0]
                  return (
                    <div className={`grade2-course-dropdown ${grade2MenuOpen ? 'is-open' : ''}`} ref={grade2MenuRef}>
                      <button
                        type="button"
                        className={`course-switch-tab active ${activeGrade2.cls} grade2-dropdown-trigger`}
                        aria-haspopup="listbox"
                        aria-expanded={grade2MenuOpen}
                        onClick={() => setGrade2MenuOpen((prev) => !prev)}
                        title="Elegir curso de 2.° de Primaria"
                      >
                        {renderCourseIcon(activeGrade2.code)}
                        <span>{activeGrade2.label}</span>
                        <ChevronDown size={16} className="grade2-dropdown-chevron" aria-hidden="true" />
                      </button>

                      {grade2MenuOpen && (
                        <ul className="grade2-course-menu" role="listbox" aria-label="Cursos de 2.° de Primaria">
                          {GRADE2_COURSES.map((course) => {
                            const isActive = activeGrade2.code === course.code
                            return (
                              <li key={course.code} role="option" aria-selected={isActive}>
                                <button
                                  type="button"
                                  className={`grade2-course-option ${isActive ? 'is-selected' : ''}`}
                                  onClick={() => {
                                    setGrade2MenuOpen(false)
                                    const enrolled = routes.some(
                                      (r) => r.grade.number === 2 && r.area.code.toUpperCase() === course.area
                                    )
                                    if (enrolled) {
                                      handleSelectGradeAndCourse(2, course.code)
                                    } else {
                                      setSelectedGrade(2)
                                      setSelectedCourse(course.code)
                                      setRouteId(course.routeId)
                                      setCurrentView('camino')
                                      resetView()
                                      writeStorage('rupi_selected_grade', '2')
                                      writeStorage('rupi_selected_course', course.code)
                                    }
                                  }}
                                >
                                  {renderCourseIcon(course.code)}
                                  <span className="grade2-option-label">{course.label}</span>
                                  {isActive && <Check size={16} className="grade2-option-check" aria-hidden="true" />}
                                </button>
                              </li>
                            )
                          })}
                        </ul>
                      )}
                    </div>
                  )
                })() : (
                  <>
                    <button
                      type="button"
                      className={`course-switch-tab ${selectedCourse === 'COMUNICACION' ? 'active comunicacion' : ''}`}
                      onClick={() => handleSelectGradeAndCourse(selectedGrade, 'COMUNICACION')}
                      aria-pressed={selectedCourse === 'COMUNICACION'}
                      title="Ver ruta de Comunicación"
                    >
                      <BookOpen size={18} aria-hidden="true" />
                      <span>Comunicación</span>
                    </button>

                    <button
                      type="button"
                      className={`course-switch-tab ${selectedCourse === 'MATEMATICA' ? 'active matematica' : ''}`}
                      onClick={() => handleSelectGradeAndCourse(selectedGrade, 'MATEMATICA')}
                      aria-pressed={selectedCourse === 'MATEMATICA'}
                      title="Ver ruta de Matemática"
                    >
                      <Calculator size={18} aria-hidden="true" />
                      <span>Matemática</span>
                    </button>

                    <button
                      type="button"
                      className={`course-switch-tab ${selectedCourse === 'CYT' ? 'active cyt' : ''}`}
                      onClick={() => handleSelectGradeAndCourse(selectedGrade, 'CYT')}
                      aria-pressed={selectedCourse === 'CYT'}
                      title="Ver ruta de Ciencia y Tecnología"
                    >
                      <FlaskConical size={18} aria-hidden="true" />
                      <span>Ciencia y Tecnología</span>
                    </button>
                  </>
                ))}

                {/* Mismos botones que el encabezado de las rutas de comunidad (course-switch-tab review-nav + change-grade-btn). */}
                {!isCommunityRoadmap && routeSwitchActions}
              </nav>
            )}

            {/* Contenido de la ruta: alto mínimo fijo para que el cambio no colapse la página ni mueva el scroll. */}
            <div className="route-stage" aria-busy={routeBusy}>
            {routeBusy && (
              routeSkeletonVisible ? (
                <div className="route-stage-loading">
                  <p role="status" className="route-stage-status">Cargando la ruta…</p>
                  {slowLoading && (
                    <div className="app-loading-slow" role="alert">
                      <p>La conexión está lenta. Tu avance sigue guardado.</p>
                      <button type="button" className="status-action-btn" onClick={retry}>
                        <RefreshCw aria-hidden="true" />Reintentar
                      </button>
                    </div>
                  )}
                  <RoadmapSkeleton />
                </div>
              ) : (
                <div className="route-stage-pending" aria-hidden="true" />
              )
            )}
            {!routeBusy && (
            <div className="route-stage-content route-enter">
            {/* Los errores se muestran fuera de los casos A y B: cuando fallan, no hay ruta cargada
                y antes quedaban ocultos tras «Ruta en preparación», sin opción de reintentar. */}
            {errorType === 'NETWORK' && (
              <section className="status-panel" role="alert">
                <div className="status-panel-icon error">
                  <AlertTriangle aria-hidden="true" />
                </div>
                <h2>No pudimos consultar tu progreso</h2>
                <p>Tu avance sigue guardado. Espera un momento y vuelve a intentarlo.</p>
                <button className="status-action-btn" onClick={retry}>
                  <RefreshCw aria-hidden="true" />Reintentar
                </button>
              </section>
            )}

            {errorType === 'NOT_FOUND' && (
              <NotFoundPanel
                id="route-not-found-title"
                title="No encontramos esta ruta"
                message="Revisa que el enlace esté bien escrito. Puede que la ruta ya no esté disponible o que no estés inscrito."
                primary={teacherPreview ? {
                  label: 'Volver a Panel de Autoría',
                  icon: <ArrowLeft size={16} aria-hidden="true" />,
                  onClick: () => setTeacherViewMode('authoring'),
                } : {
                  label: 'Volver a mis rutas',
                  icon: <ArrowLeft size={16} aria-hidden="true" />,
                  onClick: () => {
                    resetView()
                    setRouteId('')
                  },
                }}
                secondary={teacherPreview ? undefined : {
                  label: 'Explorar roadmaps',
                  icon: <Compass size={16} aria-hidden="true" />,
                  onClick: () => setCurrentView('explorar'),
                }}
              />
            )}

            {errorType === 'CODE_REQUIRED' && (
              <NotFoundPanel
                id="route-code-required-title"
                title="Necesitas el código de tu profesor"
                message="Esta ruta de la comunidad se abre cuando te unes con el código de clase. Pídeselo a tu docente e ingrésalo aquí."
                primary={{
                  label: 'Ingresar código',
                  icon: <KeyRound size={16} aria-hidden="true" />,
                  onClick: () => setJoinModalOpen(true),
                }}
                secondary={{
                  label: 'Volver a mis roadmaps',
                  icon: <Compass size={16} aria-hidden="true" />,
                  onClick: () => setCurrentView('explorar'),
                }}
              />
            )}

            {/* CASO A: Roadmap Habilitado para la materia y grado */}
            {isRoadmapAvailable && (
              <>

                {selectedRoute && (
                  selectedRoute.nodes.length ? (
                    <div className="adventure-layout">
                      <Roadmap
                        route={selectedRoute}
                        guideMessage={guideMessages[guideIndex]}
                        onGuideClick={() => setGuideIndex(index => (index + 1) % guideMessages.length)}
                        onSelectNode={handleOpenNode}
                      />
                      <RouteCompanion
                        route={selectedRoute}
                        onSelect={handleOpenNode}
                        teacher={student.role === 'DOCENTE'}
                        showCalendar={Boolean(
                          routes.find(r => r.versionRouteId === selectedRoute.versionRouteId)?.category === 'COMUNIDAD' ||
                          (selectedRoute as { category?: string }).category === 'COMUNIDAD' ||
                          routes.find(r => r.versionRouteId === selectedRoute.versionRouteId)?.authorName?.toUpperCase().includes('PROFESOR') ||
                          routes.find(r => r.versionRouteId === selectedRoute.versionRouteId)?.authorName?.toUpperCase().includes('CARLOS') ||
                          !['COM', 'MAT', 'CYT'].includes(selectedRoute.area?.code || '')
                        )}
                      />
                    </div>
                  ) : (
                    <section className="status-panel" role="status">
                      <h2>Esta ruta aún no tiene actividades</h2>
                      <p>Consulta con tu docente o selecciona otra ruta en el catálogo.</p>
                      <button
                        type="button"
                        className="status-action-btn"
                        onClick={() => setCurrentView('explorar')}
                      >
                        <Compass size={16} aria-hidden="true" />
                        <span>Ver catálogo de roadmaps</span>
                      </button>
                    </section>
                  )
                )}
              </>
            )}

            {/* CASO B: Sin roadmap directo para la materia y grado (también sin inscripciones: ofrece explorar o usar un código) */}
            {/* Vista de estudiante del docente con un roadmap todavía sin paradas. */}
            {!isRoadmapAvailable && errorType !== 'NETWORK' && errorType !== 'NOT_FOUND' && errorType !== 'CODE_REQUIRED' && teacherPreview && (
              <section className="status-panel" role="status">
                <h2>Este roadmap aún no tiene paradas</h2>
                <p>Agrega paradas desde el Panel de Autoría para que tus estudiantes las vean aquí.</p>
                <button type="button" className="status-action-btn" onClick={() => setTeacherViewMode('authoring')}>
                  <ArrowLeft size={16} aria-hidden="true" />
                  <span>Volver a Panel de Autoría</span>
                </button>
              </section>
            )}

            {!isRoadmapAvailable && errorType !== 'NETWORK' && errorType !== 'NOT_FOUND' && errorType !== 'CODE_REQUIRED' && !teacherPreview && (
              <section className="course-locked-panel" role="region" aria-labelledby="locked-course-title">
                <div className="course-locked-card">
                  <div className="course-locked-mascot" aria-hidden="true">
                    <RupiCharacter
                      role={
                        selectedCourse === 'COMUNICACION'
                          ? 'reader'
                          : selectedCourse === 'CYT'
                          ? 'scientist'
                          : 'mathematician'
                      }
                      mood="thinking"
                      className="locked-rupi-svg"
                    />
                  </div>

                  <div className="course-locked-content">
                    <div className="course-locked-tag">
                      <Compass size={15} aria-hidden="true" />
                      <span>EXPLORACIÓN ESCOLAR</span>
                    </div>

                    <h2 id="locked-course-title">
                      Ruta en preparación para {selectedGrade ? `${selectedGrade}.° de primaria` : 'tu grado'} · {getCourseLabel(selectedCourse)}
                    </h2>

                    <p className="locked-course-desc">
                      ¡Hola, {student.name}! Tu docente o tu escuela aún están preparando el camino para esta materia.
                      Puedes explorar el catálogo completo de roadmaps oficiales y de la comunidad, o unirte con el código que te dé tu profesor.
                    </p>

                    <div className="course-locked-actions">
                      <button
                        type="button"
                        className="go-to-math-btn"
                        onClick={() => setCurrentView('explorar')}
                        title="Explorar roadmaps oficiales y de la comunidad"
                      >
                        <Compass size={18} aria-hidden="true" />
                        <span>Explorar catálogo de roadmaps</span>
                        <ArrowRight size={18} aria-hidden="true" />
                      </button>

                      {routes.length > 0 && (
                        <button
                          type="button"
                          className="change-course-alt-btn"
                          onClick={() => {
                            const target = routes[0]
                            const courseCode = target.area.code.includes('COM')
                              ? 'COMUNICACION'
                              : target.area.code.includes('CYT')
                              ? 'CYT'
                              : 'MATEMATICA'
                            handleSelectGradeAndCourse(target.grade.number, courseCode)
                          }}
                          title="Ir a mi ruta activa"
                        >
                          <BookOpen size={16} aria-hidden="true" />
                          <span>Volver a: {routes[0].title}</span>
                        </button>
                      )}

                      <button
                        type="button"
                        className="join-code-cta-btn"
                        onClick={() => setJoinModalOpen(true)}
                        title="Ingresar código de clase docente"
                      >
                        <KeyRound size={16} aria-hidden="true" />
                        <span>Tengo un código de clase</span>
                      </button>

                      <button
                        type="button"
                        className="locked-speech-btn"
                        onClick={() => speakText(
                          `Ruta en preparación para ${selectedGrade} grado de primaria en ${getCourseLabel(selectedCourse)}. Puedes explorar el catálogo de roadmaps o ingresar un código de clase.`
                        )}
                        aria-label="Escuchar explicación de Rupi"
                        title="Escuchar explicación"
                      >
                        <Volume2 size={18} aria-hidden="true" />
                        <span>Escuchar</span>
                      </button>
                    </div>
                  </div>
                </div>
              </section>
            )}
            </div>
            )}
            </div>
          </>
        )}

        {/* Pantalla 4: Lección Escolar Dedicada (Video explicativo previo + Retos y Preguntas didácticas) */}
        {currentView === 'leccion' && selectedNode && selectedRoute && (
          <LessonScreenView
            key={selectedNode.id}
            node={selectedNode}
            route={selectedRoute}
            activity={activity}
            loading={activityLoading}
            error={activityError}
            onBackToRoadmap={() => {
              setCurrentView('camino')
              setSelectedNode(null)
            }}
            onComplete={(result) => {
              handleActivityCompleted(result)
            }}
            onGoToNextNode={(nextNode) => {
              void handleOpenNode(nextNode)
            }}
            onOpenBadges={() => handleOpenBadges()}
          />
        )}

        <footer className="page-footer">
          Hecho para aprender, crecer y descubrir <Heart aria-label="con cariño" />
        </footer>
      </main>

      {badgesModalOpen && (
        <StudentBadgesModal
          studentName={student?.name || 'Estudiante'}
          schoolName={student?.schoolName || 'Aprendo por mi cuenta'}
          gradeName={`${selectedGrade || 2}.° de primaria`}
          earnedBadges={badges}
          totalXp={ledgerXp ?? routes.reduce((acc, r) => acc + (r.completedNodes * 50), 0) + (badges.some(b => b.code === 'GRAN_TUNQUI_ORO') ? 100 : 0)}
          highlightBadge={highlightBadge}
          onClose={() => {
            setBadgesModalOpen(false)
            setHighlightBadge(null)
          }}
        />
      )}

      <JoinClassModal
        isOpen={joinModalOpen}
        onClose={() => setJoinModalOpen(false)}
        onJoined={handleJoinedClass}
      />


      <ClassroomLeaderboardModal
        isOpen={showLeaderboard}
        onClose={() => setShowLeaderboard(false)}
      />
    </div>

  )
}

export default App
