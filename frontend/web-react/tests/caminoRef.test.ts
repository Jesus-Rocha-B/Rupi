import { test } from 'node:test'
import assert from 'node:assert/strict'
import { buildAppPath } from '../src/routing/appPaths.ts'
import { createLatestGate, decideCaminoRef, isAbortError, type CaminoRefInput } from '../src/routing/caminoRef.ts'

const COM = { versionRouteId: 'uuid-com', slug: 'rupi-comunicacion-2' }
const MAT = { versionRouteId: 'uuid-mat', slug: 'rupi-matematica-2' }
const CYT = { versionRouteId: 'uuid-cyt', slug: 'rupi-ciencia-tecnologia-2' }

const base: CaminoRefInput = { routeId: '', route: null, loading: false, failed: false, stableRef: '' }

/** Simula el efecto de URL: aplica la decisión y guarda la ref estable como lo hace App.tsx. */
function urlSequence(steps: Array<Partial<CaminoRefInput>>): string[] {
  let stableRef = ''
  return steps.map(step => {
    const decision = decideCaminoRef({ ...base, ...step, stableRef })
    if (decision.stable) stableRef = decision.ref
    return buildAppPath('camino', decision.ref)
  })
}

test('una ruta cargada usa su slug y, sin slug, su UUID', () => {
  assert.deepEqual(decideCaminoRef({ ...base, route: COM }), { ref: 'rupi-comunicacion-2', stable: true })
  assert.deepEqual(decideCaminoRef({ ...base, route: { versionRouteId: 'uuid-x' } }), { ref: 'uuid-x', stable: true })
  assert.equal(decideCaminoRef({ ...base, routeId: 'rupi-matematica-2', route: MAT }).ref, 'rupi-matematica-2')
  assert.equal(decideCaminoRef({ ...base, routeId: 'uuid-mat', route: MAT }).ref, 'rupi-matematica-2')
})

test('cambiar de área mientras carga no deja la URL en /mi-camino', () => {
  const urls = urlSequence([
    { route: COM },                     // Comunicación cargada
    { loading: true },                  // clic en Matemática: routeId '' y ruta nula
    { loading: true },                  // clic en Ciencia y Tecnología antes de que llegue Matemática
    { route: CYT },                     // llega Ciencia y Tecnología
  ])
  assert.deepEqual(urls, [
    '/mi-camino/rupi-comunicacion-2',
    '/mi-camino/rupi-comunicacion-2',
    '/mi-camino/rupi-comunicacion-2',
    '/mi-camino/rupi-ciencia-tecnologia-2',
  ])
  assert.ok(!urls.includes('/mi-camino'))
})

test('A → B → C rápidos: la URL final es la de C y la respuesta tardía de A no la pisa', () => {
  const gate = createLatestGate()
  const tokenA = gate.next()
  const tokenB = gate.next()
  const tokenC = gate.next()
  // Llegan fuera de orden: C, luego A tarde. Solo la vigente se aplica.
  let shown: CaminoRefInput['route'] = null
  if (gate.isCurrent(tokenC)) shown = CYT
  if (gate.isCurrent(tokenA)) shown = COM
  if (gate.isCurrent(tokenB)) shown = MAT
  assert.equal(shown, CYT)
  assert.equal(buildAppPath('camino', decideCaminoRef({ ...base, route: shown, stableRef: 'rupi-comunicacion-2' }).ref),
    '/mi-camino/rupi-ciencia-tecnologia-2')
})

test('un fallo de red conserva la última ruta estable', () => {
  assert.deepEqual(urlSequence([{ route: MAT }, { loading: true }, { failed: true }]), [
    '/mi-camino/rupi-matematica-2',
    '/mi-camino/rupi-matematica-2',
    '/mi-camino/rupi-matematica-2',
  ])
})

test('ruta inexistente: la URL pedida se mantiene mientras se ve el error', () => {
  assert.deepEqual(decideCaminoRef({ ...base, routeId: 'xd', loading: true, stableRef: 'rupi-matematica-2' }), { ref: 'xd', stable: false })
  assert.deepEqual(decideCaminoRef({ ...base, routeId: 'xd', stableRef: 'rupi-matematica-2' }), { ref: 'xd', stable: false })
})

test('un área sin ruta ("Ruta en preparación") sí termina en /mi-camino', () => {
  assert.deepEqual(urlSequence([{ route: MAT }, { loading: true }, {}]), [
    '/mi-camino/rupi-matematica-2',
    '/mi-camino/rupi-matematica-2',
    '/mi-camino',
  ])
})

test('isAbortError reconoce cancelaciones y nada más', () => {
  assert.equal(isAbortError(new DOMException('cancelado', 'AbortError')), true)
  assert.equal(isAbortError({ name: 'AbortError' }), true)
  assert.equal(isAbortError(new DOMException('tiempo', 'TimeoutError')), false)
  assert.equal(isAbortError(new Error('red')), false)
  assert.equal(isAbortError(null), false)
})
