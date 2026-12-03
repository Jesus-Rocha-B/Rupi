/**
 * eventsApi.ts
 * Eventos de Rupi (como «El reto de los incas»). El avance de la cuenta vive en el servidor: lo que se hace en la
 * web se ve igual en Android y al revés. Las respuestas las califica la API; el cliente nunca conoce la correcta
 * antes de responder.
 */
import { quizRequest } from './quizzesApi'

export type EventState = 'PROXIMO' | 'ACTIVO' | 'TERMINADO'

export interface EventReward {
  codigo: string
  nombre: string
  ganado: boolean
  equipado: boolean
}

export interface EventProgress {
  videoVisto: boolean
  mejorPuntaje: number | null
  intentos: number
  completado: boolean
  completadoEn: string | null
}

export interface EventSummary {
  codigo: string
  titulo: string
  descripcion: string
  metaAciertos: number
  totalPreguntas: number
  iniciaEn: string
  terminaEn: string | null
  estado: EventState
  progreso: EventProgress
  premio: EventReward | null
}

export interface EventOption {
  id: string
  texto: string
  imagen: string | null
}

export interface EventQuestion {
  id: string
  orden: number
  enunciado: string
  opciones: EventOption[]
}

export interface EventDetail {
  evento: EventSummary
  videoYoutubeId: string | null
  preguntas: EventQuestion[]
}

export interface CheckAnswerResponse {
  correcta: boolean
  opcionCorrectaId: string
  explicacion: string
}

export interface AttemptResult {
  aciertos: number
  total: number
  metaAlcanzada: boolean
  nuevoMejor: boolean
  premioRecienGanado: boolean
  evento: EventSummary
}

const base = (codigo: string) => `student/events/${encodeURIComponent(codigo)}`

export const fetchEvents = (signal?: AbortSignal) =>
  quizRequest<EventSummary[]>('student/events', 'GET', undefined, signal)

export const fetchEvent = (codigo: string, signal?: AbortSignal) =>
  quizRequest<EventDetail>(base(codigo), 'GET', undefined, signal)

export const markEventVideoWatched = (codigo: string) =>
  quizRequest<EventSummary>(`${base(codigo)}/video-visto`, 'POST')

export const checkEventAnswer = (codigo: string, preguntaId: string, opcionId: string) =>
  quizRequest<CheckAnswerResponse>(`${base(codigo)}/comprobar`, 'POST', { preguntaId, opcionId })

export const submitEventAttempt = (codigo: string, respuestas: { preguntaId: string; opcionId: string }[]) =>
  quizRequest<AttemptResult>(`${base(codigo)}/intentos`, 'POST', { respuestas })
