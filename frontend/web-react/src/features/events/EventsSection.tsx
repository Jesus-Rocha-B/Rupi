/**
 * EventsSection.tsx
 * Lista de eventos de la cuenta (panel de inicio). Sin eventos no ocupa espacio; si la API falla, avisa sin
 * romper el resto del panel.
 */
import { useEffect, useState } from 'react'
import { Sparkles } from 'lucide-react'
import { fetchEvents, type EventSummary } from '../../services/eventsApi'
import { EventCard } from './EventCard'
import './Events.css'

interface Props {
  onOpen: (codigo: string) => void
  refreshTrigger?: number
}

export function EventsSection({ onOpen, refreshTrigger = 0 }: Props) {
  const [events, setEvents] = useState<EventSummary[] | null>(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    fetchEvents(controller.signal)
      .then((list) => {
        setEvents(list)
        setFailed(false)
      })
      .catch(() => {
        if (!controller.signal.aborted) setFailed(true)
      })
    return () => controller.abort()
  }, [refreshTrigger])

  if (failed) {
    return (
      <section className="events-section" aria-label="Eventos de Rupi">
        <p className="events-notice" role="status">No pudimos cargar los eventos. Revisa tu conexión y vuelve a intentarlo.</p>
      </section>
    )
  }
  if (!events || events.length === 0) return null

  return (
    <section className="events-section" aria-labelledby="events-section-title">
      <h2 id="events-section-title" className="events-section-title">
        <Sparkles size={20} aria-hidden="true" />
        <span>Eventos de Rupi</span>
      </h2>
      <div className="events-grid">
        {events.map((event) => (
          <EventCard key={event.codigo} event={event} onOpen={onOpen} />
        ))}
      </div>
    </section>
  )
}
