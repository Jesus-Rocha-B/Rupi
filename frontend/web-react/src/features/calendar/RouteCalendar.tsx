import { EvaluationReminders } from '../reminders/EvaluationReminders'
import { RupiDateTimeField } from './RupiDateTimeField'
import { useEffect, useRef, useState } from 'react'
import { CalendarDays, Check, ChevronDown, ChevronLeft, ChevronRight, RotateCcw } from 'lucide-react'
import { calendarRequest, type Schedule, type CalendarEvent } from '../../services/calendarApi'
import { ApiError } from '../../services/learningRoutesApi'
import { limaInput, limaInstant, monthCells, occursOn, shiftMonth } from './calendarDates'
import './RouteCalendar.css'

const dateLabel = (iso: string) => new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima' }).format(new Date(iso))
const CALENDAR_ENABLED_KEY = (routeId: string) => `rupi_calendar_enabled_${routeId}`

function readCalendarEnabled(routeId: string): boolean {
  try {
    return localStorage.getItem(CALENDAR_ENABLED_KEY(routeId)) !== 'false'
  } catch {
    return true
  }
}

export function RouteCalendar({ routeId, teacher = false, compact = false }: { routeId: string; teacher?: boolean; compact?: boolean }) {
  const role = teacher ? 'teacher' : 'student'
  const [calendarEnabled, setCalendarEnabled] = useState(() => readCalendarEnabled(routeId))
  const [data, setData] = useState<Schedule | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [retry, setRetry] = useState(0)
  const [busy, setBusy] = useState(false)
  const [month, setMonth] = useState(() => limaInput(new Date().toISOString()).slice(0, 7))
  const [room, setRoom] = useState('')
  const [actionType, setActionType] = useState('TAREAS')
  const [actionOpen, setActionOpen] = useState(false)
  const [selectedTargets, setSelectedTargets] = useState<string[]>([])
  const [targetOpen, setTargetOpen] = useState(false)
  const [start, setStart] = useState('')
  const [end, setEnd] = useState('')
  const [editing, setEditing] = useState(false)
  const actionRef = useRef<HTMLDivElement>(null)
  const targetRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!actionOpen && !targetOpen) return
    function handleOutside(e: MouseEvent) {
      if (actionRef.current && !actionRef.current.contains(e.target as Node)) setActionOpen(false)
      if (targetRef.current && !targetRef.current.contains(e.target as Node)) setTargetOpen(false)
    }
    function handleEsc(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        setActionOpen(false)
        setTargetOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutside)
    document.addEventListener('keydown', handleEsc)
    return () => {
      document.removeEventListener('mousedown', handleOutside)
      document.removeEventListener('keydown', handleEsc)
    }
  }, [actionOpen, targetOpen])
  useEffect(() => {
    setCalendarEnabled(readCalendarEnabled(routeId))
    function onToggleEvent(e: Event) {
      const detail = (e as CustomEvent<{ routeId: string; enabled: boolean }>).detail
      if (detail?.routeId === routeId) setCalendarEnabled(detail.enabled)
    }
    window.addEventListener('rupi-calendar-toggle', onToggleEvent)
    return () => window.removeEventListener('rupi-calendar-toggle', onToggleEvent)
  }, [routeId])

  function handleToggleCalendar() {
    const next = !calendarEnabled
    setCalendarEnabled(next)
    try {
      localStorage.setItem(CALENDAR_ENABLED_KEY(routeId), String(next))
    } catch {
      // ignore storage errors
    }
    window.dispatchEvent(new CustomEvent('rupi-calendar-toggle', { detail: { routeId, enabled: next } }))
  }

  useEffect(() => {
    if (!calendarEnabled && !teacher) return
    const abort = new AbortController()
    calendarRequest<Schedule>(role, routeId, '', {signal: abort.signal}).then(value => {
      if (!abort.signal.aborted) { setData(value); setError('') }
    }).catch((err) => {
      if (abort.signal.aborted) return
      if (err instanceof ApiError && (err.status === 404 || err.status === 403)) {
        setData({ classrooms: [], targets: [], events: [] })
        setError('')
        return
      }
      setError('No pudimos cargar el calendario. Vuelve a intentarlo.')
    })
    return () => abort.abort()
  }, [role, routeId, retry])
  const selectedRoom = room || data?.classrooms[0]?.id || ''
  const events = selectedRoom
    ? (data?.events.filter(event => event.classroomId === selectedRoom) ?? [])
    : (data?.events ?? [])
  const visible = events.filter(event => limaInput(event.start).slice(0, 7) <= month && limaInput(event.end).slice(0, 7) >= month)
  function reset() { setEditing(false); setSelectedTargets([]); setStart(''); setEnd('') }
  function edit(event: CalendarEvent) {
    setRoom(event.classroomId); setSelectedTargets([`${event.type}:${event.targetId}`]); setStart(limaInput(event.start)); setEnd(limaInput(event.end)); setEditing(true); setMessage('Modifica las fechas y pulsa Guardar fechas.')
  }
  async function save(event: React.FormEvent) {
    event.preventDefault(); setError(''); setMessage('')
    if (selectedTargets.length === 0) { setError('Selecciona al menos un nivel disponible.'); return }
    if (!start || !end || end < start) { setError('El final debe ser igual o posterior al inicio.'); return }
    setBusy(true)
    try {
      let latestResult: Schedule | null = null
      for (const item of selectedTargets) {
        const [type, targetId] = item.split(':')
        latestResult = await calendarRequest<Schedule>('teacher', routeId, '', {method: 'PUT', body: JSON.stringify({classroomId: selectedRoom, type, targetId, start: limaInstant(start), end: limaInstant(end)})})
      }
      if (latestResult) setData(latestResult)
      setMonth(start.slice(0, 7)); reset(); setTargetOpen(false)
      setMessage(selectedTargets.length > 1 ? 'Fechas guardadas para los niveles seleccionados.' : 'Fechas guardadas. Tu ruta ya puede consultarlas.')
    } catch (err) { setError(err instanceof Error ? err.message : 'No se pudieron guardar las fechas.') }
    finally { setBusy(false) }
  }
  async function remove(event: CalendarEvent) {
    setBusy(true); setError(''); setMessage('')
    try {
      await calendarRequest('teacher', routeId, `/${encodeURIComponent(event.id)}?classroomId=${encodeURIComponent(event.classroomId)}`, {method: 'DELETE'})
      setData(prev => prev ? {...prev, events: prev.events.filter(e => e.id !== event.id)} : prev); reset(); setMessage('Fecha retirada del calendario.')
    } catch (err) { setError(err instanceof Error ? err.message : 'No se pudo retirar la fecha. Inténtalo otra vez.') }
    finally { setBusy(false) }
  }
  if (!teacher && !calendarEnabled) return null

  return <section className={`route-calendar ${compact ? 'is-compact' : ''}`} aria-label={teacher ? 'Calendario del aula' : 'Calendario de la ruta'}>
    <div className="calendar-title-bar">
      <h3>
        <span className="calendar-icon-badge" aria-hidden="true">
          <CalendarDays size={18} />
        </span>
        <span>{teacher ? 'Calendario del aula' : 'Calendario de la ruta'}</span>
      </h3>
      {teacher && (
        <button
          type="button"
          role="switch"
          aria-checked={calendarEnabled}
          className={`calendar-power-toggle ${calendarEnabled ? 'is-on' : 'is-off'}`}
          onClick={handleToggleCalendar}
          title={calendarEnabled ? 'Apagar calendario para estudiantes' : 'Prender calendario para estudiantes'}
        >
          <span className="calendar-power-track" aria-hidden="true">
            <span className="calendar-power-thumb" />
          </span>
          <span>{calendarEnabled ? 'Activado' : 'Desactivado'}</span>
        </button>
      )}
    </div>
    {!compact && <p className="calendar-subtitle">Unidades y evaluaciones · Horario de Perú</p>}
    {teacher && !calendarEnabled ? (
      <div className="calendar-no-classrooms-box">
        <p className="calendar-no-classrooms-text">
          Calendario apagado. Este roadmap no mostrará calendario en la vista web del estudiante hasta que lo vuelvas a activar.
        </p>
      </div>
    ) : <>
    {error && (
      <div className="calendar-error-box" role="alert">
        <p className="calendar-error-text">{error}</p>
        {!data && (
          <button type="button" className="calendar-retry-btn" onClick={() => setRetry(r => r + 1)}>
            <RotateCcw size={16} aria-hidden="true" />
            <span>Volver a intentar</span>
          </button>
        )}
      </div>
    )}
    {message && <p className="calendar-status-box" role="status">{message}</p>}
    {!data && !error && <p className="calendar-status-box" role="status">Cargando las fechas…</p>}
    {data && <>
      {!teacher && data.classrooms.length === 0 ? (
        <div className="calendar-status-box">
          <p style={{ margin: 0 }}>Aún no hay fechas programadas para esta ruta.</p>
        </div>
      ) : (
        <div className={teacher ? 'calendar-teacher-split' : undefined}>
          <div className="calendar-left-pane">
            {!teacher && data.classrooms.length > 1 && (
              <label>Aula<select aria-label="Aula" value={selectedRoom} disabled={busy} onChange={e => {setRoom(e.target.value); reset()}}>{data.classrooms.map(a => <option key={a.id} value={a.id}>{a.name}</option>)}</select></label>
            )}
            {!teacher && <EvaluationReminders key={routeId} routeId={routeId} classroomId={selectedRoom} />}
            <div className="calendar-grid-card">
              <div className="calendar-month">
                <button type="button" className="calendar-nav-btn" aria-label="Mes anterior" onClick={() => setMonth(m => shiftMonth(m, -1))}>
                  <ChevronLeft size={18} />
                </button>
                <strong aria-live="polite">
                  {(() => {
                    const raw = new Intl.DateTimeFormat('es-PE', { month: 'long', year: 'numeric', timeZone: 'UTC' })
                      .format(new Date(`${month}-01T12:00:00Z`))
                      .replace(' de ', ' ')
                    return raw.charAt(0).toUpperCase() + raw.slice(1)
                  })()}
                </strong>
                <button type="button" className="calendar-nav-btn" aria-label="Mes siguiente" onClick={() => setMonth(m => shiftMonth(m, 1))}>
                  <ChevronRight size={18} />
                </button>
              </div>
              <div className="calendar-grid" aria-label="Fechas del mes">
                {['Lu','Ma','Mi','Ju','Vi','Sá','Do'].map(day => <b key={day}>{day}</b>)}
                {monthCells(month).map((day, index) => { const scheduled = day ? events.filter(e => occursOn(e.start,e.end,day)) : []; return <span key={day ?? index} className={scheduled.length ? 'has-events' : ''} title={scheduled.map(e => e.title).join(', ')} aria-label={day ? `${day}${scheduled.length ? ': ' + scheduled.map(e => e.title).join(', ') : ''}` : undefined}>{day ? Number(day.slice(-2)) : ''}{scheduled.length > 0 && <small aria-hidden="true">●</small>}</span> })}
              </div>
              <p className="calendar-key">● Hay una fecha programada.</p>
            </div>
            {visible.length === 0 && <p className="calendar-status-box">No hay fechas programadas para este mes.</p>}
            <ol className="calendar-events">{visible.map(event => <li key={event.id}>
              <div className="calendar-event-head">
                <strong className="calendar-event-title">{event.title}</strong>
                <span className="calendar-kind">Tareas</span>
              </div>
              <div className="calendar-event-dates">
                <time dateTime={event.start}>{dateLabel(event.start)}</time>
                <span aria-hidden="true"> → </span>
                <time dateTime={event.end}>{dateLabel(event.end)}</time>
              </div>
              {teacher && <div className="calendar-actions"><button type="button" className="calendar-action-edit" disabled={busy} onClick={() => edit(event)}>Editar fechas</button><button type="button" className="calendar-action-remove" disabled={busy} onClick={() => remove(event)}>Retirar fecha</button></div>}
            </li>)}</ol>
          </div>

          {teacher && (
            <form className="calendar-right-form" onSubmit={save}>
              <h4>{editing ? 'Modificar fechas' : 'Programar disponibilidad'}</h4>
              {data.targets.length === 0 ? (
                <p>Agrega paradas o niveles a este roadmap para programar sus fechas.</p>
              ) : (
                <>
                  <div className="cal-fields-row cal-fields-action-row">
                    <div className="cal-field-group" ref={actionRef}>
                      <span className="cal-field-label" id="cal-action-label">Acción</span>
                      <div className={`cal-select ${actionOpen ? 'is-open' : ''}`}>
                        <button
                          type="button"
                          className="cal-select-trigger"
                          aria-haspopup="listbox"
                          aria-expanded={actionOpen}
                          aria-labelledby="cal-action-label"
                          disabled={busy}
                          onClick={() => { setActionOpen(o => !o); setTargetOpen(false) }}
                        >
                          <span className="cal-select-value">Tareas</span>
                          <ChevronDown size={16} className="cal-select-chevron" aria-hidden="true" />
                        </button>
                        {actionOpen && (
                          <ul className="cal-select-menu" role="listbox" aria-labelledby="cal-action-label">
                            <li role="option" aria-selected={actionType === 'TAREAS'}>
                              <button
                                type="button"
                                className={`cal-select-option ${actionType === 'TAREAS' ? 'is-selected' : ''}`}
                                onClick={() => { setActionType('TAREAS'); setActionOpen(false) }}
                              >
                                <span className="cal-select-option-label">Tareas</span>
                                <Check size={15} className="cal-select-check" aria-hidden="true" />
                              </button>
                            </li>
                          </ul>
                        )}
                      </div>
                    </div>

                    <div className="cal-field-group" ref={targetRef}>
                      <span className="cal-field-label" id="cal-target-label">Niveles disponibles</span>
                      <div className={`cal-select ${targetOpen ? 'is-open' : ''}`}>
                        <button
                          type="button"
                          className={`cal-select-trigger ${selectedTargets.length === 0 ? 'is-placeholder' : ''}`}
                          aria-haspopup="listbox"
                          aria-expanded={targetOpen}
                          aria-labelledby="cal-target-label"
                          disabled={busy || editing}
                          onClick={() => { setTargetOpen(o => !o); setActionOpen(false) }}
                        >
                          <span className="cal-select-value">
                            {(() => {
                              if (selectedTargets.length === 0) return 'Selecciona niveles'
                              if (selectedTargets.length === 1) {
                                const found = data.targets.find(t => `${t.type}:${t.id}` === selectedTargets[0])
                                return found ? found.title : '1 nivel seleccionado'
                              }
                              return `${selectedTargets.length} niveles seleccionados`
                            })()}
                          </span>
                          <ChevronDown size={16} className="cal-select-chevron" aria-hidden="true" />
                        </button>
                        {targetOpen && (
                          <ul className="cal-select-menu" role="listbox" aria-multiselectable="true" aria-labelledby="cal-target-label">
                            {data.targets.map(t => {
                              const val = `${t.type}:${t.id}`
                              const active = selectedTargets.includes(val)
                              return (
                                <li key={val} role="option" aria-selected={active}>
                                  <button
                                    type="button"
                                    className={`cal-select-option ${active ? 'is-selected' : ''}`}
                                    onClick={() => {
                                      setSelectedTargets(prev =>
                                        prev.includes(val) ? prev.filter(x => x !== val) : [...prev, val]
                                      )
                                    }}
                                  >
                                    <span className="cal-select-option-label">{t.title}</span>
                                    {active && <Check size={15} className="cal-select-check" aria-hidden="true" />}
                                  </button>
                                </li>
                              )
                            })}
                          </ul>
                        )}
                      </div>
                    </div>
                  </div>

                  <div className="cal-fields-row">
                    <RupiDateTimeField
                      label="Inicio (hora de Perú)"
                      value={start}
                      disabled={busy}
                      defaultTime="08:00"
                      onChange={setStart}
                    />
                    <RupiDateTimeField
                      label="Fin (hora de Perú)"
                      value={end}
                      min={start || undefined}
                      disabled={busy}
                      defaultTime="23:59"
                      alignRight
                      onChange={setEnd}
                    />
                  </div>

                  <div className="cal-form-actions">
                    <button className="calendar-save" disabled={busy || selectedTargets.length === 0}>
                      {busy ? 'Guardando…' : 'Guardar fechas'}
                    </button>
                    {editing && (
                      <button type="button" disabled={busy} onClick={reset}>
                        Cancelar edición
                      </button>
                    )}
                  </div>
                </>
              )}
            </form>
          )}
        </div>
      )}
    </>}
    </>}
  </section>
}
