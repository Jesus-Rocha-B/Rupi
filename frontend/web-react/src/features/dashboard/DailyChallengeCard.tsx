import React, { useEffect, useState } from 'react'
import { ArrowLeft, BookOpen, Clock, House, Puzzle, Star, Trophy } from 'lucide-react'
import { NotFoundPanel } from '../../components/NotFoundPanel'
import { ChallengeSkeleton } from '../../components/ViewSkeletons'
import { useDelayedVisibility } from '../../hooks/useDelayedVisibility'
import { challengeDateFromIso, normalizeChallengeDate } from '../../routing/appPaths'
import {
  completeDailyChallenge,
  fetchDailyChallenge,
  type DailyChallenge,
  type DailyChallengeResult,
} from '../../services/dailyChallengeApi'
import { submitQuestionAnswer, type AnswerFeedbackResponse, type QuestionDto } from '../../services/learningRoutesApi'
import { ListenButton } from '../../components/ListenButton'
import { SKILL_LABEL, canFinish, challengeSpeech } from './dailyChallenge'
import './DailyChallengeCard.css'

interface Props {
  refreshTrigger?: number
  onCompleted?: () => void
  onBack?: () => void
  /** Fecha que trae la URL (/reto-diario/<fecha>); '' si no trae. */
  requestedDate?: string
  /** Fecha del reto cargado (D-M-YYYY) para escribirla en la URL. */
  onLoadedDate?: (date: string) => void
  /** Volver al reto de hoy desde el error de fecha. */
  onGoToday?: () => void
}

function ChallengeQuestion({
  activityId,
  question,
  feedback,
  onAnswered,
}: {
  activityId: string
  question: QuestionDto
  feedback: AnswerFeedbackResponse | undefined
  onAnswered: (feedback: AnswerFeedbackResponse) => void
}) {
  const [selected, setSelected] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')

  const check = async () => {
    setSending(true)
    setError('')
    try {
      onAnswered(await submitQuestionAnswer(activityId, { questionId: question.id, selectedOptionId: selected }))
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setSending(false)
    }
  }

  const correctText = question.options.find(o => o.id === feedback?.correctOptionId)?.text

  return (
    <article className="challenge-question">
      <div className="challenge-split-grid">
        <div className="challenge-question-col">
          <h4>{question.statement}</h4>
          {error && <p role="alert" className="challenge-error">{error}</p>}
          {feedback && (
            <div role="status" className={`challenge-feedback ${feedback.isCorrect ? 'is-correct' : 'is-retry'}`}>
              <strong>{feedback.isCorrect ? '¡Muy bien!' : `La respuesta era: ${correctText ?? 'revisa la explicación'}`}</strong>
              <p>{feedback.explanation || question.explanation}</p>
            </div>
          )}
        </div>
        <div className="challenge-options-col">
          <fieldset disabled={sending || !!feedback}>
            <legend className="sr-only">Alternativas</legend>
            {question.options.map(option => (
              <label
                key={option.id}
                className={`challenge-option ${selected === option.id ? 'is-selected' : ''} ${feedback?.correctOptionId === option.id ? 'is-correct' : ''} ${feedback && selected === option.id && !feedback.isCorrect ? 'is-wrong' : ''}`}
              >
                <input
                  type="radio"
                  name={`reto-${question.id}`}
                  value={option.id}
                  checked={selected === option.id}
                  onChange={() => setSelected(option.id)}
                />
                <span>{option.text}</span>
              </label>
            ))}
          </fieldset>
          {!feedback && (
            <button type="button" className="challenge-btn" disabled={!selected || sending} onClick={() => void check()}>
              {sending ? 'Revisando…' : 'Comprobar mi respuesta'}
            </button>
          )}
        </div>
      </div>
    </article>
  )
}

/** Reto diario de razonamiento lógico o comprensión lectora con contexto peruano (HU-40). */
export const DailyChallengeCard: React.FC<Props> = ({ refreshTrigger = 0, onCompleted, onBack, requestedDate = '', onLoadedDate, onGoToday }) => {
  const [challenge, setChallenge] = useState<DailyChallenge | null>(null)
  const [message, setMessage] = useState('')
  const [open, setOpen] = useState(Boolean(onBack))
  const [answers, setAnswers] = useState<Record<string, AnswerFeedbackResponse>>({})
  const [result, setResult] = useState<DailyChallengeResult | null>(null)
  const [finishing, setFinishing] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    fetchDailyChallenge(controller.signal)
      .then(data => {
        setChallenge(data)
        // Lo respondido hoy viene del servidor: lo de esta pantalla manda si ya respondió aquí mismo.
        setAnswers(previous => ({
          ...Object.fromEntries((data.answeredToday ?? []).map(answer => [answer.questionId, answer])),
          ...previous,
        }))
        setMessage('')
      })
      .catch((e: Error) => {
        if (!controller.signal.aborted) setMessage(e.message)
      })
    return () => controller.abort()
  }, [refreshTrigger])

  // La fecha del reto sale de la API (YYYY-MM-DD, día de Lima); solo si faltara se usa la fecha local de hoy.
  const loadedDate = challenge ? challengeDateFromIso(challenge.date) : ''
  useEffect(() => {
    if (loadedDate) onLoadedDate?.(loadedDate)
  }, [loadedDate, onLoadedDate])

  // Esqueleto de la tarjeta solo si el reto tarda más de 150 ms (y al menos 250 ms una vez visible).
  const showSkeleton = useDelayedVisibility(!challenge && !message)

  if (message) {
    return (
      <section className="challenge-card" aria-label="Reto del día">
        <p className="challenge-empty">{message}</p>
      </section>
    )
  }
  // Mientras carga no se decide nada: así el error no aparece por un instante.
  if (!challenge || showSkeleton) {
    return showSkeleton ? <ChallengeSkeleton /> : <div className="view-pending" aria-hidden="true" />
  }

  // Solo existe el reto de hoy: una fecha inválida u otro día no tiene reto.
  if (requestedDate && normalizeChallengeDate(requestedDate) !== loadedDate) {
    return (
      <NotFoundPanel
        id="challenge-not-found-title"
        title="No hay reto para esa fecha"
        message="Revisa la fecha del enlace. Cada día Rupi trae un reto nuevo."
        primary={{
          label: 'Ir al reto de hoy',
          icon: <Puzzle size={16} aria-hidden="true" />,
          onClick: () => onGoToday?.(),
        }}
        secondary={onBack ? {
          label: 'Ir a Mi Camino',
          icon: <House size={16} aria-hidden="true" />,
          onClick: onBack,
        } : undefined}
      />
    )
  }

  const Icon = challenge.skill === 'COMPRENSION_LECTORA' ? BookOpen : Puzzle
  const done = challenge.isCompleted || !!result
  const ready = canFinish(challenge.questions.map(q => q.id), answers)

  const finish = async () => {
    setFinishing(true)
    setError('')
    try {
      const data = await completeDailyChallenge(challenge.id)
      setResult(data)
      onCompleted?.()
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setFinishing(false)
    }
  }

  const card = (
    <section className={`challenge-card route-enter ${onBack ? 'is-page' : ''} skill-${challenge.skill.toLowerCase()}`} aria-labelledby="challenge-title">
      <header className="challenge-head">
        <span className="challenge-icon" aria-hidden="true"><Icon size={22} /></span>
        <div className="challenge-head-text">
          <p className="challenge-kicker">Reto del día · {SKILL_LABEL[challenge.skill]}</p>
          <h3 id="challenge-title">{challenge.title}</h3>
          <p className="challenge-meta">
            <span><Clock size={14} aria-hidden="true" /> {challenge.estimatedMinutes} min</span>
            <span><Star size={14} aria-hidden="true" /> +{challenge.experienceReward} XP</span>
          </p>
        </div>
        <ListenButton subject="el reto del día" text={challengeSpeech(challenge)} />
      </header>

      {done ? (
        <div className="challenge-done" role="status">
          <Trophy size={20} aria-hidden="true" />
          <p>{result?.rupiMessage ?? '¡Ya completaste el reto de hoy! Mañana Rupi te trae uno nuevo.'}</p>
        </div>
      ) : !open ? (
        <>
          {challenge.description && <p className="challenge-desc">{challenge.description}</p>}
          <button type="button" className="challenge-btn is-primary" onClick={() => setOpen(true)}>
            Empezar el reto
          </button>
        </>
      ) : (
        <div className="challenge-body">
          {challenge.description && <p className="challenge-desc">{challenge.description}</p>}
          {challenge.readingText && (
            <article className="challenge-reading" aria-label="Lectura del reto">
              <div className="challenge-question-head">
                <h4>Lectura</h4>
                <ListenButton subject="la lectura" text={challenge.readingText} />
              </div>
              {challenge.readingText.split('\n\n').map((paragraph, i) => <p key={i}>{paragraph}</p>)}
            </article>
          )}
          {challenge.questions.map(question => (
            <ChallengeQuestion
              key={question.id}
              activityId={challenge.activityVersionId}
              question={question}
              feedback={answers[question.id]}
              onAnswered={feedback => setAnswers(prev => ({ ...prev, [question.id]: feedback }))}
            />
          ))}
          {error && <p role="alert" className="challenge-error">{error}</p>}
          <button type="button" className="challenge-btn is-primary" disabled={!ready || finishing} onClick={() => void finish()}>
            {finishing ? 'Guardando…' : ready ? 'Terminar el reto' : `Responde las ${challenge.questions.length} preguntas para terminar`}
          </button>
        </div>
      )}
    </section>
  )

  if (!onBack) return card

  return (
    <div className="challenge-page-layout">
      <button
        type="button"
        className="challenge-page-back-btn"
        onClick={onBack}
        aria-label="Volver al mapa"
        title="Volver al mapa"
      >
        <ArrowLeft size={20} aria-hidden="true" />
      </button>
      {card}
    </div>
  )
}
