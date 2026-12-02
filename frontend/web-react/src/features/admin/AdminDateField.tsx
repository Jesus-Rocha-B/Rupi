import { useEffect, useRef, useState } from 'react'
import { Calendar, ChevronLeft, ChevronRight } from 'lucide-react'

const MONTHS_ES = [
  'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
  'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre',
]
const WEEKDAYS_ES = ['Lu', 'Ma', 'Mi', 'Ju', 'Vi', 'Sa', 'Do']

function pad2(n: number): string {
  return String(n).padStart(2, '0')
}

function toIso(y: number, m: number, d: number): string {
  return `${y}-${pad2(m + 1)}-${pad2(d)}`
}

function parseIso(iso: string): { y: number; m: number; d: number } | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso)
  if (!m) return null
  return { y: Number(m[1]), m: Number(m[2]) - 1, d: Number(m[3]) }
}

function formatDisplay(iso: string): string {
  const p = parseIso(iso)
  return p ? `${pad2(p.d)}/${pad2(p.m + 1)}/${p.y}` : 'dd/mm/aaaa'
}

export function AdminDateField({
  label,
  value,
  min,
  onChange,
}: {
  label: string
  value: string
  min?: string
  onChange: (nextIso: string) => void
}) {
  const now = new Date()
  const parsed = parseIso(value)
  const [open, setOpen] = useState(false)
  const [viewYear, setViewYear] = useState(parsed?.y ?? now.getFullYear())
  const [viewMonth, setViewMonth] = useState(parsed?.m ?? now.getMonth())
  const hostRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    function onDocDown(e: MouseEvent) {
      if (hostRef.current && !hostRef.current.contains(e.target as Node)) setOpen(false)
    }
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', onDocDown)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onDocDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  function toggleOpen() {
    if (!open) {
      const base = parseIso(value)
      setViewYear(base?.y ?? now.getFullYear())
      setViewMonth(base?.m ?? now.getMonth())
    }
    setOpen(prev => !prev)
  }

  function prevMonth() {
    if (viewMonth === 0) {
      setViewMonth(11)
      setViewYear(y => y - 1)
    } else {
      setViewMonth(m => m - 1)
    }
  }

  function nextMonth() {
    if (viewMonth === 11) {
      setViewMonth(0)
      setViewYear(y => y + 1)
    } else {
      setViewMonth(m => m + 1)
    }
  }

  const firstDayJs = new Date(viewYear, viewMonth, 1).getDay()
  const leadingBlanks = (firstDayJs + 6) % 7
  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate()
  const todayIso = toIso(now.getFullYear(), now.getMonth(), now.getDate())

  const cells: Array<{ day: number; iso: string } | null> = []
  for (let i = 0; i < leadingBlanks; i++) cells.push(null)
  for (let d = 1; d <= daysInMonth; d++) cells.push({ day: d, iso: toIso(viewYear, viewMonth, d) })

  return (
    <div className="rupi-field admin-date-field" ref={hostRef}>
      <span className="admin-date-label">{label}</span>
      <button
        type="button"
        className={`admin-date-trigger ${value ? 'has-value' : ''}`}
        aria-label={`${label}: ${formatDisplay(value)}`}
        aria-expanded={open}
        onClick={toggleOpen}
      >
        <span>{formatDisplay(value)}</span>
        <Calendar size={16} aria-hidden="true" />
      </button>

      {open && (
        <div className="admin-date-popover" role="dialog" aria-label={`Calendario para ${label}`}>
          <div className="admin-date-head">
            <button type="button" className="admin-date-nav" onClick={prevMonth} aria-label="Mes anterior">
              <ChevronLeft size={16} aria-hidden="true" />
            </button>
            <strong>{MONTHS_ES[viewMonth]} {viewYear}</strong>
            <button type="button" className="admin-date-nav" onClick={nextMonth} aria-label="Mes siguiente">
              <ChevronRight size={16} aria-hidden="true" />
            </button>
          </div>
          <div className="admin-date-weekdays">
            {WEEKDAYS_ES.map(w => <span key={w}>{w}</span>)}
          </div>
          <div className="admin-date-grid">
            {cells.map((cell, idx) => {
              if (!cell) return <span key={`b-${idx}`} className="admin-date-blank" />
              const disabled = Boolean(min && cell.iso < min)
              const selected = cell.iso === value
              const isToday = cell.iso === todayIso
              return (
                <button
                  key={cell.iso}
                  type="button"
                  disabled={disabled}
                  className={`admin-date-day ${selected ? 'is-selected' : ''} ${isToday ? 'is-today' : ''}`}
                  onClick={() => { onChange(cell.iso); setOpen(false) }}
                >
                  {cell.day}
                </button>
              )
            })}
          </div>
          <div className="admin-date-foot">
            <button type="button" className="admin-btn admin-btn--quiet" onClick={() => { onChange(''); setOpen(false) }}>
              Limpiar
            </button>
            <button
              type="button"
              className="admin-btn admin-btn--leaf"
              disabled={Boolean(min && todayIso < min)}
              onClick={() => { onChange(todayIso); setOpen(false) }}
            >
              Hoy
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
