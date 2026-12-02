import { test } from 'node:test'
import assert from 'node:assert/strict'
import { CONNECTION_MESSAGE, fetchWithRetry, friendlyErrorMessage, isNetworkError } from '../src/services/http.ts'

/** Error con estado HTTP, como ApiError. */
function apiError(status: number, message: string) {
  return Object.assign(new Error(message), { name: 'ApiError', status })
}

test('friendlyErrorMessage: "Failed to fetch" pasa a un mensaje amable', () => {
  assert.equal(friendlyErrorMessage(new TypeError('Failed to fetch')), CONNECTION_MESSAGE)
  assert.equal(friendlyErrorMessage(new TypeError('NetworkError when attempting to fetch resource.')), CONNECTION_MESSAGE)
  assert.equal(friendlyErrorMessage(new DOMException('signal timed out', 'TimeoutError')), CONNECTION_MESSAGE)
})

test('friendlyErrorMessage: una cancelación no se muestra', () => {
  assert.equal(friendlyErrorMessage(new DOMException('The operation was aborted.', 'AbortError')), null)
  assert.equal(friendlyErrorMessage({ name: 'AbortError' }), null)
})

test('friendlyErrorMessage: los textos del servidor se respetan y 502/503/504 son de conexión', () => {
  assert.equal(friendlyErrorMessage(apiError(401, 'Tu sesión terminó.')), 'Tu sesión terminó.')
  assert.equal(friendlyErrorMessage(apiError(403, 'No tienes acceso a esta ruta.')), 'No tienes acceso a esta ruta.')
  assert.equal(friendlyErrorMessage(apiError(404, 'Ruta no encontrada')), 'Ruta no encontrada')
  assert.equal(friendlyErrorMessage(apiError(500, 'No se pudo consultar la información (500)')), 'No se pudo consultar la información (500)')
  assert.equal(friendlyErrorMessage(apiError(503, 'Service Unavailable')), CONNECTION_MESSAGE)
  assert.equal(friendlyErrorMessage(new Error('No se pudo cargar la tabla de posiciones del aula.')), 'No se pudo cargar la tabla de posiciones del aula.')
  assert.equal(friendlyErrorMessage(new Error(''), 'Mensaje de la pantalla'), 'Mensaje de la pantalla')
  assert.equal(friendlyErrorMessage('raro', 'Mensaje de la pantalla'), 'Mensaje de la pantalla')
})

test('isNetworkError distingue red, cancelación y respuestas del servidor', () => {
  assert.equal(isNetworkError(new TypeError('Failed to fetch')), true)
  assert.equal(isNetworkError(new DOMException('x', 'AbortError')), false)
  assert.equal(isNetworkError(apiError(404, 'x')), false)
})

/** fetch simulado que devuelve, en orden, cada resultado de la lista (Response o error). */
function fakeFetch(results: Array<number | Error>) {
  const calls: RequestInit[] = []
  const fetcher = (async (_input: RequestInfo | URL, init: RequestInit = {}) => {
    calls.push(init)
    const next = results[Math.min(calls.length - 1, results.length - 1)]
    if (next instanceof Error) throw next
    return new Response(null, { status: next })
  }) as typeof fetch
  return { fetcher, calls }
}

test('fetchWithRetry reintenta una lectura ante un fallo de red y devuelve la respuesta buena', async () => {
  const { fetcher, calls } = fakeFetch([new TypeError('Failed to fetch'), 200])
  const response = await fetchWithRetry('/api', {}, [0, 0], fetcher)
  assert.equal(response.status, 200)
  assert.equal(calls.length, 2)
})

test('fetchWithRetry reintenta 502/503/504 como máximo dos veces', async () => {
  const { fetcher, calls } = fakeFetch([503, 502, 504, 200])
  const response = await fetchWithRetry('/api', { method: 'GET' }, [0, 0], fetcher)
  assert.equal(response.status, 504)
  assert.equal(calls.length, 3)
})

test('fetchWithRetry no reintenta 4xx, escrituras ni cancelaciones', async () => {
  const notFound = fakeFetch([404, 200])
  assert.equal((await fetchWithRetry('/api', {}, [0, 0], notFound.fetcher)).status, 404)
  assert.equal(notFound.calls.length, 1)

  const post = fakeFetch([new TypeError('Failed to fetch'), 200])
  await assert.rejects(fetchWithRetry('/api', { method: 'POST' }, [0, 0], post.fetcher), TypeError)
  assert.equal(post.calls.length, 1)

  const controller = new AbortController()
  controller.abort()
  const aborted = fakeFetch([new DOMException('cancelado', 'AbortError'), 200])
  await assert.rejects(fetchWithRetry('/api', { signal: controller.signal }, [0, 0], aborted.fetcher))
  assert.equal(aborted.calls.length, 1)
})

test('fetchWithRetry se rinde tras los reintentos y deja pasar el error de red', async () => {
  const { fetcher, calls } = fakeFetch([new TypeError('Failed to fetch')])
  await assert.rejects(fetchWithRetry('/api', {}, [0, 0], fetcher), TypeError)
  assert.equal(calls.length, 3)
})
