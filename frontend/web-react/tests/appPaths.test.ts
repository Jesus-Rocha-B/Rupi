import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  buildAppPath,
  buildNodeSlugs,
  challengeDateFromIso,
  nodeSlug,
  normalizeChallengeDate,
  parseAppPath,
  isReservedRootSegment,
  sanitizeReturnPath,
  slugifyAlias,
  teacherEditRef, TEACHER_REPORT_TABS, teacherReportTabFromSegment } from '../src/routing/appPaths.ts'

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

test('/perfil y /perfil/:alias abren el perfil', () => {
  assert.deepEqual(parseAppPath('/perfil'), { view: 'perfil', routeId: '', nodeId: '', alias: '' })
  assert.deepEqual(parseAppPath('/perfil/'), { view: 'perfil', routeId: '', nodeId: '', alias: '' })
  assert.deepEqual(parseAppPath('/perfil/ana-gomez'), { view: 'perfil', routeId: '', nodeId: '', alias: 'ana-gomez' })
  assert.equal(parseAppPath('/perfil/ana%20gomez')?.alias, 'ana gomez')
  assert.equal(parseAppPath('/perfil/ana/extra'), null)
})

test('buildAppPath del perfil con y sin alias vuelve a leerse igual', () => {
  assert.equal(buildAppPath('perfil'), '/perfil')
  assert.equal(buildAppPath('perfil', 'ana-gomez-2'), '/perfil/ana-gomez-2')
  assert.equal(parseAppPath(buildAppPath('perfil', 'ana-gomez-2'))?.alias, 'ana-gomez-2')
  assert.equal(parseAppPath(buildAppPath('perfil', 'a b'))?.alias, 'a b')
})

test('slugifyAlias usa la misma normalización que el backend', () => {
  assert.equal(slugifyAlias('Ana Gómez_2'), 'ana-gomez-2')
  assert.equal(slugifyAlias('  Niños de Ayacucho!! '), 'ninos-de-ayacucho')
  assert.equal(slugifyAlias(''), '')
  assert.equal(slugifyAlias(null), '')
  assert.equal(slugifyAlias('¿¡?'), '')
  assert.equal(slugifyAlias('mateo.quispe'), 'mateo-quispe')
  assert.equal(slugifyAlias('a'.repeat(29) + ' bcdef'), 'a'.repeat(29))
})

test('/login es la vista de inicio de sesión', () => {
  assert.deepEqual(parseAppPath('/login'), { view: 'login', routeId: '', nodeId: '' })
  assert.equal(buildAppPath('login'), '/login')
  assert.equal(parseAppPath('/login/extra'), null)
})

test('sanitizeReturnPath solo acepta rutas internas conocidas', () => {
  assert.equal(sanitizeReturnPath('/mi-camino/x'), '/mi-camino/x')
  assert.equal(sanitizeReturnPath('/perfil/mateo'), '/perfil/mateo')
  assert.equal(sanitizeReturnPath('/mi-camino/r1/parada/n9?x=1#top'), '/mi-camino/r1/parada/n9?x=1#top')
  assert.equal(sanitizeReturnPath('//evil.com'), null)
  assert.equal(sanitizeReturnPath('https://evil.com'), null)
  assert.equal(sanitizeReturnPath('javascript:alert(1)'), null)
  assert.equal(sanitizeReturnPath('/login'), null)
  assert.equal(sanitizeReturnPath(''), null)
  assert.equal(sanitizeReturnPath(null), null)
  assert.equal(sanitizeReturnPath('/\\evil.com'), null)
  assert.equal(sanitizeReturnPath('/no-existe'), null)
  assert.equal(sanitizeReturnPath('/mi-camino/../login'), null)
})

test('/reto-diario y /reto-diario/:fecha abren el reto', () => {
  assert.deepEqual(parseAppPath('/reto-diario'), { view: 'reto-diario', routeId: '', nodeId: '', date: '' })
  assert.deepEqual(parseAppPath('/reto-diario/2-12-2026'), { view: 'reto-diario', routeId: '', nodeId: '', date: '2-12-2026' })
  assert.equal(parseAppPath('/reto-diario/2-12-2026/extra'), null)
  assert.equal(buildAppPath('reto-diario'), '/reto-diario')
  assert.equal(buildAppPath('reto-diario', '2-12-2026'), '/reto-diario/2-12-2026')
  assert.equal(parseAppPath(buildAppPath('reto-diario', '2-12-2026'))?.date, '2-12-2026')
})

test('normalizeChallengeDate acepta D-M-YYYY real y quita los ceros', () => {
  assert.equal(normalizeChallengeDate('2-12-2026'), '2-12-2026')
  assert.equal(normalizeChallengeDate('02-12-2026'), '2-12-2026')
  assert.equal(normalizeChallengeDate('29-2-2028'), '29-2-2028')
  assert.equal(normalizeChallengeDate('31-2-2026'), null)
  assert.equal(normalizeChallengeDate('29-2-2026'), null)
  assert.equal(normalizeChallengeDate('0-1-2026'), null)
  assert.equal(normalizeChallengeDate('1-13-2026'), null)
  assert.equal(normalizeChallengeDate('hoy'), null)
  assert.equal(normalizeChallengeDate('2026-12-02'), null)
  assert.equal(normalizeChallengeDate(''), null)
})

test('challengeDateFromIso usa la fecha de la API y, sin ella, la fecha local', () => {
  assert.equal(challengeDateFromIso('2026-12-02'), '2-12-2026')
  assert.equal(challengeDateFromIso('2026-01-09'), '9-1-2026')
  assert.equal(challengeDateFromIso(null, new Date(2026, 11, 2)), '2-12-2026')
  assert.equal(challengeDateFromIso('2026-02-31', new Date(2026, 0, 5)), '5-1-2026')
})

test('/repaso y /repaso/:slug abren el repaso', () => {
  assert.deepEqual(parseAppPath('/repaso'), { view: 'repaso', routeId: '', nodeId: '', slug: '' })
  assert.deepEqual(parseAppPath('/repaso/numeros-magicos'), { view: 'repaso', routeId: '', nodeId: '', slug: 'numeros-magicos' })
  assert.equal(parseAppPath('/repaso/a/b'), null)
  assert.equal(buildAppPath('repaso'), '/repaso')
  assert.equal(buildAppPath('repaso', 'numeros-magicos'), '/repaso/numeros-magicos')
  assert.equal(parseAppPath(buildAppPath('repaso', 'numeros-magicos'))?.slug, 'numeros-magicos')
})

test('nodeSlug quita tildes, símbolos y el prefijo "Parada N:"', () => {
  assert.equal(nodeSlug('Parada 1: Números mágicos', 1), 'numeros-magicos')
  assert.equal(nodeSlug('parada 12 - ¡Sumas y restas!', 12), 'sumas-y-restas')
  assert.equal(nodeSlug('Geometría en Ayacucho', 3), 'geometria-en-ayacucho')
  assert.equal(nodeSlug('Paradas del río', 2), 'paradas-del-rio')
  assert.equal(nodeSlug('', 4), 'parada-4')
  assert.equal(nodeSlug('Parada 5:', 5), 'parada-5')
  assert.equal(nodeSlug('¿?', 6), 'parada-6')
})

test('buildNodeSlugs numera los repetidos en el orden de las paradas', () => {
  const slugs = buildNodeSlugs([
    { id: 'c', title: 'Parada 3: Números mágicos', sequence: 3 },
    { id: 'a', title: 'Parada 1: Números mágicos', sequence: 1 },
    { id: 'b', title: 'Números Mágicos', sequence: 2 },
    { id: 'd', title: 'Formas', sequence: 4 },
  ])
  assert.deepEqual(
    ['a', 'b', 'c', 'd'].map(id => slugs.get(id)),
    ['numeros-magicos', 'numeros-magicos-2', 'numeros-magicos-3', 'formas'],
  )
})

test('/panel-docente y /:slug/edit son las vistas del docente', () => {
  assert.deepEqual(parseAppPath('/panel-docente'), { view: 'panel-docente', routeId: '', nodeId: '' })
  assert.deepEqual(parseAppPath('/taller-de-cuentos-y-mitos-andinos/edit'),
    { view: 'editar-roadmap', routeId: 'taller-de-cuentos-y-mitos-andinos', nodeId: '' })
  assert.equal(buildAppPath('panel-docente'), '/panel-docente')
  assert.equal(buildAppPath('editar-roadmap', 'las-bienaventuranzas-2'), '/las-bienaventuranzas-2/edit')
  assert.equal(buildAppPath('editar-roadmap'), '/panel-docente')
  assert.equal(parseAppPath(buildAppPath('editar-roadmap', 'a b'))?.routeId, 'a b')
  assert.equal(parseAppPath('/panel-docente/extra'), null)
  assert.equal(parseAppPath('/taller/edit/otra'), null)
})

test('los nombres reservados nunca se leen como un roadmap a editar', () => {
  assert.equal(parseAppPath('/perfil/edit')?.view, 'perfil')
  assert.equal(parseAppPath('/perfil/edit')?.alias, 'edit')
  assert.equal(parseAppPath('/repaso/edit')?.view, 'repaso')
  assert.equal(parseAppPath('/mi-camino/edit')?.view, 'camino')
  assert.equal(parseAppPath('/panel-docente/edit'), null)
  assert.equal(parseAppPath('/login/edit'), null)
  assert.equal(isReservedRootSegment('panel-docente'), true)
  assert.equal(isReservedRootSegment('taller-de-cuentos'), false)
})

test('teacherEditRef usa el slug y, si falta o está reservado, el routeId', () => {
  assert.equal(teacherEditRef({ routeId: 'uuid-1', slug: 'taller-de-cuentos' }), 'taller-de-cuentos')
  assert.equal(teacherEditRef({ routeId: 'uuid-1', slug: null }), 'uuid-1')
  assert.equal(teacherEditRef({ routeId: 'uuid-1', slug: 'perfil' }), 'uuid-1')
  assert.equal(teacherEditRef({ routeId: 'uuid-1', slug: 'inicio' }), 'uuid-1')
})

test('una lección sin ruta o sin parada cae al mapa', () => {
  assert.equal(buildAppPath('leccion', '', 'n1'), '/mi-camino')
  assert.equal(buildAppPath('leccion', 'r1', ''), '/mi-camino/r1')
})

test('/eventos y /eventos/:codigo abren los eventos de Rupi', () => {
  assert.deepEqual(parseAppPath('/eventos'), { view: 'eventos', routeId: '', nodeId: '', event: '' })
  assert.deepEqual(parseAppPath('/eventos/reto-de-los-incas'), { view: 'eventos', routeId: '', nodeId: '', event: 'reto-de-los-incas' })
  assert.equal(parseAppPath('/eventos/reto-de-los-incas/extra'), null)
  assert.equal(buildAppPath('eventos', 'reto-de-los-incas'), '/eventos/reto-de-los-incas')
  assert.equal(buildAppPath('eventos'), '/eventos')
})

test('reportes y vista de estudiante del docente tienen su propia URL', () => {
  assert.deepEqual(parseAppPath('/panel-docente/reportes'), { view: 'reportes-docente', routeId: '', nodeId: '', tab: '' })
  assert.deepEqual(parseAppPath('/panel-docente/reportes/calificaciones'), { view: 'reportes-docente', routeId: '', nodeId: '', tab: 'calificaciones' })
  assert.equal(parseAppPath('/panel-docente/reportes/otra-cosa'), null)
  assert.equal(parseAppPath('/panel-docente/reportes/tutor/extra'), null)
  assert.equal(buildAppPath('reportes-docente'), '/panel-docente/reportes')
  assert.equal(buildAppPath('reportes-docente', '', 'refuerzo'), '/panel-docente/reportes/refuerzo')
  // Con el roadmap elegido en el panel, la URL lo lleva: al recargar se reabre el reporte de ese roadmap.
  assert.equal(buildAppPath('reportes-docente', 'mi-roadmap', 'calificaciones'), '/panel-docente/mi-roadmap/reportes/calificaciones')
  assert.equal(buildAppPath('reportes-docente', 'mi-roadmap'), '/panel-docente/mi-roadmap/reportes')
  assert.deepEqual(parseAppPath('/panel-docente/mi-roadmap/reportes/tutor'), { view: 'reportes-docente', routeId: 'mi-roadmap', nodeId: '', tab: 'tutor' })
  assert.deepEqual(parseAppPath('/panel-docente/reportes/reportes'), { view: 'reportes-docente', routeId: 'reportes', nodeId: '', tab: '' })
  assert.equal(parseAppPath('/panel-docente/mi-roadmap/reportes/otra'), null)
  for (const tab of ['results', 'grades', 'support', 'tutor'] as const) {
    assert.equal(teacherReportTabFromSegment(parseAppPath(buildAppPath('reportes-docente', 'mi-roadmap', TEACHER_REPORT_TABS[tab]))?.tab), tab)
  }
  assert.equal(teacherReportTabFromSegment('desconocida'), 'results')

  assert.deepEqual(parseAppPath('/panel-docente/oracion-y-credo/ver-estudiante'), { view: 'vista-docente', routeId: 'oracion-y-credo', nodeId: '' })
  assert.deepEqual(parseAppPath('/panel-docente/oracion-y-credo/ver-estudiante/parada/n-1'), { view: 'vista-docente', routeId: 'oracion-y-credo', nodeId: 'n-1' })
  assert.equal(buildAppPath('vista-docente', 'oracion-y-credo'), '/panel-docente/oracion-y-credo/ver-estudiante')
  assert.equal(buildAppPath('vista-docente', 'oracion-y-credo', 'n-1'), '/panel-docente/oracion-y-credo/ver-estudiante/parada/n-1')
  // Un roadmap llamado «reportes» se sigue viendo como alumno: ver-estudiante manda sobre la pestaña.
  assert.equal(parseAppPath('/panel-docente/reportes/ver-estudiante')?.view, 'vista-docente')
  assert.equal(parseAppPath('/panel-docente/x/ver-estudiante/parada'), null)
  assert.equal(parseAppPath('/panel-docente/x'), null)
})
