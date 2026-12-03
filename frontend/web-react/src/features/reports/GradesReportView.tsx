import { ReportDownload } from './ReportDownload'
import { useEffect, useRef, useState } from 'react'
import { reportQuery } from '../../services/reportsApi'
import type { GradeCell, GradesReport } from '../../services/gradesTypes'
import { useReportData } from './useReportData'
import { sortGrades } from './gradeSorting'
import './GradesReportView.css'
import { GradingRulesTable } from './GradingRulesTable'
import { ATTEMPT_LABELS, DEFAULT_GRADING_RULES, scaleText, type GradingRules } from '../../services/gradingRulesApi'

const number = (value: number) => value.toLocaleString('es-PE', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const date = (value: string) => new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima' }).format(new Date(value))
const labels = { AD: 'Logro destacado', A: 'Logro esperado', B: 'En proceso', C: 'En inicio' }
type Selection = { student: string; unit: string; cell: GradeCell }
function GradeValue({ cell }: { cell: GradeCell }) {
  return cell.average ? <><span className={`grade-letter grade-${cell.average.letter}`}>{cell.average.letter}</span><span>{number(cell.average.value)} / 20</span></> : <span>— <small>Sin calificaciones</small></span>
}
function GradeDetailDialog({ selection, rules, onClose }: { selection: Selection; rules: GradingRules; onClose: () => void }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const previous = document.activeElement
    const dialog = ref.current
    dialog?.showModal()
    return () => { dialog?.close(); if (previous instanceof HTMLElement) previous.focus() }
  }, [])
  return <dialog ref={ref} className="grade-dialog" aria-labelledby="grade-detail-title" onCancel={onClose}>
    <div className="grade-dialog-heading"><h2 id="grade-detail-title">Detalle del promedio</h2><button type="button" onClick={onClose} autoFocus>Cerrar</button></div>
    <p><strong>{selection.student}</strong> · {selection.unit}</p>
    <div className="grade-value"><GradeValue cell={selection.cell} /></div>
    <p>{selection.cell.details.length} de {selection.cell.totalActivities} actividades con puntaje completo válido.</p>
    <ol className="grade-detail-list">{selection.cell.details.map(detail => <li key={detail.activityId}>
      <h3>{detail.title}</h3><p>{detail.earned.toLocaleString('es-PE')} de {detail.possible.toLocaleString('es-PE')} puntos → <strong>{number(detail.grade)} / 20</strong></p>
      <p>Respondido: {date(detail.date)} (Perú).</p>
    </li>)}</ol>
    <p>Cuenta: {ATTEMPT_LABELS[rules.attempt].toLowerCase()} de cada actividad. {rules.weight === 'IGUAL' ? 'Cada actividad pesa lo mismo; sus preguntas pesan según sus puntos.' : 'Se suman los puntos de todas las actividades y se llevan a 20.'} El promedio se calcula antes de redondear.</p>
    <p>Escala del aula: {scaleText(rules)}. Los valores se muestran con un decimal; la letra usa el valor sin redondear.</p>
  </dialog>
}
function GradesTable({ data }: { data: GradesReport }) {
  const [sortKey, setSortKey] = useState('name')
  const [ascending, setAscending] = useState(true)
  const [selection, setSelection] = useState<Selection | null>(null)
  const rows = sortGrades(data.students, sortKey, ascending)
  function sort(key: string) { if (key === sortKey) setAscending(!ascending); else { setSortKey(key); setAscending(true) } }
  const ariaSort = (key: string) => key === sortKey ? ascending ? 'ascending' as const : 'descending' as const : 'none' as const
  const arrow = (key: string) => key === sortKey ? (ascending ? '↑' : '↓') : '↕'
  const unitTitle = (id: string) => data.units.find(unit => unit.id === id)!.title
  // Celda: letra + nota, cuántas actividades cuentan y un botón pequeño para ver de dónde sale el promedio.
  const content = (cell: GradeCell, student: string, unit: string) => cell.average
    ? <div className="soft-cell">
        <span className="soft-cell-main"><span className={`grade-letter grade-${cell.average.letter}`}>{cell.average.letter}</span><b>{number(cell.average.value)}</b><span className="soft-muted">/ 20</span></span>
        <span className="soft-cell-sub">{cell.details.length} de {cell.totalActivities} actividades</span>
        <button className="soft-chip" type="button" onClick={() => setSelection({ cell, student, unit })}
          aria-label={`${student}, ${unit}: ${cell.average.letter}, ${number(cell.average.value)} sobre 20. Ver detalle`}>Ver detalle</button>
      </div>
    : <span className="soft-muted">Sin calificaciones</span>
  if (!data.units.length) return <p className="report-empty">Esta ruta todavía no tiene unidades curriculares válidas vinculadas a sus paradas.</p>
  if (!data.students.length) return <p className="report-empty">No hay estudiantes activos en esta aula.</p>
  return <>
    <p role="status" className="report-note">{rows.length} {rows.length === 1 ? 'estudiante' : 'estudiantes'} · Pulsa el nombre de una columna para ordenar. Sin calificaciones va al final.</p>
    <div className="soft-table-wrap grade-table" role="region" aria-label="Calificaciones por estudiante y unidad" tabIndex={0}>
      <table className="soft-table" aria-describedby="grade-criteria"><caption className="visually-hidden">Promedios por unidad · {data.classroom.name} · {data.route.title}</caption>
        <thead><tr><th scope="col" aria-sort={ariaSort('name')}><button type="button" className="soft-sort" onClick={() => sort('name')}>Estudiante <span aria-hidden="true">{arrow('name')}</span></button></th>
          {data.units.map(unit => <th key={unit.id} scope="col" aria-sort={ariaSort(unit.id)}><button type="button" className="soft-sort" onClick={() => sort(unit.id)}>{unit.title} <span aria-hidden="true">{arrow(unit.id)}</span></button></th>)}</tr></thead>
        <tbody>{rows.map(row => <tr key={row.studentId}><th scope="row">{row.studentName}</th>{row.cells.map(cell => <td key={cell.unitId}>{content(cell, row.studentName, unitTitle(cell.unitId))}</td>)}</tr>)}</tbody>
      </table>
    </div>
    <div className="grade-cards">{rows.map(row => <article key={row.studentId} className="soft-card"><h3>{row.studentName}</h3>
      <dl>{row.cells.map(cell => <div key={cell.unitId}><dt>{unitTitle(cell.unitId)}</dt><dd>{content(cell, row.studentName, unitTitle(cell.unitId))}</dd></div>)}</dl></article>)}</div>
    {selection && <GradeDetailDialog selection={selection} rules={data.rules ?? DEFAULT_GRADING_RULES} onClose={() => setSelection(null)} />}
  </>
}
export function GradesReportView({ room, route, student }: { room: string; route: string; student?: string }) {
  const { data, error, retry } = useReportData<GradesReport>('/grades' + reportQuery(room, route, student))
  if (error) return <div className="report-error" role="alert"><p>{error}</p><button type="button" onClick={retry}>Volver a consultar</button></div>
  if (!data) return <p role="status">Preparando las calificaciones del aula…</p>
  const rules = data.rules ?? DEFAULT_GRADING_RULES
  return <section className="grades-report" aria-label="Calificaciones promedio">
    <div className="report-summary"><div><h2>Calificaciones promedio</h2><p>{data.classroom.name} · {data.route.title} · v{data.route.version}</p><p className="report-note">Consultado: {date(data.generatedAt)} (Perú)</p></div><div className="report-actions"><button type="button" onClick={retry}>Actualizar calificaciones</button><ReportDownload path={'/grades/export' + reportQuery(room, route, student)} filename={student ? 'rupi-calificaciones-estudiante.csv' : 'rupi-calificaciones.csv'} available={data.students.some(s => s.cells.some(c => c.average !== null))} /></div></div>
    <GradingRulesTable room={room} roomName={data.classroom.name} onApplied={retry} />
    <p className="report-note" id="grade-criteria">Letra orientativa de Rupi según la escala del aula ({scaleText(rules)}; debajo, C): {Object.entries(labels).map(([letter, label]) => `${letter} ${label.toLowerCase()}`).join(' · ')}. No sustituye la evaluación docente de competencias ni una calificación oficial del MINEDU.</p>
    {data.unassignedNodes > 0 && <p className="report-attention">{data.unassignedNodes} paradas sin unidad curricular válida quedan fuera del promedio. Revisa su vinculación.</p>}
    <GradesTable data={data} />
  </section>
}
