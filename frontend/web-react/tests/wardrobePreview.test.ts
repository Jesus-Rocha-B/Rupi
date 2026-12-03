import { test } from 'node:test'
import assert from 'node:assert/strict'
import { equippedFromItems, isPreviewEmpty, resetPreview, tryOnPreview } from '../src/components/wardrobePreview.ts'

const items = [
  { codigo: 'BIRRETE', tipo: 'SOMBRERO' as const, equipado: true },
  { codigo: 'CAPA_ANDINA', tipo: 'VESTIMENTA' as const, equipado: true },
  { codigo: 'PONCHO', tipo: 'VESTIMENTA' as const, equipado: false },
  { codigo: 'ARCOIRIS', tipo: 'FONDO' as const, equipado: false },
]

test('la vista previa parte de lo equipado y guardado', () => {
  assert.deepEqual(equippedFromItems(items), { sombrero: 'BIRRETE', vestimenta: 'CAPA_ANDINA' })
  assert.deepEqual(equippedFromItems([]), {})
})

test('Restablecer probador deja a Rupi sin ningún accesorio', () => {
  const reset = resetPreview()
  assert.deepEqual(reset, { sombrero: null, vestimenta: null, fondo: null, skin: null })
  assert.equal(isPreviewEmpty(reset), true)
  assert.equal(isPreviewEmpty(equippedFromItems(items)), false)
  assert.equal(isPreviewEmpty({}), true)
})

test('después de restablecer, probarse un accesorio lo muestra normal', () => {
  const afterReset = tryOnPreview(resetPreview(), { codigo: 'PONCHO', tipo: 'VESTIMENTA' })
  assert.deepEqual(afterReset, { sombrero: null, vestimenta: 'PONCHO', fondo: null, skin: null })
  assert.equal(isPreviewEmpty(afterReset), false)
})

test('probarse algo cambia solo su lugar y tocarlo otra vez lo quita', () => {
  const start = equippedFromItems(items)
  const withPoncho = tryOnPreview(start, { codigo: 'PONCHO', tipo: 'VESTIMENTA' })
  assert.deepEqual(withPoncho, { sombrero: 'BIRRETE', vestimenta: 'PONCHO' })
  assert.deepEqual(tryOnPreview(withPoncho, { codigo: 'PONCHO', tipo: 'VESTIMENTA' }), { sombrero: 'BIRRETE', vestimenta: null })
  assert.deepEqual(tryOnPreview(start, { codigo: 'ARCOIRIS', tipo: 'FONDO' }).fondo, 'ARCOIRIS')
})

test('restablecer la vista previa no toca lo equipado de las tarjetas', () => {
  resetPreview()
  assert.deepEqual(items.filter(item => item.equipado).map(item => item.codigo), ['BIRRETE', 'CAPA_ANDINA'])
})

test('la skin del evento se guarda y se prueba como un accesorio más', () => {
  const withSkin = [...items, { codigo: 'RUPI_INCA', tipo: 'SKIN' as const, equipado: true }]
  assert.equal(equippedFromItems(withSkin).skin, 'RUPI_INCA')
  const tried = tryOnPreview(resetPreview(), { codigo: 'RUPI_INCA', tipo: 'SKIN' })
  assert.equal(tried.skin, 'RUPI_INCA')
  assert.equal(isPreviewEmpty(tried), false)
  assert.equal(tryOnPreview(tried, { codigo: 'RUPI_INCA', tipo: 'SKIN' }).skin, null)
})
