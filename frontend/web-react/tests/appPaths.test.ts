import { test } from 'node:test'
import assert from 'node:assert/strict'
import { buildAppPath, parseAppPath } from '../src/routing/appPaths.ts'

test('la raíz es /inicio y /mi-camino muestra Mi Camino sin ruta', () => {
  assert.deepEqual(parseAppPath('/'), { view: 'inicio', routeId: '', nodeId: '' })
  assert.deepEqual(parseAppPath('/mi-camino'), { view: 'camino', routeId: '', nodeId: '' })
  assert.deepEqual(parseAppPath('/mi-camino/'), { view: 'camino', routeId: '', nodeId: '' })
})

test('/mi-camino/:routeId abre el mapa de esa ruta', () => {
  assert.deepEqual(parseAppPath('/mi-camino/abc-123'), { view: 'camino', routeId: 'abc-123', nodeId: '' })
})

test('/mi-camino/:routeId/parada/:nodeId abre la lección', () => {
  assert.deepEqual(parseAppPath('/mi-camino/r1/parada/n9'), { view: 'leccion', routeId: 'r1', nodeId: 'n9' })
})

test('las pantallas sueltas se reconocen', () => {
  assert.equal(parseAppPath('/explorar')?.view, 'explorar')
  assert.equal(parseAppPath('/perfil')?.view, 'perfil')
  assert.equal(parseAppPath('/repaso')?.view, 'repaso')
  assert.equal(parseAppPath('/reto-diario')?.view, 'reto-diario')
  assert.equal(parseAppPath('/inicio')?.view, 'inicio')
})

test('rutas desconocidas o mal formadas devuelven null', () => {
  assert.equal(parseAppPath('/no-existe'), null)
  assert.equal(parseAppPath('/mi-camino/r1/otra-cosa'), null)
  assert.equal(parseAppPath('/mi-camino/r1/parada'), null)
  assert.equal(parseAppPath('/explorar/extra'), null)
})

test('decodifica ids con caracteres codificados y tolera % mal formado', () => {
  assert.equal(parseAppPath('/mi-camino/a%20b')?.routeId, 'a b')
  assert.equal(parseAppPath('/mi-camino/100%')?.routeId, '100%')
})

test('buildAppPath genera rutas que parseAppPath vuelve a leer igual', () => {
  const cases = [
    buildAppPath('camino'),
    buildAppPath('camino', 'r1'),
    buildAppPath('leccion', 'r1', 'n9'),
    buildAppPath('explorar'),
    buildAppPath('perfil'),
  ]
  assert.deepEqual(cases, ['/mi-camino', '/mi-camino/r1', '/mi-camino/r1/parada/n9', '/explorar', '/perfil'])
  for (const path of cases) assert.notEqual(parseAppPath(path), null, path)
  assert.deepEqual(parseAppPath(buildAppPath('leccion', 'a b', 'x/y')), { view: 'leccion', routeId: 'a b', nodeId: 'x/y' })
})

test('una lección sin ruta o sin parada cae al mapa', () => {
  assert.equal(buildAppPath('leccion', '', 'n1'), '/mi-camino')
  assert.equal(buildAppPath('leccion', 'r1', ''), '/mi-camino/r1')
})
