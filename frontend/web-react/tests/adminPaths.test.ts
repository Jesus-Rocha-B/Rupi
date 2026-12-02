import test from 'node:test'
import assert from 'node:assert/strict'
import { buildAdminPath, parseAdminPath, type AdminSectionId } from '../src/routing/adminPaths.ts'

test('/admin y /admin/usuarios abren cuentas por defecto', () => {
  assert.deepEqual(parseAdminPath('/admin'), { section: 'cuentas', moderationTab: 'rules', accountUsername: null })
  assert.deepEqual(parseAdminPath('/admin/'), { section: 'cuentas', moderationTab: 'rules', accountUsername: null })
  assert.deepEqual(parseAdminPath('/admin/usuarios'), { section: 'cuentas', moderationTab: 'rules', accountUsername: null })
})

test('/admin/usuarios/cuentas/:usuario resuelve el nombre de usuario', () => {
  assert.deepEqual(parseAdminPath('/admin/usuarios/cuentas/estudiante.demo'), {
    section: 'cuentas',
    moderationTab: 'rules',
    accountUsername: 'estudiante.demo',
  })
  assert.equal(buildAdminPath('cuentas', { accountUsername: 'estudiante.demo' }), '/admin/usuarios/cuentas/estudiante.demo')
})

test('todas las secciones de usuarios, catalogo, moderacion y monitoreo hacen round-trip', () => {
  const sections: AdminSectionId[] = [
    'cuentas',
    'roles',
    'sesiones',
    'acceso',
    '2fa',
    'catalogo',
    'moderacion',
    'salud',
    'tablero',
    'sincronizacion',
    'respaldos',
  ]
  for (const section of sections) {
    const path = buildAdminPath(section)
    const parsed = parseAdminPath(path)
    assert.ok(parsed, `debe reconocer ${path}`)
    assert.equal(parsed.section, section)
  }
})

test('todas las pestañas de moderación se mapean en la URL', () => {
  const tabs = ['rules', 'tests', 'prompts', 'bullying', 'history', 'interactions'] as const
  for (const tab of tabs) {
    const path = buildAdminPath('moderacion', { moderationTab: tab })
    const parsed = parseAdminPath(path)
    assert.deepEqual(parsed, { section: 'moderacion', moderationTab: tab, accountUsername: null })
  }
  assert.equal(buildAdminPath('moderacion', { moderationTab: 'bullying' }), '/admin/moderacion/anti-acoso')
})

test('rutas inválidas o fuera de /admin devuelven null', () => {
  assert.equal(parseAdminPath('/inicio'), null)
  assert.equal(parseAdminPath('/admin/desconocido'), null)
  assert.equal(parseAdminPath('/admin/usuarios/roles/extra'), null)
})
