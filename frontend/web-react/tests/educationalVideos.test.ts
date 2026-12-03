import { test } from 'node:test'
import assert from 'node:assert/strict'
import { resolveEducationalVideo } from '../src/utils/educationalVideos.ts'

test('una parada sin enlace no recibe un video por su título, área o posición', () => {
  assert.equal(resolveEducationalVideo([], 'Los números del 1 al 100'), null)
  assert.equal(resolveEducationalVideo([{ type: 'DESTACADO', text: 'Sumas' }], 'Sumas'), null)
})

test('solo un bloque VIDEO guardado se usa como video', () => {
  const url = 'https://www.youtube.com/watch?v=fVh43cTZzTE'
  assert.equal(resolveEducationalVideo([{ type: 'ENLACE', url }], 'Conteo'), null)
  assert.equal(resolveEducationalVideo([{ type: 'VIDEO', url }], 'Conteo')?.watchUrl, url)
  const uploaded = '/api/v1/materials/123e4567-e89b-12d3-a456-426614174000/download'
  assert.equal(resolveEducationalVideo([{ type: 'VIDEO', url: uploaded }], 'Conteo')?.isDirectVideo, true)
})
