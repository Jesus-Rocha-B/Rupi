import { useState } from 'react'
import { AlertCircle } from 'lucide-react'
import type { QuestionDto, AnswerFeedbackResponse } from '../../services/learningRoutesApi'

/** Correct a distractor from the studied lesson using touch-friendly choices. */
export function CorrectionChallenge({ questions, feedback }: { questions: QuestionDto[]; feedback: Record<string, AnswerFeedbackResponse> }) {
  const [index, setIndex] = useState(0)
  const [answer, setAnswer] = useState('')
  const [revealed, setRevealed] = useState(false)
  const challenges = questions.flatMap(question => {
    const result = feedback[question.id]
    const correct = question.options.find(o => o.id === result?.correctOptionId)
    const wrong = question.options.find(o => o.id !== result?.correctOptionId && o.text.trim() !== correct?.text.trim())
    return correct && wrong ? [{ question, correct, wrong, explanation: result.explanation || question.explanation }] : []
  })
  const challenge = challenges[index]
  if (!challenge) return <p role="status">Este tema aún necesita un reto de corrección revisado. Mientras tanto, puedes repasar sus materiales.</p>
  function move(next: number) { setIndex(next); setAnswer(''); setRevealed(false) }
  return <div className="lesson-recall correction-challenge">
    <div className="recall-split-grid">
      <div className="recall-question-col">
        <span className="recall-counter-pill" aria-live="polite">Reto {index + 1} de {challenges.length}</span>
        <h4 className="recall-question-title">{challenge.question.statement}</h4>
        <div className="correction-wrong-box">
          <span className="correction-wrong-label">
            <AlertCircle size={15} aria-hidden="true" />
            <span>Respuesta equivocada para corregir:</span>
          </span>
          <strong className="correction-wrong-value">{challenge.wrong.text}</strong>
        </div>
        <p className="recall-note-muted">Encuentra la respuesta que corrige el error · No cambia tus notas.</p>
        {answer && (
          <div className={`recall-feedback-box ${revealed ? 'is-correct' : 'is-wrong'}`} role="status">
            {revealed ? (
              <><p><strong>¡Lo corregiste! {challenge.correct.text}</strong></p><p>{challenge.explanation}</p></>
            ) : (
              <p>Esa respuesta todavía no corrige el error. Lee la situación y prueba otra opción.</p>
            )}
          </div>
        )}
      </div>
      <div className="recall-options-col">
        <div className="correction-options" role="group" aria-label="Elige la respuesta que corrige el error">
          {challenge.question.options.map(option => <button key={option.id} type="button" aria-pressed={answer === option.id} disabled={revealed} onClick={() => { setAnswer(option.id); setRevealed(option.id === challenge.correct.id) }}><span aria-hidden="true">{answer === option.id ? (revealed ? '✓' : '↻') : '○'}</span>{option.text}</button>)}
        </div>
        <div className="recall-navigation"><button type="button" disabled={index === 0} onClick={() => move(index - 1)}>Reto anterior</button>{index + 1 < challenges.length ? <button type="button" onClick={() => move(index + 1)}>Otro reto</button> : <button type="button" onClick={() => move(0)}>Reiniciar retos</button>}</div>
      </div>
    </div>
  </div>
}
