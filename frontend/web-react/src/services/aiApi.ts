import { httpRequest } from './http'
/**
 * Servicio de integración con la IA de RUPI (FastAPI / Gemini Flash)
 */

export interface GeneratedStop {
  sequenceNumber: number
  title: string
  description: string
  activityType: 'LECCION' | 'RETO' | 'CUESTIONARIO' | 'TARJETAS_MEMORIA' | 'INFOGRAFIA' | string
  sourceDocuments?: string[]
  challengeQuestion?: string
  options?: string[]
  correctAnswer?: string
  explanation?: string
  /** Varias preguntas por parada, si el servicio de IA las devuelve; si faltan se usa challengeQuestion. */
  questions?: GeneratedQuestion[]
  /** Tarjetas de repaso sugeridas para la parada. */
  flashcards?: { front: string; back: string }[]
}

export interface GeneratedQuestion {
  challengeQuestion: string
  options?: string[]
  correctAnswer?: string
  explanation?: string
}

export interface GeneratedRoadmap {
  title: string
  description: string
  gradeNumber: number
  gradeName: string
  subjectCode: string
  subjectName: string
  summarySource?: string
  stops: GeneratedStop[]
}

export interface ChatContext {
  roadmapTitle?: string
  roadmapDescription?: string
  stopsSummary?: string
  currentGrade?: string
  currentSubject?: string
  stopTitle?: string
  lessonContent?: string
  /** HU-15: modo que el docente eligió para el aula. */
  assistanceMode?: TutorAssistanceMode
}

export type TutorAssistanceMode = 'PISTAS_GUIADAS' | 'EXPLICACION_DIRECTA'
export interface TutorSupport { mode: TutorAssistanceMode; classroomName: string | null; source: 'AULA' | 'PREDETERMINADO' }

/** HU-15: modo de ayuda del tutor para el aula de esta ruta. Ante cualquier fallo se guía con pistas. */
export async function fetchTutorSupport(routeId: string, signal?: AbortSignal): Promise<TutorSupport> {
  const fallback: TutorSupport = { mode: 'PISTAS_GUIADAS', classroomName: null, source: 'PREDETERMINADO' }
  try {
    const res = await httpRequest(`/api/v1/student/tutor-support?routeId=${encodeURIComponent(routeId)}`, {
      credentials: 'same-origin',
      signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(10000)]) : AbortSignal.timeout(10000),
    })
    if (!res.ok) return fallback
    const data = (await res.json()) as TutorSupport
    return data.mode === 'EXPLICACION_DIRECTA' || data.mode === 'PISTAS_GUIADAS' ? data : fallback
  } catch (error) {
    if (signal?.aborted) throw error
    return fallback
  }
}

export interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
}

export async function generateRoadmapFromFile(
  fileOrFiles: File | File[],
  gradeNumber?: number,
  subjectCode?: string,
  stopCount?: number
): Promise<GeneratedRoadmap> {
  const formData = new FormData()
  const fileList = Array.isArray(fileOrFiles) ? fileOrFiles : [fileOrFiles]
  
  fileList.forEach((f) => {
    formData.append('files', f)
  })
  if (fileList.length > 0) {
    formData.append('file', fileList[0])
  }
  
  if (gradeNumber !== undefined && gradeNumber !== null) {
    formData.append('gradeNumber', String(gradeNumber))
  }
  if (subjectCode) {
    formData.append('subjectCode', subjectCode)
  }
<<<<<<< Updated upstream
  // Cantidad de paradas pedida por el docente. El servicio de IA puede ignorarla; la web recorta a 10 igualmente.
  if (stopCount !== undefined && stopCount !== null) {
    formData.append('stopCount', String(stopCount))
=======
  if (stopCount !== undefined && stopCount !== null) {
    formData.append('stopCount', String(Math.max(1, Math.min(10, stopCount))))
>>>>>>> Stashed changes
  }

  const res = await httpRequest('/api/v1/ia/roadmap/generate-from-file', {
    method: 'POST',
    body: formData,
  })

  if (!res.ok) {
    const errorData = await res.json().catch(() => ({ detail: 'Error en el servidor de IA' }))
    throw new Error(errorData.detail || 'Error al procesar el archivo')
  }

  const data = await res.json()
  return data.roadmap
}

export async function generateRoadmapFromText(
  text: string,
  gradeNumber?: number,
  subjectCode?: string
): Promise<GeneratedRoadmap> {
  const res = await httpRequest('/api/v1/ia/roadmap/generate-from-text', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ text, gradeNumber, subjectCode }),
  })

  if (!res.ok) {
    const errorData = await res.json().catch(() => ({ detail: 'Error en el servidor de IA' }))
    throw new Error(errorData.detail || 'Error al generar la ruta')
  }

  const data = await res.json()
  return data.roadmap
}

export async function askRupiTutor(
  message: string,
  context?: ChatContext,
  history?: ChatMessage[]
): Promise<string> {
  const res = await httpRequest('/api/v1/ia/tutor/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ message, context, history }),
  })

  if (!res.ok) {
    const errorData = await res.json().catch(() => ({ detail: 'Error al consultar a Rupi' }))
    throw new Error(errorData.detail || 'Error de comunicación con Rupi')
  }

  const data = await res.json()
  return data.reply
}

export interface TutorConsent {
  granted: boolean
  state: 'PENDIENTE' | 'OTORGADO' | 'REVOCADO'
  tutorName: string | null
  relation: string | null
  versionNotice: string
  updatedAt: string | null
}

export async function fetchTutorConsent(signal?: AbortSignal): Promise<TutorConsent> {
  const res = await httpRequest('/api/v1/student/tutor/consent', {
    credentials: 'same-origin',
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(10000)]) : AbortSignal.timeout(10000),
  })
  if (!res.ok) throw new Error('No se pudo consultar el permiso del apoderado.')
  return res.json()
}

export async function updateTutorConsent(
  granted: boolean,
  tutorName?: string,
  relation?: string
): Promise<TutorConsent> {
  const res = await httpRequest('/api/v1/student/tutor/consent', {
    method: 'PUT',
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ granted, tutorName, relation }),
  })
  if (!res.ok) {
    const err = await res.json().catch(() => ({}))
    throw new Error(err.message || err.detail || 'No se pudo actualizar el permiso.')
  }
  return res.json()
}
