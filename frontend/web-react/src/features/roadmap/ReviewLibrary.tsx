import { useEffect, useState } from 'react'
import { ArrowLeft, BookOpen, Calculator, FlaskConical, Search, X } from 'lucide-react'
import { fetchStudentRoutes, fetchRouteDetail, type Student, type RouteDetail, type QuestionDto, type AnswerFeedbackResponse } from '../../services/learningRoutesApi'
import { quizRequest } from '../../services/quizzesApi'
import { LessonReview } from './LessonReview'
import { ExplorerBackpack } from './ReviewIllustrations'
import { RupiCharacter } from '../../components/RupiCharacter'
import { REVIEW_SUBJECTS, reviewSubject } from './reviewSubjects'
import './ReviewLibrary.css'

type Topic = { route: RouteDetail; node: RouteDetail['nodes'][number] }
export function ReviewLibrary({ student }: { student: Student }) {
  return <ReviewLibraryContent key={`${student.id}:${student.gradeNumber}`} student={student} />
}

const SUBJECT_STYLE: Record<string, { className: string; icon: typeof Calculator }> = {
  MATEMATICA: { className: 'area-mat', icon: Calculator },
  COMUNICACION: { className: 'area-com', icon: BookOpen },
  CYT: { className: 'area-cyt', icon: FlaskConical },
}

const normalizeSearch = (value: string) =>
  value.trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')

function ReviewLibraryContent({ student }: { student: Student }) {
  const [topics, setTopics] = useState<Topic[]>([])
  const [subject, setSubject] = useState('')
  const [searchQuery, setSearchQuery] = useState('')
  const [selected, setSelected] = useState<Topic | null>(null)
  const [review, setReview] = useState<{ questions: QuestionDto[]; feedback: Record<string, AnswerFeedbackResponse> } | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  const [round, setRound] = useState(0)
  const grade = student.gradeNumber
  useEffect(() => {
    const c = new AbortController()
    fetchStudentRoutes(c.signal).then(async list => {
      const own = list.filter(r => r.grade.number === grade && reviewSubject(r.area.code))
        .sort((a, b) => (b.lastVisitedAt ?? '').localeCompare(a.lastVisitedAt ?? ''))
      if (c.signal.aborted) return
      const details: RouteDetail[] = []
      for (const route of own.filter(r => r.completedNodes > 0)) {
        const detail = await fetchRouteDetail(route.versionRouteId, c.signal)
        const area = reviewSubject(detail.area.code)
        if (area) details.push({ ...detail, area: { ...detail.area, ...area } })
      }
      if (!c.signal.aborted) setTopics(details.flatMap(route => route.nodes.filter(n => n.state === 'COMPLETADO').sort((a, b) => Number(b.id === route.enrollment.lastVisitedNodeId) - Number(a.id === route.enrollment.lastVisitedNodeId) || a.sequence - b.sequence).map(node => ({ route, node }))))
    }).catch(() => { if (!c.signal.aborted) setError('No pudimos cargar tus temas. Inténtalo de nuevo.') })
      .finally(() => { if (!c.signal.aborted) setLoading(false) })
    return () => c.abort()
  }, [grade, retry])
  useEffect(() => {
    if (!selected) return
    const c = new AbortController()
    quizRequest<{ questions: QuestionDto[]; feedback: Record<string, AnswerFeedbackResponse> }>(`student/learning-routes/${selected.route.versionRouteId}/nodes/${selected.node.id}/review`, 'GET', undefined, c.signal)
      .then(data => {
        if (c.signal.aborted) return
        const key = `rupi-review-round:${student.id}:${grade}:${selected.route.area.code}`
        let next = 0
        try { next = Number(sessionStorage.getItem(key)) || 0; sessionStorage.setItem(key, String(next + 1)) } catch { /* Practice remains usable when browser storage is unavailable. */ }
        setRound(next); setReview(data)
      })
      .catch(() => { if (!c.signal.aborted) setError('No pudimos abrir este repaso. Comprueba que la ruta siga disponible y vuelve a intentarlo.') })
    return () => c.abort()
  }, [selected, retry, student.id, grade])
  function selectTopic(topic: Topic | null) { setReview(null); setError(''); setSelected(topic) }
  const subjects = REVIEW_SUBJECTS
  const queryNorm = normalizeSearch(searchQuery)
  const visible = topics.filter((t) => {
    if (subject && t.route.area.code !== subject) return false
    if (!queryNorm) return true
    const haystack = normalizeSearch(`${t.node.title} ${t.route.title} ${t.route.area.name}`)
    return haystack.includes(queryNorm)
  })
  const bank = review?.questions ?? []
  const quizQuestion = bank.length <= 2
    ? bank
    : Array.from({ length: Math.min(3, bank.length) }, (_, i) => bank[(round + i) % bank.length])
  const correctionQuestion = bank.length <= 2
    ? bank
    : Array.from({ length: Math.min(3, bank.length) }, (_, i) => bank[(round + 1 + i) % bank.length])
  const selectedMeta = selected ? (SUBJECT_STYLE[selected.route.area.code] ?? { className: 'area-mat', icon: BookOpen }) : null
  const SelectedIcon = selectedMeta?.icon ?? BookOpen

  return (
    <div className={`review-library-page ${selected ? 'is-detail' : ''}`}>
      {selected && (
        <button
          type="button"
          className="review-back-btn"
          onClick={() => selectTopic(null)}
          aria-label="Volver a mis temas"
          title="Volver a mis temas"
        >
          <ArrowLeft size={20} aria-hidden="true" />
        </button>
      )}
      <section className="review-library" aria-labelledby={selected ? 'review-detail-title' : 'review-library-title'}>
        <header className="review-library-heading">
          <div className="review-explorers" aria-hidden="true"><ExplorerBackpack /><RupiCharacter accessories={{ sombrero: 'SOMBRERO_EXPLORADOR' }} /></div>
          <div className="review-hero-content">
            {!selected ? (
              <>
                <h1 id="review-library-title">¡Repasar y jugar!</h1>
                {!loading && !error && visible[0] && (
                  <div className="review-resume">
                    <div>
                      <strong>¡Sigue repasando…</strong>
                      <p>{visible[0].node.title} · {visible[0].route.area.name}</p>
                    </div>
                    <button className="review-action" onClick={() => selectTopic(visible[0])}>
                      ¡Repasar! <span aria-hidden="true">→</span>
                    </button>
                  </div>
                )}
              </>
            ) : (
              <div className={`review-detail-hero ${selectedMeta?.className ?? 'area-mat'}`}>
                <small className="topic-subject-pill">
                  <SelectedIcon size={14} aria-hidden="true" />
                  <span>{selected.route.area.name}</span>
                </small>
                <h2 id="review-detail-title">{selected.node.title}</h2>
                <p className="review-detail-route">{selected.route.title}</p>
                <p className="review-detail-note">
                  Otros temas de {selected.route.area.name} para tu grado. Son ejercicios de repaso, no las preguntas de tu lección.
                </p>
              </div>
            )}
          </div>
        </header>
        {error && <div role="alert" className="review-error-box"><p>{error}</p><button onClick={() => { setError(''); setReview(null); setLoading(true); setRetry(n => n + 1) }}>Volver a intentar</button></div>}
        {selected ? (
          <div className="review-detail-view">
            {!review && !error && <p className="review-loading-pill" role="status">Preparando tu repaso…</p>}
            {review && (
              <>
                <LessonReview
                  key={`${selected.route.versionRouteId}:${selected.node.id}:${round}`}
                  mode="practice"
                  routeId={selected.route.versionRouteId}
                  nodeId={selected.node.id}
                  questions={quizQuestion}
                  correctionQuestions={correctionQuestion}
                  feedback={review.feedback}
                />
              </>
            )}
          </div>
        ) : <>
      {loading && <p role="status">Buscando los temas que ya estudiaste…</p>}
      {!loading && !error && <>
        <h2>Mis temas estudiados</h2>
        <div className="review-controls-bar">
          <label className="review-search-wrap">
            <Search size={18} className="review-search-icon" aria-hidden="true" />
            <input
              type="search"
              className="review-search-input"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Buscar tema o ruta…"
              aria-label="Buscar tema o ruta para repasar"
            />
            {searchQuery && (
              <button
                type="button"
                className="review-search-clear"
                onClick={() => setSearchQuery('')}
                aria-label="Limpiar búsqueda"
              >
                <X size={15} aria-hidden="true" />
              </button>
            )}
          </label>
          <div className="review-area-chips" role="group" aria-label="Filtrar por materia">
            {subjects.map((s) => {
              const Icon = SUBJECT_STYLE[s.code]?.icon ?? BookOpen
              const isActive = subject === s.code
              return (
                <button
                  key={s.code}
                  type="button"
                  aria-pressed={isActive}
                  className={`review-area-chip ${isActive ? 'active' : ''}`}
                  onClick={() => setSubject(prev => prev === s.code ? '' : s.code)}
                >
                  <Icon size={15} aria-hidden="true" />
                  <span>{s.name}</span>
                </button>
              )
            })}
          </div>
        </div>
        {visible.length === 0 && (
          <p>
            {topics.length > 0
              ? 'No encontramos temas con ese filtro. Prueba con otra palabra o materia.'
              : 'Al completar una parada de tu grado, su tema aparecerá aquí para que puedas repasarlo.'}
          </p>
        )}
        <div key={subject || 'ALL'} className="review-topic-grid">
          {visible.map((t, index) => {
            const areaMeta = SUBJECT_STYLE[t.route.area.code] ?? { className: 'area-mat', icon: BookOpen }
            const AreaIcon = areaMeta.icon
            return (
              <article
                key={`${t.route.versionRouteId}:${t.node.id}`}
                className={areaMeta.className}
                style={{ animationDelay: `${Math.min(index * 35, 210)}ms` }}
              >
                <small className="topic-subject-pill">
                  <AreaIcon size={14} aria-hidden="true" />
                  <span>{t.route.area.name}</span>
                </small>
                <h3 title={t.node.title}>{t.node.title}</h3>
                <p title={t.route.title}>{t.route.title}</p>
                <button
                  className="review-action"
                  aria-label={`Abrir repaso: ${t.node.title}`}
                  onClick={() => setSelected(t)}
                >
                  ¡Repasar! <span aria-hidden="true">→</span>
                </button>
              </article>
            )
          })}
        </div>
      </>}
    </>}
      </section>
    </div>
  )
}
