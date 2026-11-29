import { ArrowRight, Award, Feather, Play, Sparkles, Star, Volume2 } from 'lucide-react'
import { RupiCharacter } from './RupiCharacter'
import { useEquippedAccessories } from '../hooks/useEquippedAccessories'
import { speakText } from '../utils/speech'
import type { BadgeDto, RouteDetail, RouteNode } from '../services/learningRoutesApi'

type Props = {
  route: RouteDetail
  name: string
  badges?: BadgeDto[]
  onSelect?: (node: RouteNode) => void
  onOpenBadges?: () => void
}

export function RouteOverview({ route, name, badges = [], onSelect, onOpenBadges }: Props) {
  const [equippedAccessories] = useEquippedAccessories()
  const completed = route.progress.completedNodes
  const total = route.progress.totalNodes || 10
  const lastVisited = route.enrollment?.lastVisitedNodeId
    ? route.nodes.find((node) => node.id === route.enrollment.lastVisitedNodeId && node.state !== 'BLOQUEADO')
    : undefined
  const nextNode =
    lastVisited ??
    route.nodes.find((node) => node.state === 'EN_CURSO') ??
    route.nodes.find((node) => node.state === 'DISPONIBLE')

  const progressPhrase =
    completed === 0
      ? `¡Todo listo para empezar tu aventura, ${name}!`
      : completed === total
      ? `¡Increíble, ${name}! ¡Completaste todas las paradas!`
      : `¡Ya llevas ${completed} de ${total} paradas logradas, ${name}! ¡Qué gran esfuerzo!`

  const nextActionTitle = nextNode
    ? nextNode.state === 'EN_CURSO'
      ? `¡Seguir con: ${nextNode.title}!`
      : `¡Empezar: ${nextNode.title}!`
    : '¡Ver mi mapa de paradas!'

  return (
    <section className="adventure-welcome" aria-label="Resumen de tu aventura">
      <div className="welcome-compact-grid">
        {/* Columna izquierda: Saludo, Rupi y CTA principal del siguiente paso */}
        <div className="welcome-main-col">
          <div className="welcome-header-mini">
            <span className="welcome-greeting">¡Hola, {name}!</span>
            <button
              type="button"
              className="listen-greeting-btn"
              onClick={() => speakText(`${progressPhrase}. Tu siguiente paso es ${nextActionTitle}`)}
              aria-label="Escuchar tu avance y siguiente paso"
              title="Escuchar"
            >
              <Volume2 size={16} aria-hidden="true" />
            </button>
          </div>

          <h2 className="welcome-title">
            Un paso a la vez, <span className="title-highlight">descubriendo el Perú</span>.
          </h2>

          <p className="welcome-phrase">{progressPhrase}</p>

          {/* Botón táctil principal: Ver Insignias si la ruta está completa, o continuar la siguiente parada */}
          {completed === total && onOpenBadges ? (
            <div className="hero-cta-wrapper">
              <button
                type="button"
                className="hero-next-button diploma-hero-btn"
                onClick={onOpenBadges}
                aria-label="Ver mis insignias de perfil escolar"
              >
                <span className="cta-icon-box gold">
                  <Award size={20} fill="currentColor" aria-hidden="true" />
                </span>
                <span className="cta-label-group">
                  <small className="cta-kicker">¡Ruta Escolar Culminada!</small>
                  <strong className="cta-title">Ver mis Insignias de Perfil</strong>
                </span>
                <ArrowRight size={20} className="cta-arrow" aria-hidden="true" />
              </button>
            </div>
          ) : nextNode ? (
            <div className="hero-cta-wrapper">
              <button
                type="button"
                className="hero-next-button"
                onClick={() => onSelect?.(nextNode)}
                aria-label={`Continuar con: ${nextNode.title}`}
              >
                <span className="cta-icon-box">
                  <Play size={18} fill="currentColor" aria-hidden="true" />
                </span>
                <span className="cta-label-group">
                  <small className="cta-kicker">Tu siguiente paso</small>
                  <strong className="cta-title">{nextActionTitle}</strong>
                </span>
                <ArrowRight size={20} className="cta-arrow" aria-hidden="true" />
              </button>
            </div>
          ) : null}
        </div>

        {/* Columna derecha: Progreso visual con estrellas ganadas y Rupi */}
        <div className="welcome-progress-col">
          <div className="stars-progress-card" role="region" aria-label="Estrellas ganadas">
            <div className="stars-card-top">
              <span className="stars-card-label">
                <Star size={16} fill="#ffd26a" stroke="#dca331" aria-hidden="true" />
                <b>Estrellas ganadas</b>
              </span>
              <div className="stars-badges-group">
                <span className="stars-count-badge" aria-label={`${completed} de ${total} estrellas`}>
                  <b>{completed}</b>
                  <span className="stars-count-sep">/</span>
                  <span>{total}</span>
                </span>
                <span className="xp-count-badge" title="Puntos de experiencia acumulados" aria-label={`${completed * 50} puntos de experiencia`}>
                  <Sparkles size={13} aria-hidden="true" />
                  <b>{completed * 50} XP</b>
                </span>
              </div>
            </div>

            {/* Fila de estrellas: solo estrellas ganadas en dorado y vacías para las pendientes */}
            <div className="stars-track" aria-hidden="true">
              {Array.from({ length: total }).map((_, index) => {
                const isEarned = index < completed
                return (
                  <span
                    key={index}
                    className={`star-seed ${isEarned ? 'earned' : 'pending'}`}
                    title={`Parada ${index + 1}`}
                  >
                    <Star
                      size={20}
                      fill={isEarned ? '#ffd26a' : 'none'}
                      stroke={isEarned ? '#dca331' : '#b6c7b2'}
                      strokeWidth={2}
                    />
                  </span>
                )
              })}
            </div>

            {badges.length > 0 && (
              <div className="earned-badges-tray" role="region" aria-label="Insignias escolares obtenidas">
                <button
                  type="button"
                  className="badges-tray-title-btn"
                  onClick={onOpenBadges}
                  title="Abrir vitrina de insignias de perfil"
                  aria-label="Abrir vitrina de insignias de perfil"
                >
                  <Award size={14} aria-hidden="true" />
                  <b>Insignias ganadas ({badges.length}):</b>
                </button>
                <div className="badges-pill-list">
                  {badges.map((b) => (
                    <button
                      key={b.code}
                      type="button"
                      className="earned-badge-chip"
                      title={`${b.name}: ${b.description}`}
                      onClick={() => onOpenBadges && onOpenBadges()}
                    >
                      {b.icon === 'feather' ? (
                        <Feather size={14} className="badge-chip-icon" aria-hidden="true" />
                      ) : (
                        <Award size={14} className="badge-chip-icon" aria-hidden="true" />
                      )}
                      <span>{b.name}</span>
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>

          <div className="mascot-badge" aria-hidden="true">
            <RupiCharacter mood="cheering" accessories={equippedAccessories} className="mascot-img-sm" />
            <span className="mascot-cheer">¡Vamos juntos!</span>
          </div>
        </div>
      </div>
    </section>
  )
}
