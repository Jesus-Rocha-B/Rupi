import { httpRequest } from './http'

/** Reglas de calificación de un aula. Sin configuración propia, `custom` es false y rigen los valores de Rupi. */
export type GradingAttempt = 'ULTIMO' | 'MEJOR' | 'PRIMERO'
export type GradingWeight = 'IGUAL' | 'PUNTOS'
export interface GradingRules {
  ad: number; a: number; b: number; attempt: GradingAttempt
  alertPercent: number; alertMinimum: number; weight: GradingWeight
  custom: boolean; updatedAt: string | null
}
export type GradingRulesInput = Omit<GradingRules, 'custom' | 'updatedAt'>
export const DEFAULT_GRADING_RULES: GradingRules = { ad: 18, a: 14, b: 11, attempt: 'ULTIMO', alertPercent: 70, alertMinimum: 2, weight: 'IGUAL', custom: false, updatedAt: null }
export const ATTEMPT_LABELS: Record<GradingAttempt, string> = { ULTIMO: 'Último intento completo', MEJOR: 'Mejor intento', PRIMERO: 'Primer intento' }
export const WEIGHT_LABELS: Record<GradingWeight, string> = { IGUAL: 'Todas pesan igual', PUNTOS: 'Según sus puntos' }
const decimal = (value: number) => value.toLocaleString('es-PE', { maximumFractionDigits: 1 })
export const scaleText = (r: Pick<GradingRules, 'ad' | 'a' | 'b'>) => `AD ≥ ${decimal(r.ad)} · A ≥ ${decimal(r.a)} · B ≥ ${decimal(r.b)}`
export const alertText = (r: Pick<GradingRules, 'alertPercent' | 'alertMinimum'>) => `Menos del ${r.alertPercent} % · desde ${r.alertMinimum} ${r.alertMinimum === 1 ? 'respuesta' : 'respuestas'}`

async function request(room: string, init: RequestInit = {}, signal?: AbortSignal): Promise<GradingRules> {
  const response = await httpRequest(`/api/v1/teacher/results-reports/classrooms/${encodeURIComponent(room)}/grading-rules`, {
    ...init, credentials: 'same-origin', headers: { 'Content-Type': 'application/json' },
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(15000)]) : AbortSignal.timeout(15000),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => null) as { detail?: string; message?: string } | null
    throw new Error(problem?.detail || problem?.message || 'No pudimos guardar las reglas. Comprueba tu conexión y el acceso al aula.')
  }
  return response.json()
}
export const fetchGradingRules = (room: string, signal?: AbortSignal) => request(room, {}, signal)
export const saveGradingRules = (room: string, rules: GradingRulesInput) => request(room, { method: 'PUT', body: JSON.stringify(rules) })
export const resetGradingRules = (room: string) => request(room, { method: 'DELETE' })
