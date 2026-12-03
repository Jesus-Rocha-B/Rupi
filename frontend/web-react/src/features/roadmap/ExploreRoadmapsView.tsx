import { useState, useEffect, useMemo } from 'react'
import {
  Activity,
  AlertCircle,
  BookOpen,
  Calculator,
  CheckCircle2,
  Compass,
  Filter,
  FlaskConical,
  Globe2,
  GraduationCap,
  HeartHandshake,
  KeyRound,
  Laptop,
  Languages,
  Palette,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Sparkles,
  Users,
} from 'lucide-react'
import {
  searchAlternativeRoutes,
  enrollInRoute,
  joinRouteByCode,
  type RouteSearchResult,
  type RouteSummary,
} from '../../services/learningRoutesApi'
import { RupiCharacter } from '../../components/RupiCharacter'
import { friendlyErrorMessage } from '../../services/http'
import { ExploreSkeleton } from '../../components/ViewSkeletons'
import { useDelayedVisibility } from '../../hooks/useDelayedVisibility'
import { RoadmapCard } from '../../components/RoadmapCard'
import { useEquippedAccessories } from '../../hooks/useEquippedAccessories'
import './ExploreRoadmapsView.css'

interface ExploreRoadmapsViewProps {
  currentGrade: number | null
  currentCourse: string | null
  enrolledRoutes: RouteSummary[]
  onSelectRoute: (versionRouteId: string, gradeNumber?: number, areaCode?: string) => void
  onOpenJoinModal?: () => void
}

type CategoryTab = 'OFICIAL' | 'COMUNIDAD'

const OFFICIAL_AREA_CODES = new Set(['COM', 'MAT', 'CYT'])

const AREA_OPTIONS: {
  code: string
  label: string
  icon: typeof BookOpen
}[] = [
  { code: 'COM', label: 'Comunicación', icon: BookOpen },
  { code: 'MAT', label: 'Matemática', icon: Calculator },
  { code: 'CYT', label: 'Ciencia y Tecnología', icon: FlaskConical },
  { code: 'SOC', label: 'Personal Social', icon: Globe2 },
  { code: 'ART', label: 'Arte y Cultura', icon: Palette },
  { code: 'REL', label: 'Educación Religiosa', icon: HeartHandshake },
  { code: 'EFI', label: 'Educación Física', icon: Activity },
  { code: 'ING', label: 'Inglés', icon: Languages },
  { code: 'TOE', label: 'Tutoría', icon: Compass },
  { code: 'TIC', label: 'Computación TIC', icon: Laptop },
]

export function ExploreRoadmapsView({
  enrolledRoutes,
  onSelectRoute,
}: ExploreRoadmapsViewProps) {
  const [activeTab, setActiveTab] = useState<CategoryTab>('OFICIAL')
  const [equippedAccessories] = useEquippedAccessories()
  const [searchQuery, setSearchQuery] = useState('')
  const [filterGrade, setFilterGrade] = useState<number | null>(null)
  const [filterArea, setFilterArea] = useState<string>('TODAS')
  const [showFilters, setShowFilters] = useState(false)

  const hasActiveFilters = filterGrade !== null || filterArea !== 'TODAS'
  const [results, setResults] = useState<RouteSearchResult[]>([])
  const [loading, setLoading] = useState(true)
  const [enrollingId, setEnrollingId] = useState<string | null>(null)
  const [errorMsg, setErrorMsg] = useState<string | null>(null)
  const [catalogReloadKey, setCatalogReloadKey] = useState(0)
  // Solo mientras aún no hay tarjetas: al filtrar, las tarjetas anteriores se quedan hasta que llegan las nuevas.
  const showCatalogSkeleton = useDelayedVisibility(loading && results.length === 0 && !errorMsg)

  // Estado para unirse a rutas con código de profesor directamente desde Comunidad
  const [inlineCode, setInlineCode] = useState('')
  const [inlineJoining, setInlineJoining] = useState(false)
  const [inlineError, setInlineError] = useState<string | null>(null)
  const [inlineSuccess, setInlineSuccess] = useState<string | null>(null)

  // Mapa de rutas inscritas para búsqueda O(1) de progreso
  const enrolledMap = useMemo(() => {
    const map = new Map<string, RouteSummary>()
    for (const r of enrolledRoutes) {
      map.set(r.versionRouteId, r)
    }
    return map
  }, [enrolledRoutes])

  // Cargar catálogo de rutas según filtros
  useEffect(() => {
    let isCancelled = false
    const controller = new AbortController()

    async function fetchCatalog() {
      setLoading(true)
      setErrorMsg(null)
      try {
        const areaParam = filterArea === 'TODAS' ? undefined : filterArea
        const res = await searchAlternativeRoutes(
          {
            query: searchQuery.trim(),
            gradeNumber: filterGrade,
            area: areaParam,
            limit: 50,
          },
          undefined,
          50,
          controller.signal
        )
        if (!isCancelled) {
          setResults(res.routes || [])
        }
      } catch (error) {
        // Una cancelación (cambiar de filtro, salir de la pantalla) no es un error que mostrar.
        if (!isCancelled && !controller.signal.aborted) {
          setErrorMsg(friendlyErrorMessage(error, 'No pudimos cargar el catálogo de roadmaps. Revisa tu conexión e inténtalo de nuevo.'))
        }
      } finally {
        if (!isCancelled) {
          setLoading(false)
        }
      }
    }

    const timer = setTimeout(() => {
      void fetchCatalog()
    }, 200)

    return () => {
      isCancelled = true
      controller.abort()
      clearTimeout(timer)
    }
  }, [searchQuery, filterGrade, filterArea, catalogReloadKey])

  // Reintentar: vuelve a pedir el catálogo sin recargar la página.
  function retryCatalog() {
    setErrorMsg(null)
    setCatalogReloadKey((key) => key + 1)
  }

  // Filtrar según la pestaña activa (Roadmaps RUPI oficiales vs Comunidad / Profesores)
  const filteredRoutes = useMemo(() => {
    if (activeTab === 'OFICIAL') {
      // Rutas oficiales creadas por RUPI (1.° a 6.° de primaria)
      return results.filter((r) => r.category !== 'COMUNIDAD')
    } else {
      // Las rutas docentes solo se muestran tras unirse con el código de clase.
      return results.filter((r) =>
        (r.category === 'COMUNIDAD' || (r.authorName && !r.authorName.includes('RUPI')))
        && (r.isEnrolled || enrolledMap.has(r.versionRouteId)))
    }
  }, [results, activeTab, enrolledMap])

  // Manejar click en una tarjeta de ruta (si no está inscrita, inscribir primero y luego abrir)
  async function handleActionClick(route: RouteSearchResult) {
    const isEnrolled = route.isEnrolled || enrolledMap.has(route.versionRouteId)
    if (isEnrolled) {
      onSelectRoute(route.versionRouteId, route.gradeNumber, route.areaCode)
      return
    }

    if (route.category === 'COMUNIDAD') {
      setInlineError('Para entrar a este roadmap, ingresa el código que te dio tu profesor.')
      return
    }

    setEnrollingId(route.versionRouteId)
    try {
      const detail = await enrollInRoute(route.versionRouteId)
      // Actualizar estado local para que la tarjeta se marque como inscrita de inmediato
      setResults((prev) =>
        prev.map((r) =>
          r.versionRouteId === route.versionRouteId ? { ...r, isEnrolled: true } : r
        )
      )
      onSelectRoute(detail.versionRouteId, detail.grade?.number || route.gradeNumber, detail.area?.code || route.areaCode)
    } catch {
      // Si falla la inscripción en red, intentar navegar directamente
      onSelectRoute(route.versionRouteId, route.gradeNumber, route.areaCode)
    } finally {
      setEnrollingId(null)
    }
  }

  // Manejar ingreso de código de profesor directamente en la vista
  async function handleInlineCodeSubmit(e: React.FormEvent) {
    e.preventDefault()
    const trimmed = inlineCode.trim().toUpperCase()
    if (!trimmed || trimmed.length < 3) {
      setInlineError('Ingresa un código de clase válido (mínimo 3 letras o números).')
      return
    }
    setInlineJoining(true)
    setInlineError(null)
    setInlineSuccess(null)
    try {
      const res = await joinRouteByCode(trimmed)
      setInlineSuccess(`¡Bienvenido a tu clase! Te has unido a: ${res.routeTitle}`)
      // Actualizar resultados locales si la ruta está presente
      setResults((prev) =>
        prev.map((r) =>
          r.versionRouteId === res.versionRouteId ? { ...r, isEnrolled: true } : r
        )
      )
      setTimeout(() => {
        onSelectRoute(res.versionRouteId, res.grade?.number, res.area?.code)
      }, 1000)
    } catch (err: unknown) {
      const msg =
        err instanceof Error
          ? err.message
          : 'No encontramos un roadmap con este código. Revisa las letras o consulta con tu profesor.'
      setInlineError(msg)
    } finally {
      setInlineJoining(false)
    }
  }

  return (
    <div className="explore-view-container" id="explorar-roadmaps">
      {/* Cabecera de la sección de exploración estilo Storybook con la Mascota Rupi */}
      <header className="explore-header">
        <div className="explore-header-text">
          <h1 className="explore-title">¡Elige tu próxima gran aventura!</h1>
          <p className="explore-subtitle">
            Descubre los caminos de aprendizaje oficiales creados por RUPI o accede a las rutas creadas por tus profesores para tu aula.
          </p>
        </div>

        <div className="explore-hero-companion">
          <div className="explore-companion-balloon">
            <Sparkles size={14} className="sparkle-mini" aria-hidden="true" />
            <span>¡Hola! ¿Qué aprenderemos hoy?</span>
          </div>
          <div className="explore-companion-actions">
            <RupiCharacter mood="cheering" role="matematica" accessories={equippedAccessories} className="explore-companion-rupi" />
          </div>
        </div>
      </header>

      {/* Pestañas de Categoría: Por Defecto (RUPI) vs Comunidad / Profesores */}
      <nav className="category-tabs-nav" aria-label="Categorías de roadmaps">
        <button
          type="button"
          className={`category-tab-btn ${activeTab === 'OFICIAL' ? 'active oficial' : ''}`}
          onClick={() => {
            setActiveTab('OFICIAL')
            if (filterArea !== 'TODAS' && !OFFICIAL_AREA_CODES.has(filterArea)) {
              setFilterArea('TODAS')
            }
          }}
          aria-pressed={activeTab === 'OFICIAL'}
        >
          <GraduationCap size={20} aria-hidden="true" />
          <div className="tab-text-group">
            <strong className="tab-title">Roadmaps RUPI</strong>
            <small className="tab-desc">Rutas oficiales de 1.° a 6.° de primaria según el Currículo Nacional</small>
          </div>
        </button>

        <button
          type="button"
          className={`category-tab-btn ${activeTab === 'COMUNIDAD' ? 'active comunidad' : ''}`}
          onClick={() => setActiveTab('COMUNIDAD')}
          aria-pressed={activeTab === 'COMUNIDAD'}
        >
          <Users size={20} aria-hidden="true" />
          <div className="tab-text-group">
            <strong className="tab-title">Comunidad y Profesores</strong>
            <small className="tab-desc">Rutas de tus docentes a las que te has unido con código</small>
          </div>
        </button>
      </nav>

      {/* Barra de Filtros: Buscador + Grados + Materias */}
      <section className={`explore-filters-bar ${!showFilters ? 'is-collapsed' : ''}`} aria-label="Filtros de búsqueda">
        {/* Buscador de texto */}
        <div className="explore-search-input-wrap">
          <Search size={18} className="search-icon" aria-hidden="true" />
          <input
            type="search"
            className="explore-search-input"
            placeholder="Buscar por tema (ej. suma, cuentos, animales, ecosistema)..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            aria-label="Buscar roadmaps por tema o palabra clave"
          />
          {searchQuery && (
            <button
              type="button"
              className="clear-search-btn"
              onClick={() => setSearchQuery('')}
              aria-label="Borrar búsqueda"
              title="Borrar texto"
            >
              ×
            </button>
          )}
          <button
            type="button"
            className={`btn-toggle-filters ${showFilters ? 'is-open' : ''} ${hasActiveFilters ? 'has-active' : ''}`}
            onClick={() => setShowFilters((prev) => !prev)}
            aria-expanded={showFilters}
            aria-label={showFilters ? 'Ocultar opciones de filtros de grado y materia' : 'Mostrar opciones de filtros de grado y materia'}
            title={showFilters ? 'Ocultar opciones de filtros' : 'Mostrar opciones de filtros'}
          >
            <SlidersHorizontal size={18} aria-hidden="true" />
            {hasActiveFilters && !showFilters && (
              <span className="filter-active-dot" aria-label="Filtros aplicados" />
            )}
          </button>
        </div>

        {/* Opciones colapsables de filtros */}
        {showFilters && (
          <div className="explore-collapsible-filters">
            {/* Filtro por Grado de Primaria (1.° a 6.° y Sin grado) */}
            <div className="explore-grade-chips" role="group" aria-label="Filtrar por grado de primaria">
              <span className="chips-label">
                <Filter size={14} aria-hidden="true" /> Grado:
              </span>
              <button
                type="button"
                className={`grade-chip-btn ${filterGrade === null ? 'active' : ''}`}
                onClick={() => setFilterGrade(null)}
              >
                Todos
              </button>
              {[1, 2, 3, 4, 5, 6].map((num) => (
                <button
                  key={num}
                  type="button"
                  className={`grade-chip-btn ${filterGrade === num ? 'active' : ''}`}
                  onClick={() => setFilterGrade(num)}
                >
                  {num}.° Primaria
                </button>
              ))}
              <button
                type="button"
                className={`grade-chip-btn ${filterGrade === 0 ? 'active' : ''}`}
                onClick={() => setFilterGrade(0)}
              >
                Sin grado
              </button>
            </div>

            {/* Filtro por Materia Escolar (3 oficiales en RUPI; todas las áreas CNEB en Comunidad y Profesores) */}
            <div className="explore-area-chips" role="group" aria-label="Filtrar por materia">
              <button
                type="button"
                className={`area-chip-btn ${filterArea === 'TODAS' ? 'active' : ''}`}
                onClick={() => setFilterArea('TODAS')}
              >
                Todas las materias
              </button>
              {AREA_OPTIONS.filter((a) => activeTab === 'COMUNIDAD' || OFFICIAL_AREA_CODES.has(a.code)).map((area) => {
                const Icon = area.icon
                return (
                  <button
                    key={area.code}
                    type="button"
                    className={`area-chip-btn ${filterArea === area.code ? 'active' : ''}`}
                    onClick={() => setFilterArea(area.code)}
                  >
                    <Icon size={14} aria-hidden="true" /> {area.label}
                  </button>
                )
              })}
            </div>
          </div>
        )}
      </section>

      {/* Mensaje de error si la conexión falla */}
      {errorMsg && (
        <div className="explore-error-banner connection-error" role="alert">
          <p>{errorMsg}</p>
          <button type="button" className="status-action-btn" onClick={retryCatalog} disabled={loading}>
            <RefreshCw size={16} aria-hidden="true" />
            <span>Reintentar</span>
          </button>
        </div>
      )}

      {/* Resultados de la búsqueda */}
      <section className="explore-results-section" aria-live="polite">
        <div className="results-count-bar">
          {/* Si la carga falló no se dice «Mostrando 0»: no es que no haya roadmaps, es que no llegaron. */}
          {!errorMsg && (
            <span>
              Mostrando <strong>{filteredRoutes.length}</strong> {filteredRoutes.length === 1 ? 'roadmap' : 'roadmaps'}{' '}
              en <em>{activeTab === 'OFICIAL' ? 'Por Defecto (RUPI)' : 'Comunidad y Profesores'}</em>
            </span>
          )}
          {loading && (
            <span className="loading-indicator">
              <RefreshCw size={14} className="spin-icon" aria-hidden="true" /> Buscando rutas...
            </span>
          )}
        </div>

        {/* Sección interactiva destacada para ingresar código de profesor en la pestaña Comunidad */}
        {activeTab === 'COMUNIDAD' && (
          <div className="teacher-code-join-card" role="region" aria-label="Ingresar código de profesor">
            <div className="teacher-code-header">
              <div className="teacher-code-icon-badge" aria-hidden="true">
                <KeyRound size={26} />
              </div>
              <div className="teacher-code-titles">
                <h2 className="teacher-code-title">¿Tienes un código de tu profesor?</h2>
                <p className="teacher-code-desc">
                  Ingresa el código que te dio tu maestro o maestra para entrar a su roadmap escolar.
                </p>
              </div>
            </div>

            <form className="teacher-code-form" onSubmit={handleInlineCodeSubmit}>
              <div className="teacher-code-input-wrap">
                <KeyRound size={20} className="code-input-icon" aria-hidden="true" />
                <input
                  type="text"
                  className="teacher-code-input"
                  placeholder="Escribe el código (ej. PROFCARLOS)..."
                  value={inlineCode}
                  onChange={(e) => {
                    setInlineCode(e.target.value.toUpperCase().replace(/[^A-Z0-9_-]/g, ''))
                    setInlineError(null)
                  }}
                  maxLength={30}
                  aria-label="Código de clase del profesor"
                  autoCapitalize="characters"
                  autoComplete="off"
                  spellCheck="false"
                />
                {inlineCode && (
                  <button
                    type="button"
                    className="clear-code-btn"
                    onClick={() => {
                      setInlineCode('')
                      setInlineError(null)
                    }}
                    aria-label="Borrar código escrito"
                  >
                    ×
                  </button>
                )}
              </div>

              <button
                type="submit"
                className="btn-join-code-action"
                disabled={inlineJoining || !inlineCode.trim()}
              >
                {inlineJoining ? (
                  <>
                    <RefreshCw size={18} className="spin-icon" aria-hidden="true" />
                    <span>Verificando...</span>
                  </>
                ) : (
                  <>
                    <Sparkles size={18} aria-hidden="true" />
                    <span>Unirme al Roadmap</span>
                  </>
                )}
              </button>
            </form>

            {inlineSuccess && (
              <div className="code-feedback-alert success" role="alert">
                <CheckCircle2 size={18} aria-hidden="true" />
                <span>{inlineSuccess}</span>
              </div>
            )}
            {inlineError && (
              <div className="code-feedback-alert error" role="alert">
                <AlertCircle size={18} aria-hidden="true" />
                <span>{inlineError}</span>
              </div>
            )}
          </div>
        )}

        {/* Estado Vacío */}
        {!loading && !errorMsg && !showCatalogSkeleton && filteredRoutes.length === 0 && (
          <div className="explore-empty-state">
            <RupiCharacter mood={activeTab === 'COMUNIDAD' ? 'cheering' : 'thinking'} role="default" className="explore-empty-rupi" />
            {activeTab === 'COMUNIDAD' ? (
              <>
                <h3>Únete con el código de tu profesor</h3>
                <p>
                  Aquí aparecerán los roadmaps a los que ya te uniste. Escribe el código de clase arriba para agregar uno.
                </p>
                <div className="empty-actions">
                  {filterGrade !== null && (
                    <button
                      type="button"
                      className="btn-reset-filters"
                      onClick={() => setFilterGrade(null)}
                    >
                      Ver todos los grados
                    </button>
                  )}
                  {filterArea !== 'TODAS' && (
                    <button
                      type="button"
                      className="btn-reset-filters"
                      onClick={() => setFilterArea('TODAS')}
                    >
                      Ver todas las materias
                    </button>
                  )}
                </div>
              </>
            ) : (
              <>
                <h3>No encontramos roadmaps con estos filtros</h3>
                <p>Intenta seleccionando "Todos los grados" o borrando el texto de búsqueda.</p>
                <div className="empty-actions">
                  {searchQuery && (
                    <button
                      type="button"
                      className="btn-reset-filters"
                      onClick={() => setSearchQuery('')}
                    >
                      Borrar búsqueda
                    </button>
                  )}
                  {filterGrade !== null && (
                    <button
                      type="button"
                      className="btn-reset-filters"
                      onClick={() => setFilterGrade(null)}
                    >
                      Ver todos los grados
                    </button>
                  )}
                </div>
              </>
            )}
          </div>
        )}

        {/* Primera carga del catálogo: esqueleto de tarjetas solo si tarda más de 150 ms. */}
        {showCatalogSkeleton && <ExploreSkeleton />}

        {/* Grilla de Tarjetas de Roadmaps Ilustradas (entran escalonadas, 35 ms entre tarjetas) */}
        <div className="roadmaps-grid stagger-enter" hidden={showCatalogSkeleton}>
          {filteredRoutes.map((route) => {
            const enrolled = enrolledMap.get(route.versionRouteId)
            const isEnrolled = Boolean(route.isEnrolled || enrolled)
            const completedCount = enrolled ? enrolled.completedNodes : 0
            const totalCount = enrolled ? enrolled.totalNodes : route.totalNodes
            const isBusy = enrollingId === route.versionRouteId

            return (
              <RoadmapCard
                key={route.versionRouteId}
                route={route}
                isEnrolled={isEnrolled}
                completedNodes={completedCount}
                totalNodes={totalCount}
                isBusy={isBusy}
                onAction={() => void handleActionClick(route)}
              />
            )
          })}
        </div>
      </section>
    </div>
  )
}
