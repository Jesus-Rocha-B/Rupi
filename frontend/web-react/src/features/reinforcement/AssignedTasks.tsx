import { useEffect, useRef, useState } from 'react'
import { DEFAULT_GRADING_RULES } from '../../services/gradingRulesApi'
import { assignmentsRequest, assignmentState, type Assignment, type AssignmentBoard, type Candidate, type StudentAssignmentBoard } from '../../services/assignmentsApi'
import './AssignedTasks.css'

function useAssignments<T>(role: 'teacher' | 'student', path: string) {
  const [revision, setRevision] = useState(0)
  const [result, setResult] = useState<{ key: string; data?: T; error?: string }>()
  const key = role + path + revision
  useEffect(() => {
    const abort = new AbortController()
    assignmentsRequest<T>(role, path, 'GET', undefined, abort.signal)
      .then(data => { if (!abort.signal.aborted) setResult({ key, data }) })
      .catch((e: Error) => { if (!abort.signal.aborted) setResult({ key, error: e.message }) })
    return () => abort.abort()
  }, [role, path, key])
  return { data: result?.key === key ? result.data : undefined, error: result?.key === key ? result.error : undefined, reload: () => setRevision(r => r + 1) }
}
function AssignmentInfo({ task }: { task: Assignment }) {
  return <>
    <h3>{task.title}</h3><p><strong>{task.nodeTitle}</strong> · {assignmentState(task)}</p>
    <p className="assigned-instructions">{task.instructions}</p>
    <p>Material: <a href={task.url} target="_blank" rel="noopener noreferrer">{task.resourceTitle} ↗</a></p>
    <p className="assigned-note">Asignado: {new Date(task.assignedAt).toLocaleString('es-PE', { timeZone: 'America/Lima' })} (Perú).</p>
    {task.reflection && <p><strong>Lo que practiqué:</strong> {task.reflection}</p>}
  </>
}
export function TeacherAssignments({ room, route, student }: { room: string; route: string; student: string }) {
  const query = '?' + new URLSearchParams({ classroomId: room, routeId: route })
  const { data, error, reload } = useAssignments<AssignmentBoard>('teacher', query)
  const [node, setNode] = useState('')
  const [resource, setResource] = useState('')
  const [selected, setSelected] = useState<string[]>([])
  const [title, setTitle] = useState('')
  const [instructions, setInstructions] = useState('')
  const [reason, setReason] = useState('')
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')
  const [saveError, setSaveError] = useState('')
  const requestId = useRef<string | null>(null)
  const lastPayload = useRef('')
  const inFlight = useRef(false)
  const lifetime = useRef<AbortController | null>(null)
  const formRef = useRef<HTMLFormElement>(null)
  useEffect(() => { lifetime.current = new AbortController(); return () => lifetime.current?.abort() }, [])
  if (error) return <section className="assigned-tasks" role="alert"><p>{error}</p><button onClick={reload}>Reintentar refuerzos</button></section>
  if (!data) return <p role="status">Consultando necesidades y tareas de refuerzo…</p>
  const candidates = data.candidates.filter(c => !student || c.studentId === student)
  const needs = candidates.filter(c => c.status === 'REQUIERE_ATENCION')
  const nodes = [...new Map(needs.map(c => [c.nodeId, c])).values()]
  const current = nodes.find(c => c.nodeId === node)
  const options = current?.resources ?? []
  const rows = needs.filter(c => c.nodeId === node)
  const tasks = data.assignments.filter(t => !student || t.studentId === student)
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (inFlight.current) return
    const payload = { nodeId: node, resourceId: resource, students: selected, title, instructions, reason }
    const serialized = JSON.stringify(payload)
    if (lastPayload.current !== serialized || !requestId.current) { requestId.current = crypto.randomUUID(); lastPayload.current = serialized }
    inFlight.current = true; setSaving(true); setMessage(''); setSaveError('')
    try {
      const result = await assignmentsRequest<{ created: number; existing: number }>('teacher', query, 'POST', { ...payload, requestId: requestId.current }, lifetime.current?.signal)
      if (lifetime.current?.signal.aborted) return
      setMessage(result.created + ' asignaciones creadas. ' + result.existing + ' ya estaban registradas.')
      setSelected([]); requestId.current = null; reload()
    } catch (e) { if (!lifetime.current?.signal.aborted) setSaveError((e as Error).message) }
    finally { inFlight.current = false; if (!lifetime.current?.signal.aborted) setSaving(false) }
  }
  // «Preparar tarea» en una fila: deja el formulario con esa parada y ese estudiante y lleva la vista hasta él.
  function prepare(candidate: Candidate) {
    setNode(candidate.nodeId); setResource(''); setSelected([candidate.studentId])
    requestAnimationFrame(() => formRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' }))
  }
  const others = candidates.filter(c => c.status !== 'REQUIERE_ATENCION')
  const rules = data.rules ?? DEFAULT_GRADING_RULES
  return <section className="assigned-tasks soft-section" aria-labelledby="teacher-assigned-title">
    <header className="soft-section-head">
      <div><h2 id="teacher-assigned-title">Refuerzos para cada estudiante</h2>
        <p>Se sugiere refuerzo con al menos {rules.alertMinimum} {rules.alertMinimum === 1 ? 'respuesta' : 'respuestas'} y menos del {rules.alertPercent} % de aciertos en la parada. Puedes cambiarlo en «Calificaciones promedio».</p></div>
      <button type="button" className="soft-chip" disabled={saving} onClick={reload}>Actualizar</button>
    </header>
    {!data.available && <p role="status" className="soft-alert">Las asignaciones todavía no están habilitadas. El administrador debe revisar y aplicar la migración HU-20.</p>}
    {message && <p role="status" className="soft-ok">{message}</p>}{saveError && <p role="alert" className="soft-alert">{saveError}</p>}

    <h3 className="soft-title">Necesitan refuerzo <span className="soft-count">{needs.length}</span></h3>
    {needs.length ? <div className="soft-table-wrap" role="region" aria-label="Estudiantes que necesitan refuerzo" tabIndex={0}>
      <table className="soft-table"><thead><tr><th scope="col">Estudiante</th><th scope="col">Aciertos</th><th scope="col">Estado</th><th scope="col">Acción</th></tr></thead>
        <tbody>{needs.map(c => <tr key={c.studentId + c.nodeId}>
          <th scope="row"><span className="soft-row-title">{c.studentName}</span><span className="soft-cell-sub">{c.unitTitle} · {c.nodeTitle}</span></th>
          <td>{c.correct} de {c.answered}</td>
          <td><StatusPill status={c.status} /></td>
          <td><button type="button" className="soft-chip" disabled={!data.available} onClick={() => prepare(c)}>Preparar tarea</button></td>
        </tr>)}</tbody></table></div>
      : <p className="soft-empty">No hay dificultades detectadas con evidencia suficiente. Las actividades sin respuestas no se califican con cero.</p>}
    {others.length > 0 && <details className="soft-more"><summary>Ver el resto de la evidencia ({others.length})</summary>
      <div className="soft-table-wrap" role="region" aria-label="Resto de la evidencia" tabIndex={0}>
        <table className="soft-table"><thead><tr><th scope="col">Estudiante</th><th scope="col">Aciertos</th><th scope="col">Estado</th></tr></thead>
          <tbody>{others.map(c => <tr key={c.studentId + c.nodeId}>
            <th scope="row"><span className="soft-row-title">{c.studentName}</span><span className="soft-cell-sub">{c.unitTitle} · {c.nodeTitle}</span></th>
            <td>{c.answered ? `${c.correct} de ${c.answered}` : 'Sin respuestas'}</td><td><StatusPill status={c.status} /></td>
          </tr>)}</tbody></table></div>
    </details>}

    {needs.length > 0 && <form ref={formRef} className="soft-form" onSubmit={event => void submit(event)}>
      <fieldset disabled={saving || !data.available}><legend>Preparar una tarea</legend>
        <div className="soft-form-grid">
          <label>Parada que necesita refuerzo<select required value={node} onChange={e => { setNode(e.target.value); setResource(''); setSelected([]) }}>
            <option value="">Elige una parada</option>{nodes.map(n => <option key={n.nodeId} value={n.nodeId}>{n.unitTitle} · {n.nodeTitle}</option>)}
          </select></label>
          <label>Material MINEDU<select required value={resource} onChange={e => setResource(e.target.value)}><option value="">Elige un material</option>
            {options.map(r => <option key={r.id} value={r.id}>{r.title}</option>)}</select></label>
        </div>
        {current && !options.length && <p className="soft-alert">No hay materiales MINEDU adecuados en el catálogo para este grado y área.</p>}
        {rows.length > 0 && <fieldset className="soft-students"><legend>Estudiantes que recibirán esta tarea</legend>{rows.map(c => <label className="assigned-check" key={c.studentId}>
          <input type="checkbox" checked={selected.includes(c.studentId)} onChange={e => setSelected(old => e.target.checked ? [...old, c.studentId] : old.filter(id => id !== c.studentId))} />
          <span>{c.studentName}</span><span className="soft-muted">{c.correct}/{c.answered}</span></label>)}</fieldset>}
        <label>Título de la tarea<input required maxLength={180} value={title} onChange={e => setTitle(e.target.value)} /></label>
        <div className="soft-form-grid">
          <label>Instrucciones para el alumno (páginas o ejercicios del material)<textarea required maxLength={2000} value={instructions} onChange={e => setInstructions(e.target.value)} /></label>
          <label>Motivo del refuerzo<textarea required maxLength={1000} value={reason} onChange={e => setReason(e.target.value)} /></label>
        </div>
        <div className="soft-form-foot"><p className="assigned-note">No cambia las calificaciones anteriores.</p>
          <button className="soft-primary" disabled={!selected.length || !resource || saving} type="submit">{saving ? 'Asignando…' : 'Confirmar asignación'}</button></div>
      </fieldset>
    </form>}

    <h3 className="soft-title">Seguimiento de tareas <span className="soft-count">{tasks.length}</span></h3>
    {tasks.length ? <div className="soft-table-wrap" role="region" aria-label="Seguimiento de tareas" tabIndex={0}>
      <table className="soft-table"><thead><tr><th scope="col">Tarea</th><th scope="col">Estudiante</th><th scope="col">Material</th><th scope="col">Estado</th></tr></thead>
        <tbody>{tasks.map(task => <tr key={task.id}>
          <th scope="row"><span className="soft-row-title">{task.title}</span><span className="soft-cell-sub">{task.nodeTitle} · {new Date(task.assignedAt).toLocaleDateString('es-PE', { timeZone: 'America/Lima', day: 'numeric', month: 'short' })}</span>
            <details className="soft-row-more"><summary>Ver detalle</summary>
              <p className="assigned-instructions">{task.instructions}</p><p><strong>Motivo:</strong> {task.reason}</p>
              <p><strong>Al asignar:</strong> {task.correct}/{task.answered} aciertos.</p>
              {task.reflection && <p><strong>Lo que practicó:</strong> {task.reflection}</p>}
              <p className="assigned-note">Práctica con material externo: sin nota automática. La reflexión orienta tu revisión; no demuestra por sí sola dominio.</p>
            </details></th>
          <td>{task.studentName}</td>
          <td><a className="soft-link" href={task.url} target="_blank" rel="noopener noreferrer">{task.resourceTitle} ↗</a></td>
          <td><TaskPill task={task} /></td>
        </tr>)}</tbody></table></div>
      : <p className="soft-empty">Todavía no hay tareas asignadas en esta ruta.</p>}
  </section>
}
const STATUS_LABELS: Record<string, string> = {
  SIN_INSCRIPCION: 'Sin inscripción', SIN_RESPUESTAS: 'Sin respuestas', EVIDENCIA_INSUFICIENTE: 'Falta evidencia', REQUIERE_ATENCION: 'Requiere atención', EN_AVANCE: 'En avance',
}
function StatusPill({ status }: { status: string }) {
  const tone = status === 'REQUIERE_ATENCION' ? 'warn' : status === 'EN_AVANCE' ? 'ok' : 'idle'
  return <span className={`soft-pill is-${tone}`}>{STATUS_LABELS[status] ?? status}</span>
}
function TaskPill({ task }: { task: Assignment }) {
  const tone = task.completedAt ? 'ok' : task.startedAt ? 'info' : 'pending'
  return <span className={`soft-pill is-${tone}`}>{task.completedAt ? '✓ Completada' : task.startedAt ? 'En curso' : 'Pendiente'}</span>
}
function StudentTask({ task, reload }: { task: Assignment; reload: () => void }) {
  const [reflection, setReflection] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const inFlight = useRef(false)
  const lifetime = useRef<AbortController | null>(null)
  useEffect(() => { lifetime.current = new AbortController(); return () => lifetime.current?.abort() }, [])
  async function update(action: 'start' | 'complete') {
    if (inFlight.current) return
    inFlight.current = true; setBusy(true); setError('')
    try {
      await assignmentsRequest('student', '/' + encodeURIComponent(task.id) + '/' + action, 'PUT', action === 'complete' ? { reflection } : undefined, lifetime.current?.signal)
      if (!lifetime.current?.signal.aborted) reload()
    } catch (e) { if (!lifetime.current?.signal.aborted) setError((e as Error).message) }
    finally { inFlight.current = false; if (!lifetime.current?.signal.aborted) setBusy(false) }
  }
  return <article><AssignmentInfo task={task} />
    {error && <p role="alert">{error}</p>}
    {!task.completedAt && (!task.startedAt ? <button disabled={busy} onClick={() => void update('start')}>Comenzar mi práctica</button> : <>
      <label>Cuéntale a tu profe qué practicaste y qué te costó<textarea minLength={10} maxLength={1000} value={reflection} onChange={e => setReflection(e.target.value)} /></label>
      <button disabled={busy || reflection.trim().length < 10} onClick={() => void update('complete')}>{busy ? 'Guardando…' : 'Ya terminé mi práctica'}</button>
    </>)}
    <p className="assigned-note">Abrir el material no completa la tarea. Practica siguiendo las instrucciones y comparte cómo te fue. Esta práctica no cambia tu nota.</p>
  </article>
}
export function StudentAssignments() {
  const { data, error, reload } = useAssignments<StudentAssignmentBoard>('student', '')
  return <details className="assigned-tasks"><summary>Mis tareas de refuerzo</summary>
    {error && <div role="alert"><p>{error}</p><button onClick={reload}>Volver a consultar</button></div>}
    {!data && !error && <p role="status">Buscando tus tareas…</p>}
    {data && (!data.available || !data.assignments.length) && <p>Por ahora no tienes tareas de refuerzo asignadas.</p>}
    {data?.assignments.map(task => <StudentTask key={task.id} task={task} reload={reload} />)}
    {data && <button onClick={reload}>Actualizar mis tareas</button>}
  </details>
}
