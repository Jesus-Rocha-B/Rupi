/**
 * Capa común de red del aula: reintento breve de lecturas ante fallos pasajeros y mensajes amables.
 *
 * Una lectura (GET) que choca con el servidor reiniciándose o con la red un instante caída se reintenta dos veces
 * (a los 400 ms y a los 1200 ms). Nunca se reintentan escrituras ni respuestas 4xx, y una cancelación (AbortError)
 * no se reintenta ni se muestra: es el aviso normal de que la pantalla ya no necesita esa respuesta.
 */
import axios from 'axios'
import { isAbortError } from '../routing/caminoRef.ts'

export { isAbortError }

export const apiClient = axios.create({
  withCredentials: true,
  validateStatus: () => true,
})

export const CONNECTION_MESSAGE = 'No pudimos conectar con Rupi. Revisa tu conexión e inténtalo de nuevo.'

/** Esperas antes de cada reintento de una lectura. */
export const RETRY_DELAYS_MS = [400, 1200] as const
const RETRYABLE_STATUS = new Set([502, 503, 504])

/** Mensajes técnicos del navegador que nunca deben llegar a la pantalla. */
const TECHNICAL_MESSAGES = [
  /failed to fetch/i,
  /networkerror/i,
  /load failed/i,
  /network request failed/i,
  /signal timed out/i,
  /the operation was aborted/i,
  /the user aborted a request/i,
]

function errorName(error: unknown): string {
  return typeof error === 'object' && error !== null && typeof (error as { name?: unknown }).name === 'string'
    ? (error as { name: string }).name
    : ''
}

/** Fallo de red o de tiempo de espera (no una respuesta del servidor ni una cancelación). */
export function isNetworkError(error: unknown): boolean {
  if (isAbortError(error)) return false
  return error instanceof TypeError || errorName(error) === 'TimeoutError'
}

function isReadOnly(init: RequestInit = {}): boolean {
  const method = (init.method ?? 'GET').toUpperCase()
  return method === 'GET' || method === 'HEAD'
}

function wait(ms: number, signal?: AbortSignal | null): Promise<void> {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) {
      reject(signal.reason ?? new DOMException('Cancelado', 'AbortError'))
      return
    }
    const timer = setTimeout(() => {
      signal?.removeEventListener('abort', onAbort)
      resolve()
    }, ms)
    function onAbort() {
      clearTimeout(timer)
      reject(signal?.reason ?? new DOMException('Cancelado', 'AbortError'))
    }
    signal?.addEventListener('abort', onAbort, { once: true })
  })
}

const NULL_BODY_STATUS = new Set([204, 205, 304])

function normalizeHeaders(raw?: HeadersInit): Record<string, string> {
  const out: Record<string, string> = {}
  if (!raw) return out
  new Headers(raw).forEach((value, key) => {
    out[key] = value
  })
  return out
}

export async function axiosTransport(input: RequestInfo | URL, init: RequestInit = {}): Promise<Response> {
  const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url
  const headers = normalizeHeaders(init.headers)
  if (init.body instanceof FormData) {
    delete headers['content-type']
    delete headers['Content-Type']
  }
  try {
    const res = await apiClient.request<ArrayBuffer>({
      url,
      method: (init.method ?? 'GET').toUpperCase(),
      headers,
      data: init.body,
      withCredentials: init.credentials !== 'omit',
      signal: init.signal ?? undefined,
      responseType: 'arraybuffer',
    })
    const resHeaders = new Headers()
    Object.entries(res.headers).forEach(([key, value]) => {
      if (Array.isArray(value)) {
        value.forEach(v => resHeaders.append(key, String(v)))
      } else if (value !== undefined) {
        resHeaders.set(key, String(value))
      }
    })
    const body = NULL_BODY_STATUS.has(res.status) ? null : res.data
    return new Response(body, {
      status: res.status,
      statusText: res.statusText,
      headers: resHeaders,
    })
  } catch (error) {
    if (axios.isCancel(error) || init.signal?.aborted) {
      throw init.signal?.reason ?? new DOMException('Cancelado', 'AbortError')
    }
    if (axios.isAxiosError(error)) {
      if (error.code === 'ECONNABORTED') {
        throw new DOMException(error.message, 'TimeoutError')
      }
      throw new TypeError(error.message || 'Network Error', { cause: error })
    }
    throw error
  }
}

/**
 * Petición HTTP vía Axios con reintento para lecturas: solo GET/HEAD, solo ante fallo de red o 502/503/504,
 * y nunca después de que la petición se canceló. Las escrituras pasan tal cual, sin reintento.
 */
export async function fetchWithRetry(
  input: RequestInfo | URL,
  init: RequestInit = {},
  delays: readonly number[] = RETRY_DELAYS_MS,
  fetcher: (input: RequestInfo | URL, init?: RequestInit) => Promise<Response> = axiosTransport,
): Promise<Response> {
  if (!isReadOnly(init)) return fetcher(input, init)
  for (let attempt = 0; ; attempt++) {
    const canRetry = attempt < delays.length
    try {
      const response = await fetcher(input, init)
      if (!canRetry || !RETRYABLE_STATUS.has(response.status)) return response
    } catch (error) {
      if (!canRetry || init.signal?.aborted || !isNetworkError(error)) throw error
    }
    await wait(delays[attempt], init.signal)
  }
}

export const httpRequest = fetchWithRetry

/**
 * Texto para mostrar a la persona, o null si no hay nada que mostrar (una cancelación).
 * Los mensajes del servidor (ApiError y errores con texto propio) se respetan; los técnicos del navegador no.
 */
export function friendlyErrorMessage(error: unknown, fallback = CONNECTION_MESSAGE): string | null {
  if (isAbortError(error)) return null
  if (isNetworkError(error)) return CONNECTION_MESSAGE
  const status = typeof error === 'object' && error !== null ? (error as { status?: unknown }).status : undefined
  if (typeof status === 'number' && RETRYABLE_STATUS.has(status)) return CONNECTION_MESSAGE
  const message = error instanceof Error ? error.message.trim() : ''
  if (!message || TECHNICAL_MESSAGES.some(pattern => pattern.test(message))) return fallback
  return message
}
