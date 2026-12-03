/**
 * EventCard.tsx
 * Tarjeta de un evento de Rupi (panel de inicio y lista de eventos). Muestra lo mismo que la tarjeta de
 * Misiones en Android porque las dos leen el avance de la cuenta desde el servidor.
 */
import { CalendarDays, Check, Star, Target, Trophy } from 'lucide-react'
import type { EventSummary } from '../../services/eventsApi'
import { eventArt, eventAsset, eventDatesLabel, eventStatusText } from './eventText'
import './Events.css'

interface Props {
  event: EventSummary
  onOpen: (codigo: string) => void
}

export function EventCard({ event, onOpen }: Props) {
  const { progreso, estado } = event
  const art = eventArt(event.codigo)
  const ended = estado === 'TERMINADO'
  const upcoming = estado === 'PROXIMO'
  const action = progreso.completado
    ? 'Ver el evento'
    : ended || upcoming
      ? 'Ver el evento'
      : progreso.intentos > 0
        ? 'Intentar otra vez'
        : 'Entrar al evento'
  const description = progreso.completado
    ? `¡Lo lograste! Ganaste a ${event.premio?.nombre ?? 'tu premio'}.`
    : progreso.intentos > 0 && !ended
      ? 'Casi lo logras. ¡Puedes volver a intentarlo!'
      : event.descripcion

  return (
    <article className={`event-card ${progreso.completado ? 'is-done' : ''} ${ended ? 'is-ended' : ''}`} aria-labelledby={`event-${event.codigo}-title`}>
      {art && <img className="event-card-art" src={eventAsset(event.codigo, art.card)} alt="" loading="lazy" />}
      <div className="event-card-body">
        <p className="event-card-tag">
          {progreso.completado ? <Check size={14} aria-hidden="true" /> : <Star size={14} aria-hidden="true" />}
          <span>{progreso.completado ? 'Evento completado' : ended ? 'Evento terminado' : 'Evento especial'}</span>
        </p>
        <h3 id={`event-${event.codigo}-title`} className="event-card-title">{event.titulo}</h3>
        <p className="event-card-desc">{description}</p>
        <ul className="event-card-meta">
          <li>
            {progreso.completado ? <Trophy size={15} aria-hidden="true" /> : <Target size={15} aria-hidden="true" />}
            <span>{eventStatusText(event)}</span>
          </li>
          <li>
            <CalendarDays size={15} aria-hidden="true" />
            <span>{eventDatesLabel(event)}</span>
          </li>
        </ul>
        <button
          type="button"
          className={`event-btn ${progreso.completado || ended || upcoming ? 'is-leaf' : 'is-primary'}`}
          onClick={() => onOpen(event.codigo)}
        >
          {action}
        </button>
      </div>
    </article>
  )
}
