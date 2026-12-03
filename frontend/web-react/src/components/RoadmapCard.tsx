import { routeIllustration } from '../utils/routeIllustration'
import {
  BookOpen,
  Calculator,
  FlaskConical,
  GraduationCap,
  Sparkles,
  Users,
  CheckCircle2,
  ArrowRight,
  Video,
  FileCheck,
} from 'lucide-react'
import type { RouteSearchResult, RouteSummary } from '../services/learningRoutesApi'
import './RoadmapCard.css'

interface RoadmapCardProps {
  route: RouteSearchResult | RouteSummary
  isEnrolled?: boolean
  completedNodes?: number
  totalNodes?: number
  isBusy?: boolean
  onAction: () => void
}

export function RoadmapCard({
  route,
  isEnrolled = false,
  completedNodes = 0,
  totalNodes = 0,
  isBusy = false,
  onAction,
}: RoadmapCardProps) {
  // Normalizar datos entre RouteSearchResult y RouteSummary
  const title = 'title' in route ? route.title : route.routeTitle
  const gradeNumber = 'grade' in route ? route.grade.number : route.gradeNumber
  const areaCode = ('area' in route ? route.area.code : route.areaCode || '').toUpperCase()
  const areaName = 'area' in route ? route.area.name : route.areaName
  const description = 'description' in route ? route.description : null
  const category = route.category || (route.authorName?.includes('RUPI') ? 'OFICIAL' : 'COMUNIDAD')
  const authorName = route.authorName || (category === 'OFICIAL' ? 'Creado por RUPI' : 'Docente de Primaria')
  const total = totalNodes || ('totalNodes' in route ? route.totalNodes : 0)
  const completed = completedNodes || ('completedNodes' in route ? route.completedNodes : 0)
  const percent = total > 0 ? Math.min(100, Math.round((completed / total) * 100)) : 0

  const isMat = areaCode.includes('MAT')
  const isCyt = areaCode.includes('CYT')
  const isTeacherRoute = category === 'COMUNIDAD'

  return (
    <article
      className={`roadmap-card-toy ${isTeacherRoute ? 'theme-community' : isMat ? 'theme-math' : isCyt ? 'theme-cyt' : 'theme-com'}`}
      aria-label={`Roadmap de ${title}, ${gradeNumber === 0 ? 'Sin grado' : `${gradeNumber}.° de Primaria`}`}
      role="button"
      tabIndex={0}
      onClick={onAction}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault()
          onAction()
        }
      }}
    >
      {/* Ilustración de portada temática según la materia */}
      <div className="card-illustration-header" aria-hidden="true">
        <img className="card-header-art" src={route.coverUrl || routeIllustration(title, areaName)} alt="" loading="lazy" />

        {/* Badge de Grado Escolar superpuesto en la portada */}
        <span className="card-floating-grade-badge">
          <GraduationCap size={15} aria-hidden="true" />
          <span>{gradeNumber === 0 ? 'Sin grado' : `${gradeNumber}.° de Primaria`}</span>
        </span>

        {/* Píldora de Materia */}
        <span className="card-floating-area-badge">
          {isMat ? <Calculator size={15} /> : isCyt ? <FlaskConical size={15} /> : <BookOpen size={15} />}
          <span>{areaName}</span>
        </span>
      </div>

      {/* Cuerpo de la tarjeta */}
      <div className="card-toy-body">
        {/* Sello de Autoría: CNEB Oficial vs Comunidad / Docente */}
        <div className="card-author-pill-row">
          {isTeacherRoute ? (
            <span className="author-toy-pill teacher" title={`Creado por: ${authorName}`}>
              <Users size={14} aria-hidden="true" />
              <span>{authorName}</span>
            </span>
          ) : (
            <span className="author-toy-pill official" title="Creado por el equipo RUPI">
              <Sparkles size={14} aria-hidden="true" />
              <span>Creado por RUPI</span>
            </span>
          )}

          <span className="card-stops-count-pill">
            <FileCheck size={14} aria-hidden="true" />
            <span>{total} paradas</span>
          </span>
        </div>

        {/* Título de la Ruta */}
        <h3 className="card-toy-title">{title}</h3>

        {/* Descripción didáctica */}
        {description && <p className="card-toy-desc">{description}</p>}

        {/* Etiquetas de recursos didácticos incluidos */}
        <div className="card-features-row" aria-label="Recursos didácticos incluidos">
          <span className="feature-chip">
            <Video size={13} aria-hidden="true" /> Video explicativo
          </span>
          <span className="feature-chip">
            <Sparkles size={13} aria-hidden="true" /> Retos interactivos
          </span>
        </div>

        {/* Si ya está inscrita: barra de avance */}
        {isEnrolled && (
          <div className="card-enrolled-progress">
            <div className="enrolled-progress-header">
              <span className="enrolled-status-text">
                <CheckCircle2 size={14} aria-hidden="true" />
                <span>Progreso: {completed} de {total} completadas</span>
              </span>
              <strong className="enrolled-percent">{percent}%</strong>
            </div>
            <div className="enrolled-track">
              <div className="enrolled-fill" style={{ width: `${percent}%` }} />
            </div>
          </div>
        )}

        {/* Botón de Acción Táctil (Mínimo 48px de alto) */}
        <div className="card-toy-footer">
          <button
            type="button"
            className={`card-toy-btn ${isEnrolled ? 'btn-toy-continue' : isTeacherRoute ? 'btn-toy-join' : 'btn-toy-start'}`}
            disabled={isBusy}
            onClick={(e) => {
              e.stopPropagation()
              onAction()
            }}
            aria-label={`${isEnrolled ? 'Continuar ruta' : isTeacherRoute ? 'Unirme a este roadmap' : 'Empezar aventura'}: ${title}`}
          >
            {isBusy ? (
              <span>Preparando lección...</span>
            ) : isEnrolled ? (
              <>
                <span>Continuar mi aventura</span>
                <ArrowRight size={18} aria-hidden="true" />
              </>
            ) : isTeacherRoute ? (
              <>
                <span>Unirme a este roadmap</span>
                <Users size={18} aria-hidden="true" />
              </>
            ) : (
              <>
                <span>Empezar aventura</span>
                <Sparkles size={18} aria-hidden="true" />
              </>
            )}
          </button>
        </div>
      </div>
    </article>
  )
}
