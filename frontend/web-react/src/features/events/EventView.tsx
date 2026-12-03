/**
 * EventView.tsx
 * Pantalla de un evento (/eventos/<codigo>): presentación, video, preguntas y resultado, con el mismo recorrido
 * que Android. Todo el avance se guarda en el servidor: el video visto, el mejor intento y el premio se ven
 * igual en el celular. La API califica; la web solo muestra la retroalimentación que recibe.
 */
import { useCallback, useEffect, useRef, useState } from 'react'
import { ArrowLeft, BookOpen, Check, ExternalLink, Lock, Play, RotateCcw, Trophy, X } from 'lucide-react'
import {
  checkEventAnswer,
  fetchEvent,
  markEventVideoWatched,
  submitEventAttempt,
  type AttemptResult,
  type CheckAnswerResponse,
  type EventDetail,
  type EventSummary,
} from '../../services/eventsApi'
import { equipAccessory } from '../../services/accessoriesApi'
import { eventArt, eventAsset, eventDatesLabel, eventStatusText } from './eventText'
import './Events.css'

type Page = 'intro' | 'video' | 'quiz' | 'result'

interface Props {
  codigo: string
  onBack: () => void
  /** Avisa que cambió el avance (para refrescar el panel de inicio). */
  onProgress?: () => void
}

const YOUTUBE_ORIGIN = 'https://www.youtube-nocookie.com'

export function EventView({ codigo, onBack, onProgress }: Props) {
  const [detail, setDetail] = useState<EventDetail | null>(null)
  const [loadError, setLoadError] = useState('')
  const [error, setError] = useState('')
  const [page, setPage] = useState<Page>('intro')
  const [index, setIndex] = useState(0)
  const [selected, setSelected] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<CheckAnswerResponse | null>(null)
  const [answers, setAnswers] = useState<{ preguntaId: string; opcionId: string }[]>([])
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState<AttemptResult | null>(null)
  const [reloadKey, setReloadKey] = useState(0)
  const iframeRef = useRef<HTMLIFrameElement>(null)
  const videoDoneRef = useRef(false)
  const headingRef = useRef<HTMLHeadingElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoadError('')
    fetchEvent(codigo, controller.signal)
      .then(setDetail)
      .catch((e: Error) => {
        if (!controller.signal.aborted) setLoadError(e.message)
      })
    return () => controller.abort()
  }, [codigo, reloadKey])

  // Al cambiar de paso, el foco va al título para que el lector de pantalla anuncie dónde está.
  useEffect(() => {
    headingRef.current?.focus()
  }, [page, index])

  const updateSummary = useCallback((evento: EventSummary) => {
    setDetail((prev) => (prev ? { ...prev, evento } : prev))
    onProgress?.()
  }, [onProgress])

  const startQuiz = () => {
    setIndex(0)
    setSelected(null)
    setFeedback(null)
    setAnswers([])
    setResult(null)
    setError('')
    setPage('quiz')
  }

  const markWatched = useCallback(async (thenQuiz: boolean) => {
    try {
      const summary = await markEventVideoWatched(codigo)
      updateSummary(summary)
      if (thenQuiz) {
        setIndex(0)
        setSelected(null)
        setFeedback(null)
        setAnswers([])
        setResult(null)
        setError('')
        setPage('quiz')
      }
    } catch (e) {
      setError((e as Error).message)
    }
  }, [codigo, updateSummary])

  // El reproductor de YouTube avisa por mensajes cuando el video termina (estado 0).
  useEffect(() => {
    if (page !== 'video') return
    videoDoneRef.current = false
    const onMessage = (event: MessageEvent) => {
      if (event.origin !== YOUTUBE_ORIGIN || event.source !== iframeRef.current?.contentWindow) return
      let data: { event?: string; info?: unknown } | null
      try {
        data = typeof event.data === 'string' ? JSON.parse(event.data) : event.data
      } catch {
        return
      }
      const info = data?.info as { playerState?: number } | number | undefined
      const ended = (data?.event === 'onStateChange' && info === 0)
        || (data?.event === 'infoDelivery' && typeof info === 'object' && info?.playerState === 0)
      if (ended && !videoDoneRef.current) {
        videoDoneRef.current = true
        void markWatched(true)
      }
    }
    window.addEventListener('message', onMessage)
    return () => window.removeEventListener('message', onMessage)
  }, [page, markWatched])

  const listenToPlayer = () => {
    const target = iframeRef.current?.contentWindow
    if (!target) return
    target.postMessage(JSON.stringify({ event: 'listening', id: 'rupi-evento', channel: 'widget' }), YOUTUBE_ORIGIN)
    target.postMessage(JSON.stringify({ event: 'command', func: 'addEventListener', args: ['onStateChange'] }), YOUTUBE_ORIGIN)
  }

  if (loadError) {
    return (
      <div className="event-page">
        <BackButton onBack={onBack} />
        <section className="event-panel" role="alert">
          <h1 className="event-title">No pudimos abrir el evento</h1>
          <p className="event-text">{loadError}</p>
          <button type="button" className="event-btn is-primary" onClick={() => setReloadKey((k) => k + 1)}>
            <RotateCcw size={18} aria-hidden="true" /> Intentar de nuevo
          </button>
        </section>
      </div>
    )
  }
  if (!detail) {
    return (
      <div className="event-page">
        <BackButton onBack={onBack} />
        <section className="event-panel"><p className="event-text" role="status">Abriendo el evento…</p></section>
      </div>
    )
  }

  const { evento, preguntas, videoYoutubeId } = detail
  const art = eventArt(evento.codigo)
  const playable = evento.estado === 'ACTIVO'
  const prize = evento.premio
  const total = preguntas.length

  const equipPrize = async () => {
    if (!prize) return
    setBusy(true)
    setError('')
    try {
      await equipAccessory(prize.codigo, true)
      updateSummary({ ...evento, premio: { ...prize, equipado: true } })
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  // ---------------------------------------------------------------------------------- Presentación
  if (page === 'intro') {
    return (
      <div className="event-page">
        <BackButton onBack={onBack} />
        <section className="event-panel" aria-labelledby="event-title">
          <p className="event-kicker">Evento especial · {eventDatesLabel(evento)}</p>
          <h1 id="event-title" className="event-title" ref={headingRef} tabIndex={-1}>{evento.titulo}</h1>
          {art && (
            <button
              type="button"
              className="event-cover"
              onClick={() => setPage('video')}
              disabled={!playable || !videoYoutubeId}
              aria-label="Ver el video del evento"
            >
              <img src={eventAsset(evento.codigo, art.cover)} alt="" />
              {playable && <span className="event-cover-play" aria-hidden="true"><Play size={26} /></span>}
            </button>
          )}
          <p className="event-text">{evento.descripcion}</p>
          {!playable && (
            <p className="event-notice" role="status">
              {evento.estado === 'TERMINADO'
                ? 'Este evento ya terminó. Lo que ganaste sigue siendo tuyo.'
                : `Este evento todavía no empieza. ${eventDatesLabel(evento)}.`}
            </p>
          )}
          <ol className="event-steps">
            <li>
              <button type="button" className="event-step is-video" disabled={!playable || !videoYoutubeId} onClick={() => setPage('video')}>
                <span className="event-step-number" aria-hidden="true">1</span>
                <span className="event-step-text">
                  <strong>Mira el video</strong>
                  {evento.progreso.videoVisto && <small>Ya lo viste</small>}
                </span>
                <Play size={22} aria-hidden="true" />
              </button>
            </li>
            <li>
              <button
                type="button"
                className="event-step is-quiz"
                disabled={!playable || !evento.progreso.videoVisto}
                onClick={startQuiz}
              >
                <span className="event-step-number" aria-hidden="true">2</span>
                <span className="event-step-text">
                  <strong>Responde {total} preguntas</strong>
                  {!evento.progreso.videoVisto && <small>Después del video</small>}
                </span>
                {evento.progreso.videoVisto ? <BookOpen size={22} aria-hidden="true" /> : <Lock size={22} aria-hidden="true" />}
              </button>
            </li>
          </ol>
          {prize && (
            <div className="event-prize">
              {art && <img src={eventAsset(evento.codigo, art.prize)} alt="" />}
              <div className="event-prize-text">
                <strong>{prize.nombre}</strong>
                <span>
                  {prize.equipado
                    ? 'Skin equipada'
                    : prize.ganado
                      ? 'Ganada: ya puedes ponértela'
                      : `Se desbloquea con ${evento.metaAciertos} aciertos`}
                </span>
                <small>{eventStatusText(evento)}</small>
              </div>
              {prize.ganado && !prize.equipado && (
                <button type="button" className="event-btn is-leaf" disabled={busy} onClick={() => void equipPrize()}>
                  Equipar skin
                </button>
              )}
              {prize.equipado && <Check size={22} className="event-prize-check" aria-label="Equipada" />}
            </div>
          )}
          {error && <p className="event-error" role="alert">{error}</p>}
        </section>
      </div>
    )
  }

  // ---------------------------------------------------------------------------------- Video
  if (page === 'video' && videoYoutubeId) {
    const origin = encodeURIComponent(window.location.origin)
    return (
      <div className="event-page">
        <BackButton onBack={() => setPage('intro')} label="Volver al evento" />
        <section className="event-panel" aria-labelledby="event-video-title">
          <h1 id="event-video-title" className="event-title" ref={headingRef} tabIndex={-1}>Mira el video</h1>
          <p className="event-text">Cuando termine, empiezan las preguntas.</p>
          <div className="event-video">
            <iframe
              ref={iframeRef}
              src={`${YOUTUBE_ORIGIN}/embed/${encodeURIComponent(videoYoutubeId)}?enablejsapi=1&playsinline=1&rel=0&hl=es&origin=${origin}`}
              title={`Video del evento ${evento.titulo}`}
              allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
              allowFullScreen
              onLoad={listenToPlayer}
            />
          </div>
          <p className="event-video-help">
            ¿No se ve el video?{' '}
            <a
              href={`https://www.youtube.com/watch?v=${encodeURIComponent(videoYoutubeId)}`}
              target="_blank"
              rel="noopener noreferrer"
              onClick={() => void markWatched(false)}
            >
              Ábrelo en YouTube <ExternalLink size={14} aria-hidden="true" />
            </a>
          </p>
          {evento.progreso.videoVisto && (
            <button type="button" className="event-btn is-primary" onClick={startQuiz}>
              Responder las preguntas
            </button>
          )}
          {error && <p className="event-error" role="alert">{error}</p>}
        </section>
      </div>
    )
  }

  // ---------------------------------------------------------------------------------- Preguntas
  if (page === 'quiz') {
    const question = preguntas[index]
    const last = index === total - 1
    const check = async () => {
      if (!selected || busy) return
      setBusy(true)
      setError('')
      try {
        const answer = await checkEventAnswer(codigo, question.id, selected)
        setFeedback(answer)
        setAnswers((prev) => [...prev.filter((a) => a.preguntaId !== question.id), { preguntaId: question.id, opcionId: selected }])
      } catch (e) {
        setError((e as Error).message)
      } finally {
        setBusy(false)
      }
    }
    const next = async () => {
      if (!last) {
        setIndex(index + 1)
        setSelected(null)
        setFeedback(null)
        return
      }
      setBusy(true)
      setError('')
      try {
        const attempt = await submitEventAttempt(codigo, answers)
        setResult(attempt)
        updateSummary(attempt.evento)
        setPage('result')
        if (attempt.premioRecienGanado) playFanfare(evento.codigo)
      } catch (e) {
        setError((e as Error).message)
      } finally {
        setBusy(false)
      }
    }
    const chosen = question.opciones.find((o) => o.id === selected)
    const correctOption = feedback ? question.opciones.find((o) => o.id === feedback.opcionCorrectaId) : undefined

    return (
      <div className="event-page">
        <BackButton onBack={() => setPage('intro')} label="Salir del cuestionario" />
        <section className="event-panel" aria-labelledby="event-question">
          <p className="event-kicker">{evento.titulo} · Pregunta {index + 1} de {total}</p>
          <progress className="event-progress" max={total} value={index + 1} aria-label={`Pregunta ${index + 1} de ${total}`} />
          <h1 id="event-question" className="event-question" ref={headingRef} tabIndex={-1}>{question.enunciado}</h1>
          <div className="event-options" role="radiogroup" aria-labelledby="event-question">
            {question.opciones.map((option) => {
              const isChosen = option.id === selected
              const isCorrect = feedback?.opcionCorrectaId === option.id
              const state = feedback
                ? isCorrect ? 'is-correct' : isChosen ? 'is-wrong' : ''
                : isChosen ? 'is-selected' : ''
              return (
                <button
                  key={option.id}
                  type="button"
                  role="radio"
                  aria-checked={isChosen}
                  className={`event-option ${state}`}
                  disabled={Boolean(feedback) || busy}
                  onClick={() => setSelected(option.id)}
                >
                  {option.imagen && <img src={eventAsset(evento.codigo, `${option.imagen}.webp`)} alt="" />}
                  <span>{option.texto}</span>
                  {feedback && isCorrect && <Check size={20} className="event-option-mark" aria-label="Respuesta correcta" />}
                  {feedback && isChosen && !isCorrect && <X size={20} className="event-option-mark" aria-label="Tu respuesta, incorrecta" />}
                </button>
              )
            })}
          </div>
          {feedback && (
            <div className={`event-feedback ${feedback.correcta ? 'is-ok' : 'is-retry'}`} role="status">
              {feedback.correcta ? (
                <p><strong>¡Correcto!</strong> {feedback.explicacion}</p>
              ) : (
                <p>
                  <strong>Elegiste:</strong> {chosen?.texto}<br />
                  <strong>Respuesta correcta:</strong> {correctOption?.texto}<br />
                  {feedback.explicacion}
                </p>
              )}
            </div>
          )}
          {error && <p className="event-error" role="alert">{error}</p>}
          {feedback ? (
            <button type="button" className="event-btn is-primary event-btn-wide" disabled={busy} onClick={() => void next()}>
              {last ? 'Ver resultado' : 'Siguiente'}
            </button>
          ) : (
            <button type="button" className="event-btn is-leaf event-btn-wide" disabled={!selected || busy} onClick={() => void check()}>
              Comprobar
            </button>
          )}
        </section>
      </div>
    )
  }

  // ---------------------------------------------------------------------------------- Resultado
  if (page === 'result' && result) {
    const won = result.metaAlcanzada
    const alreadyWon = evento.progreso.completado
    return (
      <div className="event-page">
        <BackButton onBack={onBack} />
        <section className={`event-panel event-result ${won ? 'is-win' : ''}`} aria-labelledby="event-result-title">
          {won && art && <img className="event-result-skin" src={eventAsset(evento.codigo, art.skin)} alt={`${prize?.nombre ?? 'Premio'} del evento`} />}
          <h1 id="event-result-title" className="event-title" ref={headingRef} tabIndex={-1}>
            {won ? (result.premioRecienGanado ? `¡Ganaste a ${prize?.nombre ?? 'tu premio'}!` : '¡Lo lograste otra vez!') : '¡Buen intento!'}
          </h1>
          <p className="event-score"><Trophy size={22} aria-hidden="true" /> {result.aciertos} de {result.total} aciertos</p>
          <p className="event-text">
            {won
              ? result.premioRecienGanado
                ? 'Superaste la meta del evento. La skin ya está en tu armario, también en la app del celular.'
                : `Tu mejor intento es ${evento.progreso.mejorPuntaje ?? result.aciertos} de ${result.total}.`
              : alreadyWon
                ? `Esta vez no llegaste a ${evento.metaAciertos}, pero el evento ya lo completaste: ${prize?.nombre ?? 'tu premio'} sigue siendo tuyo (mejor intento: ${evento.progreso.mejorPuntaje ?? '—'} de ${result.total}).`
                : `Necesitas ${evento.metaAciertos} aciertos. Puedes volver a ver el video y probar otra vez.`}
          </p>
          <div className="event-actions">
            {won && prize && !prize.equipado && (
              <button type="button" className="event-btn is-leaf" disabled={busy} onClick={() => void equipPrize()}>
                Equipar skin
              </button>
            )}
            {won && prize?.equipado && <p className="event-equipped"><Check size={18} aria-hidden="true" /> Skin equipada</p>}
            {!won && (
              <>
                <button type="button" className="event-btn" onClick={() => setPage('video')}>Volver a ver el video</button>
                <button type="button" className="event-btn is-primary" disabled={!playable} onClick={startQuiz}>Intentar otra vez</button>
              </>
            )}
            <button type="button" className="event-btn" onClick={() => setPage('intro')}>Volver al evento</button>
          </div>
          {error && <p className="event-error" role="alert">{error}</p>}
        </section>
      </div>
    )
  }

  return null
}

function BackButton({ onBack, label = 'Volver' }: { onBack: () => void; label?: string }) {
  return (
    <button type="button" className="event-back" onClick={onBack}>
      <ArrowLeft size={20} aria-hidden="true" />
      <span>{label}</span>
    </button>
  )
}

/** Fanfarria del premio (la misma de Android). Si el navegador no deja reproducir audio, se omite sin error. */
function playFanfare(codigo: string) {
  try {
    const audio = new Audio(eventAsset(codigo, 'inca_fanfare.mp3'))
    audio.volume = 0.55
    void audio.play().catch(() => {})
  } catch {
    // Sin audio disponible: el premio se muestra igual.
  }
}
