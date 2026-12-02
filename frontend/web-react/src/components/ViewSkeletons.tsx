/**
 * Esqueletos de carga de cada pantalla del aula, con un layout parecido al real y el shimmer de Rupi
 * (.skeleton-box / .skeleton-line / .skeleton-circle de App.css). Se muestran con useDelayedVisibility:
 * solo si la carga pasa de 150 ms y al menos 250 ms una vez visibles.
 */

function LoadingStatus({ label }: { label: string }) {
  return <p role="status" className="route-stage-status">{label}</p>
}

/** Explorar Roadmaps / Cambiar roadmap: buscador y tarjetas. */
export function ExploreSkeleton() {
  return (
    <div className="view-skeleton" aria-busy="true">
      <LoadingStatus label="Cargando el catálogo de roadmaps…" />
      <div className="view-skeleton-grid" aria-hidden="true">
        {Array.from({ length: 6 }, (_, index) => (
          <div key={index} className="view-skeleton-card">
            <div className="skeleton-box view-skeleton-media" />
            <div className="skeleton-line view-skeleton-pill" />
            <div className="skeleton-line view-skeleton-heading" />
            <div className="skeleton-line view-skeleton-text" />
            <div className="skeleton-box view-skeleton-button" />
          </div>
        ))}
      </div>
    </div>
  )
}

/** Reto diario: la tarjeta del reto. */
export function ChallengeSkeleton() {
  return (
    <div className="view-skeleton" aria-busy="true">
      <LoadingStatus label="Cargando el reto del día…" />
      <div className="view-skeleton-card is-wide" aria-hidden="true">
        <div className="view-skeleton-row">
          <div className="skeleton-circle view-skeleton-avatar" />
          <div className="view-skeleton-column">
            <div className="skeleton-line view-skeleton-pill" />
            <div className="skeleton-line view-skeleton-heading" />
            <div className="skeleton-line view-skeleton-text is-short" />
          </div>
        </div>
        <div className="skeleton-line view-skeleton-text" />
        <div className="skeleton-line view-skeleton-text" />
        <div className="skeleton-box view-skeleton-button" />
      </div>
    </div>
  )
}

/** Repasar y jugar: tarjeta de la parada y sus dos acciones. */
export function ReviewSkeleton({ cards = 3 }: { cards?: number }) {
  return (
    <div className="view-skeleton" aria-busy="true">
      <LoadingStatus label="Buscando los temas que ya estudiaste…" />
      <div className="view-skeleton-grid" aria-hidden="true">
        {Array.from({ length: cards }, (_, index) => (
          <div key={index} className="view-skeleton-card">
            <div className="skeleton-line view-skeleton-pill" />
            <div className="skeleton-line view-skeleton-heading" />
            <div className="skeleton-line view-skeleton-text is-short" />
            <div className="view-skeleton-actions">
              <div className="skeleton-box view-skeleton-button" />
              <div className="skeleton-box view-skeleton-button" />
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}

/** Perfil: tarjeta de perfil con avatar, datos y métricas. */
export function ProfileSkeleton() {
  return (
    <div className="view-skeleton" aria-busy="true">
      <LoadingStatus label="Cargando tu perfil…" />
      <div className="view-skeleton-card is-wide" aria-hidden="true">
        <div className="view-skeleton-row">
          <div className="skeleton-circle view-skeleton-avatar is-large" />
          <div className="view-skeleton-column">
            <div className="skeleton-line view-skeleton-heading" />
            <div className="skeleton-line view-skeleton-text is-short" />
            <div className="skeleton-line view-skeleton-pill" />
          </div>
        </div>
        <div className="view-skeleton-stats">
          <div className="skeleton-box" />
          <div className="skeleton-box" />
          <div className="skeleton-box" />
        </div>
      </div>
    </div>
  )
}
