import type { ReactNode } from 'react'
import { RupiCharacter } from './RupiCharacter'

interface NotFoundAction {
  label: string
  icon?: ReactNode
  onClick: () => void
}

interface NotFoundPanelProps {
  id: string
  title: string
  message: string
  primary: NotFoundAction
  secondary?: NotFoundAction
}

/** Estado "no encontrado" de Rupi (ruta o perfil inexistente): Rupi pensativo, mensaje claro y dos salidas. */
export function NotFoundPanel({ id, title, message, primary, secondary }: NotFoundPanelProps) {
  return (
    <section className="status-panel route-not-found" role="alert" aria-labelledby={id}>
      <div className="route-not-found-mascot" aria-hidden="true">
        <RupiCharacter mood="thinking" className="route-not-found-rupi" />
      </div>
      <h2 id={id}>{title}</h2>
      <p>{message}</p>
      <div className="route-not-found-actions">
        <button type="button" className="status-action-btn" onClick={primary.onClick}>
          {primary.icon}
          <span>{primary.label}</span>
        </button>
        {secondary && (
          <button type="button" className="status-action-btn secondary" onClick={secondary.onClick}>
            {secondary.icon}
            <span>{secondary.label}</span>
          </button>
        )}
      </div>
    </section>
  )
}
