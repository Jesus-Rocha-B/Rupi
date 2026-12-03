import { DEFAULT_GRADING_RULES } from '../../services/gradingRulesApi'
import { SummaryReviews } from '../visualsummary/SummaryReviews'
import { FlashcardEditor } from '../flashcards/FlashcardEditor'
import { QuizReviews } from '../quiz/QuizReview'
import { TeacherAssignments } from '../reinforcement/AssignedTasks'
import { ReportDownload } from './ReportDownload'
import { useReportData } from './useReportData'
import { GradesReportView } from './GradesReportView'
import { TutorSupportSetting } from './TutorSupportSetting'
import { useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from 'react'
import { ArrowLeft, Award, Calendar, ClipboardList, GraduationCap, Layers, LogOut, Map as MapIcon, MessageCircle } from 'lucide-react'
import { fetchTeacherRoutes } from '../../services/teacherApi'
import { StudentAvatar } from '../../components/StudentAvatar'
import type { TeacherReportTab } from '../../routing/appPaths'
import { reportQuery, type ReportClassroom, type ReportRoute, type ResultsReport, type StudentResult } from '../../services/reportsApi'
import './TeacherReportsView.css'

const labels: Record<StudentResult['status'], string> = {
  SIN_INSCRIPCION: 'Sin inscripción', SIN_RESPUESTAS: 'Sin respuestas',
  EVIDENCIA_INSUFICIENTE: 'Falta evidencia', REQUIERE_ATENCION: 'Requiere atención', EN_AVANCE: 'En avance',
}
function ReportError({ message, retry }: { message: string; retry: () => void }) {
  return <div className="report-error" role="alert"><p>{message}</p><button type="button" onClick={retry}>Volver a consultar</button></div>
}
function ReportResults({ room, route, student }: { room: string; route: string; student: string }) {
  const { data, error, retry } = useReportData<ResultsReport>(reportQuery(room, route, student))
  if (error) return <ReportError message={error} retry={retry} />
  if (!data) return <p role="status">Preparando los resultados del aula…</p>
  const attention = new Set(data.units.flatMap(unit => unit.students.filter(row => row.status === 'REQUIERE_ATENCION').map(row => row.studentId))).size
  return <div className="results-report" aria-label="Resultados del aula">
    <div className="report-summary">
      <div><h2>{data.route.title}</h2><p>{data.classroom.name} · {data.studentCount} {data.studentCount === 1 ? 'estudiante' : 'estudiantes'} · {attention} con unidades por revisar</p>
        <p className="report-note">Consultado: {new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/Lima' }).format(new Date(data.generatedAt))} (Perú)</p></div>
      <div className="report-actions"><button type="button" onClick={retry}>Actualizar reporte</button>
        <ReportDownload path={'/export' + reportQuery(room, route, student)} filename={student ? 'rupi-resultados-estudiante.csv' : 'rupi-resultados.csv'} available={data.units.some(u => u.students.some(s => s.answered > 0 || s.completedNodes > 0))} /></div>
    </div>
    <details className="report-criteria" id="report-criteria">
      <summary>Cómo leer los resultados</summary>
      <p>Se señala atención cuando hay al menos {(data.rules ?? DEFAULT_GRADING_RULES).alertMinimum} preguntas respondidas y menos del {(data.rules ?? DEFAULT_GRADING_RULES).alertPercent} % de aciertos (regla del aula, se ajusta en «Calificaciones promedio»). Una unidad sin respuestas no se considera de bajo rendimiento. El avance de paradas y los aciertos se muestran por separado.</p>
      <p>Las competencias señaladas pertenecen a la unidad: la alerta es indirecta y orienta tu revisión. Las preguntas todavía no califican competencias individuales. Se incluyen preguntas de opción única y verdadero/falso que pueden atribuirse a esta ruta.</p>
    </details>
    {data.units.length === 0 && <p>Esta ruta todavía no tiene paradas para resumir.</p>}
    {data.units.map((unit, index) => <details className="report-unit" key={unit.id} open={index === 0}>
      <summary><span>{unit.title}</span>{' '}<span className={unit.attentionCount > 0 ? 'report-attention' : 'report-note'}>{unit.attentionCount > 0 ? `${unit.attentionCount} ${unit.attentionCount === 1 ? 'estudiante' : 'estudiantes'} por acompañar` : 'Sin alertas de rendimiento'}</span></summary>
      <div className="report-unit-content">
        {unit.attentionCount > 0 && <div className="report-competencies">
          <h3>Competencias que conviene revisar</h3>
          {unit.competencies.length > 0 ? <ul>{unit.competencies.map(c => <li key={c.code}><strong>{c.code}</strong> · {c.name}</li>)}</ul> : <p>No hay competencias vinculadas válidas para esta unidad. Revisa su configuración curricular.</p>}
          <p className="report-note">Evidencia indirecta: resultados bajos en actividades de esta unidad. Confirma la dificultad con el estudiante antes de planificar el apoyo.</p>
        </div>}
        <p className="report-mobile-hint">Desliza la tabla hacia los lados para ver los aciertos y el seguimiento.</p>
        <div className="report-table-scroll" role="region" aria-label={`Resultados por estudiante: ${unit.title}`} tabIndex={0}>
          <table aria-describedby="report-criteria"><caption>Resultados por estudiante · {unit.title}</caption>
            <thead><tr><th scope="col">Estudiante</th><th scope="col">Paradas completas</th><th scope="col">Preguntas respondidas</th><th scope="col">Aciertos</th><th scope="col">Seguimiento</th></tr></thead>
            <tbody>{unit.students.map(row => <tr key={row.studentId}>
              <th scope="row">{row.studentName}{row.enrollmentState && row.enrollmentState !== 'ACTIVO' && <small>Inscripción: {row.enrollmentState.toLowerCase()}</small>}</th>
              <td>{row.completedNodes} de {row.totalNodes}</td><td>{row.totalQuestions === 0 ? 'Sin preguntas evaluables' : `${row.answered} de ${row.totalQuestions}`}</td>
              <td>{row.accuracy === null ? 'Sin datos' : `${row.correct}/${row.answered} (${row.accuracy.toLocaleString('es-PE')} %)`}</td>
              <td><span className={row.status === 'REQUIERE_ATENCION' ? 'report-attention' : ''}>{labels[row.status]}</span></td>
            </tr>)}</tbody>
          </table>
        </div>
        {unit.students.length === 0 && <p>No hay estudiantes activos en esta aula.</p>}
      </div>
    </details>)}
  </div>
}
type ReportView = TeacherReportTab
const TABS: { id: ReportView; title: string; hint: string; icon: ReactNode }[] = [
  { id: 'results', title: 'Resultados y atención', hint: 'Avance y quién necesita apoyo', icon: <ClipboardList size={22} aria-hidden="true" /> },
  { id: 'grades', title: 'Calificaciones promedio', hint: 'Notas y reglas de calificación', icon: <Award size={22} aria-hidden="true" /> },
  { id: 'support', title: 'Refuerzo y repaso', hint: 'Tareas, tarjetas y quizzes', icon: <Layers size={22} aria-hidden="true" /> },
  { id: 'tutor', title: 'Ayuda del tutor', hint: 'Cómo responde Rupi al aula', icon: <MessageCircle size={22} aria-hidden="true" /> },
]

function todayLabel() {
  const text = new Intl.DateTimeFormat('es-PE', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'America/Lima' }).format(new Date())
  return text.charAt(0).toUpperCase() + text.slice(1)
}

// Pestañas del reporte: el contenido cambia justo debajo. Flechas, Inicio y Fin mueven entre pestañas (patrón ARIA).
function ReportTabs({ view, onChange }: { view: ReportView; onChange: (view: ReportView) => void }) {
  const refs = useRef<(HTMLButtonElement | null)[]>([])
  function onKeyDown(event: KeyboardEvent<HTMLButtonElement>, index: number) {
    const last = TABS.length - 1
    const next = event.key === 'ArrowRight' ? (index === last ? 0 : index + 1)
      : event.key === 'ArrowLeft' ? (index === 0 ? last : index - 1)
      : event.key === 'Home' ? 0 : event.key === 'End' ? last : -1
    if (next < 0) return
    event.preventDefault()
    onChange(TABS[next].id)
    refs.current[next]?.focus()
  }
  return <div className="report-tabs" role="tablist" aria-label="Qué reporte quieres ver">
    {TABS.map((tab, index) => <button key={tab.id} ref={el => { refs.current[index] = el }} type="button" role="tab"
      id={`report-tab-${tab.id}`} aria-controls="report-detail" aria-selected={view === tab.id} tabIndex={view === tab.id ? 0 : -1}
      className={`report-tab${view === tab.id ? ' is-active' : ''}`} onClick={() => onChange(tab.id)} onKeyDown={event => onKeyDown(event, index)}>
      <span className="report-tab-icon">{tab.icon}</span>
      <span className="report-tab-copy"><span className="report-tab-title">{tab.title}</span><span className="report-tab-hint">{tab.hint}</span></span>
    </button>)}
  </div>
}

// La ruta del reporte es el roadmap elegido en el panel: aquí no se cambia de ruta.
function ClassroomReports({ room, roomName, route, roadmapTitle, view, onViewChange }: { room: string; roomName: string; route: string; roadmapTitle: string; view: ReportView; onViewChange: (view: ReportView) => void }) {
  const { data: routes, error, retry } = useReportData<ReportRoute[]>(`/classrooms/${encodeURIComponent(room)}/routes`)
  // Las pestañas del roadmap necesitan estudiantes inscritos; la ayuda del tutor solo depende del aula.
  const routeState = !route ? <p className="report-empty">Abre un roadmap en tu panel y pulsa «Reportes de resultados» para ver sus reportes.</p>
    : error ? <ReportError message={error} retry={retry} />
    : !routes ? <p role="status">Buscando a los estudiantes de este roadmap…</p>
    : !routes.some(r => r.id === route) ? <p className="report-empty">Todavía no hay estudiantes de {roomName} inscritos en «{roadmapTitle || 'este roadmap'}». El reporte aparecerá cuando se inscriban.</p>
    : null
  const panel = view === 'tutor' ? <TutorSupportSetting key={`tutor:${room}`} room={room} />
    : routeState ?? (view === 'grades' ? <GradesReportView key={route} room={room} route={route} />
      : view === 'support' ? <div className="report-support">
          <TeacherAssignments key={`refuerzo:${room}:${route}`} room={room} route={route} student="" />
          <FlashcardEditor key={`cards:${room}:${route}`} room={room} route={route} /><SummaryReviews key={`summary:${room}:${route}`} room={room} route={route} /><QuizReviews key={`quiz:${room}:${route}`} room={room} route={route} />
        </div>
      : <ReportResults key={route} room={room} route={route} student="" />)
  return <>
    <ReportTabs view={view} onChange={onViewChange} />
    <div id="report-detail" className="report-panel" role="tabpanel" aria-labelledby={`report-tab-${view}`} tabIndex={-1}>{panel}</div>
  </>
}

type Roadmap = { versionRouteId: string; grade?: number; title: string }
/** Busca el roadmap de la URL (slug, routeId o versionRouteId) entre los del docente; sirve también al recargar. */
function useRoadmap(ref: string, hint: { routeId?: string; grade?: number }): Roadmap | null | undefined {
  const [found, setFound] = useState<{ ref: string; roadmap: Roadmap | null } | null>(null)
  useEffect(() => {
    if (!ref && !hint.routeId) return
    const controller = new AbortController()
    fetchTeacherRoutes(controller.signal).then(list => {
      const match = (list ?? []).find(r => r.slug === ref || r.routeId === ref || r.versionRouteId === ref || r.versionRouteId === hint.routeId)
      setFound({ ref, roadmap: match ? { versionRouteId: match.versionRouteId, grade: match.gradeNumber, title: match.title }
        : hint.routeId ? { versionRouteId: hint.routeId, grade: hint.grade, title: '' } : null })
    }).catch(() => {
      if (!controller.signal.aborted) setFound({ ref, roadmap: hint.routeId ? { versionRouteId: hint.routeId, grade: hint.grade, title: '' } : null })
    })
    return () => controller.abort()
  }, [ref, hint.routeId, hint.grade])
  if (!ref && !hint.routeId) return null
  return found?.ref === ref ? found.roadmap : undefined
}

// Cada pestaña tiene su URL (/panel-docente/<roadmap>/reportes/<pestaña>): App la recibe de la URL y la guarda al cambiar.
export function TeacherReportsView({ onBack, onLogout, roadmapRef = '', initialRouteId, initialGrade, teacherName = 'Docente', tab, onTabChange }: { onBack: () => void; onLogout: () => void; roadmapRef?: string; initialRouteId?: string; initialGrade?: number; teacherName?: string; tab?: ReportView; onTabChange?: (tab: ReportView) => void }) {
  const [localView, setLocalView] = useState<ReportView>('results')
  const view = tab ?? localView
  const setView = (next: ReportView) => { setLocalView(next); onTabChange?.(next) }
  const { data: rooms, error, retry } = useReportData<ReportClassroom[]>('/classrooms')
  const roadmap = useRoadmap(roadmapRef, { routeId: initialRouteId, grade: initialGrade })
  // Se abre el aula del grado del roadmap: la primera aula podía ser de otro grado y no tener esa ruta.
  const grade = roadmap?.grade ?? initialGrade
  const room = rooms?.find(r => r.grade === grade) ?? rooms?.[0]
  return <main className="teacher-reports">
    <header className="report-header">
      <div className="report-header-left">
        <img className="report-header-logo" src="/rupi-logo.jpg" alt="" />
        <div className="report-header-copy">
          <p className="report-eyebrow"><GraduationCap size={15} aria-hidden="true" /> Panel docente · Reportes</p>
          <h1>Reportes de resultados</h1>
          <p className="report-header-meta"><Calendar size={14} aria-hidden="true" /><span>{todayLabel()}</span>
            {roadmap?.title && <span className="report-header-roadmap"><span aria-hidden="true" className="report-header-dot">·</span><MapIcon size={14} aria-hidden="true" /><span>{roadmap.title}{room ? ` · ${room.name}` : ''}</span></span>}</p>
        </div>
      </div>
      <nav className="report-header-right" aria-label="Navegación docente">
        <div className="report-profile-chip">
          <StudentAvatar name={teacherName} role="DOCENTE" size="sm" showBadge />
          <span><b>{teacherName}</b><small>Docente</small></span>
        </div>
        <button type="button" className="report-back-btn" onClick={onBack}><ArrowLeft size={18} aria-hidden="true" /> Volver a mis rutas</button>
        <button type="button" className="report-logout-btn" onClick={onLogout}><LogOut size={18} aria-hidden="true" /> Cerrar sesión</button>
      </nav>
    </header>
    <div className="report-body">
      {error && <ReportError message={error} retry={retry} />}
      {((!rooms && !error) || roadmap === undefined) && <p role="status">Buscando tus aulas…</p>}
      {rooms && !rooms.length && <p className="report-empty">Aún no tienes aulas activas asignadas. Solicita que te registren como docente o responsable de tu aula para consultar sus resultados.</p>}
      {rooms && room && roadmap !== undefined && <ClassroomReports key={`${room.id}:${roadmap?.versionRouteId ?? ''}`} room={room.id} roomName={room.name}
        route={roadmap?.versionRouteId ?? ''} roadmapTitle={roadmap?.title ?? ''} view={view} onViewChange={setView} />}
    </div>
  </main>
}
