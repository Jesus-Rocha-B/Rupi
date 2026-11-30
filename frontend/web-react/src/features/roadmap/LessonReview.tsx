import { useState } from 'react'
import { ArrowRight, ChevronLeft, ChevronRight } from 'lucide-react'
import { RupiCharacter } from '../../components/RupiCharacter'
import { Flashcards } from '../flashcards/Flashcards'
import { QuizPractice } from '../quiz/QuizPractice'
import type { QuestionDto, AnswerFeedbackResponse } from '../../services/learningRoutesApi'
import './LessonReview.css'
import { ExplorerBackpack, HappyReviewBook } from './ReviewIllustrations'
import { CorrectionChallenge } from './CorrectionChallenge'

type Props = { routeId: string; nodeId: string; questions: QuestionDto[]; feedback: Record<string, AnswerFeedbackResponse>; mode?: "cards" | "practice"; correctionQuestions?: QuestionDto[] }
function LessonRecall({ questions, feedback, cards = false }: Pick<Props, 'questions' | 'feedback'> & { cards?: boolean }) {
  const [index, setIndex] = useState(0)
  const [revealed, setRevealed] = useState(false)
  const [selected, setSelected] = useState('')
  const [checked, setChecked] = useState(false)
  const usable = questions.filter(q => cards ? Boolean(feedback[q.id]?.explanation || q.explanation || feedback[q.id]?.correctOptionId) : Boolean(feedback[q.id]?.correctOptionId))
  const question = usable[index]
  if (!question) return <p role="status">Esta lección todavía no tiene preguntas de repaso disponibles. Puedes volver a leer sus materiales.</p>
  const result = feedback[question.id]
  const answer = question.options.find(o => o.id === result?.correctOptionId)?.text
  function move(delta: number) { setIndex(n => n + delta); setRevealed(false); setSelected(''); setChecked(false) }
  return <div className="lesson-recall">
    {cards ? (
      <>
        <p className="recall-meta-line" aria-live="polite">Tarjeta {index + 1} de {usable.length} · Repaso de tu lección</p>
        <div className="memory-deck-row">
          <button type="button" className="memory-arrow-btn" disabled={index === 0} onClick={() => move(-1)} aria-label="Tarjeta anterior" title="Tarjeta anterior">
            <ChevronLeft size={20} aria-hidden="true" />
          </button>
          <div className="memory-deck-stage">
            <span className="memory-deck-back is-left" aria-hidden="true" />
            <span className="memory-deck-back is-right" aria-hidden="true" />
            <button
              key={question.id}
              type="button"
              className={`recall-face ${index % 2 === 0 ? 'enter-left' : 'enter-right'} ${revealed ? 'is-revealed' : ''}`}
              onClick={() => setRevealed(v => !v)}
              aria-label={revealed ? 'Volver a la pregunta' : 'Voltear para ver la respuesta'}
            >
              <small>{revealed ? 'Respuesta · Toca para volver' : 'Pregunta · Toca para voltear'}</small>
              <strong>{revealed ? answer || result?.explanation || question.explanation : question.statement}</strong>
              {revealed && answer && <span>{result?.explanation || question.explanation}</span>}
            </button>
          </div>
          <button
            type="button"
            className="memory-arrow-btn"
            onClick={() => move(index < usable.length - 1 ? 1 : -index)}
            aria-label={index < usable.length - 1 ? 'Siguiente tarjeta' : 'Volver a empezar'}
            title={index < usable.length - 1 ? 'Siguiente tarjeta' : 'Volver a empezar'}
          >
            <ChevronRight size={20} aria-hidden="true" />
          </button>
        </div>
      </>
    ) : (
      <div className="recall-split-grid">
        <div className="recall-question-col">
          <span className="recall-counter-pill" aria-live="polite">Pregunta {index + 1} de {usable.length}</span>
          <h4 className="recall-question-title">{question.statement}</h4>
          <p className="recall-note-muted">Repaso de tu lección · No cambia tus notas ni suma puntos.</p>
          {checked && (
            <p className={`recall-feedback-box ${selected === result.correctOptionId ? 'is-correct' : 'is-wrong'}`} role="status">
              {selected === result.correctOptionId ? '¡Muy bien! ' : `Sigamos aprendiendo. La respuesta es: ${answer}. `}
              {result.explanation || question.explanation}
            </p>
          )}
        </div>
        <div className="recall-options-col">
          <fieldset aria-label={question.statement}>
            <div className="recall-options-list">
              {question.options.map(o => {
                const isSelected = selected === o.id
                const isCorrectOption = checked && o.id === result.correctOptionId
                const isWrongSelected = checked && isSelected && !isCorrectOption
                return (
                  <label
                    key={o.id}
                    className={`recall-option-item ${isSelected ? 'is-selected' : ''} ${isCorrectOption ? 'is-correct' : ''} ${isWrongSelected ? 'is-wrong' : ''}`}
                  >
                    <input type="radio" name={`review-${question.id}`} checked={isSelected} disabled={checked} onChange={() => setSelected(o.id)} />
                    <span>{o.text}</span>
                  </label>
                )
              })}
            </div>
          </fieldset>
          <div className="recall-navigation">
            <button type="button" className="recall-check-btn" disabled={!selected || checked} onClick={() => setChecked(true)}>Comprobar respuesta</button>
            <button type="button" disabled={index === 0} onClick={() => move(-1)}>Anterior</button>
            {index < usable.length - 1 ? <button type="button" onClick={() => move(1)}>Siguiente</button> : <button type="button" onClick={() => move(-index)}>Volver a repasar</button>}
          </div>
        </div>
      </div>
    )}
  </div>
}

export function LessonReview({ routeId, nodeId, questions, feedback, mode = "cards", correctionQuestions }: Props) {
  const [active, setActive] = useState<string | null>(null)
  const entries = [
    { id: 'cards', title: '¡Repasar con tarjetas!', text: 'Voltea la tarjeta y descubre la respuesta.', action: '¡Jugar!' },
    { id: 'quiz', title: '¡Practica con Rupi!', text: 'Responde preguntas rápidas sobre tu lección.', action: '¡Empezar!' },
    { id: 'reinforce', title: '¡Un ratito para practicar!', text: 'Encuentra el error y toca la respuesta correcta.', action: '¡Empezar!' },
  ]
  return <div className="lesson-review study-touch" aria-label="Recursos de repaso">
    {entries.filter(entry => mode === "cards" ? entry.id === "cards" : entry.id !== "cards").map(entry => <section key={entry.id} className={`review-tile review-${entry.id}`}>
      <div className="review-launch">
        <div className="review-art" aria-hidden="true">{entry.id === 'reinforce' ? <HappyReviewBook /> : entry.id === 'quiz' ? <ExplorerBackpack /> : <RupiCharacter role="reader" mood="idle" accessories={{ sombrero: 'SOMBRERO_EXPLORADOR' }} />}</div>
        <div className="review-copy"><h2>{entry.title}</h2><p>{entry.text}</p></div>
        <button className="review-launch-button" type="button" aria-expanded={active === entry.id} aria-controls={`review-${nodeId}-${entry.id}`} onClick={() => setActive(v => v === entry.id ? null : entry.id)}>{active === entry.id ? 'Cerrar' : entry.action}<ArrowRight size={18} aria-hidden="true" /></button>
      </div>
      <div id={`review-${nodeId}-${entry.id}`} hidden={active !== entry.id} className="review-content">
        {active === entry.id && (entry.id === 'cards' ? <Flashcards routeId={routeId} nodeId={nodeId} fallback={<LessonRecall questions={questions} feedback={feedback} cards />} /> : entry.id === 'quiz' ? correctionQuestions ? <LessonRecall questions={questions} feedback={feedback} /> : <QuizPractice routeId={routeId} nodeId={nodeId} fallback={<LessonRecall questions={questions} feedback={feedback} />} /> : <CorrectionChallenge questions={correctionQuestions ?? questions} feedback={feedback} />)}
      </div>
    </section>)}
  </div>
}
