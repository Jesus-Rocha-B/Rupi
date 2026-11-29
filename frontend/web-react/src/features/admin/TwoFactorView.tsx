import { useCallback, useEffect, useMemo, useState, type CSSProperties } from 'react'
import { TriangleAlert, Plus, RefreshCw, RotateCcw, Search, ShieldCheck } from 'lucide-react'
import {
  AdminApiError,
  ROLE_LABELS,
  confirmMyTwoFactor,
  fetchTwoFactorOverview,
  formatDateTime,
  resetAccountTwoFactor,
  rotateMyTwoFactor,
  type Administrator,
  type TwoFactorOverview,
  type TwoFactorResetResult,
} from '../../services/adminApi'
import { TwoFactorSetupCard } from '../../components/TwoFactorSetupCard'
import { AdminSelect } from './AdminSelect'
import { SESSION_LOST } from './accountStatus'
import './TwoFactorView.css'

interface Props {
  admin: Administrator
  onSessionLost: (message: string) => void
}

export function TwoFactorView({ admin, onSessionLost }: Props) {
  const [overview, setOverview] = useState<TwoFactorOverview | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<'TODOS' | 'ACTIVO' | 'PENDIENTE'>('TODOS')
  const [resetPreview, setResetPreview] = useState<TwoFactorResetResult | null>(null)

  const load = useCallback((signal?: AbortSignal) => {
    fetchTwoFactorOverview(signal)
      .then(data => {
        setOverview(data)
        setError(null)
      })
      .catch(failure => {
        if (signal?.aborted) return
        if (failure instanceof AdminApiError && failure.status === 401) {
          onSessionLost(failure.message || SESSION_LOST)
        } else {
          setError(failure instanceof AdminApiError ? failure.message : 'No pudimos cargar el estado de doble factor.')
        }
      })
  }, [onSessionLost])

  useEffect(() => {
    const controller = new AbortController()
    load(controller.signal)
    return () => controller.abort()
  }, [load])

  const filteredAccounts = useMemo(() => {
    if (!overview) return []
    const needle = search.trim().toLowerCase()
    return overview.cuentas.filter(item => {
      if (statusFilter === 'ACTIVO' && !item.verificado) return false
      if (statusFilter === 'PENDIENTE' && item.verificado) return false
      if (!needle) return true
      return (
        item.usuario.toLowerCase().includes(needle)
        || item.nombre.toLowerCase().includes(needle)
        || item.roles.some(r => r.toLowerCase().includes(needle))
      )
    })
  }, [overview, search, statusFilter])

  const summary = useMemo(() => {
    const total = overview?.cuentas.length ?? 0
    const active = overview?.cuentas.filter(c => c.verificado).length ?? 0
    return { total, active, pending: total - active }
  }, [overview])

  async function handleRotateOwn() {
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      const updated = await rotateMyTwoFactor()
      setOverview(prev => (prev ? { ...prev, propio: updated } : prev))
      setNotice('Generamos una nueva clave secreta. Escanea el código QR y confirma con el código de 6 dígitos.')
    } catch (failure) {
      if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
      else setError(failure instanceof AdminApiError ? failure.message : 'No pudimos rotar tu clave 2FA.')
    } finally {
      setBusy(false)
    }
  }

  async function handleConfirmOwn(code: string) {
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      const updated = await confirmMyTwoFactor(code)
      setOverview(prev => (prev ? { ...prev, propio: updated } : prev))
      setNotice('Tu doble factor (2FA) quedó verificado y activo.')
      load()
    } catch (failure) {
      if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
      else setError(failure instanceof AdminApiError ? failure.message : 'Código temporal inválido o vencido.')
    } finally {
      setBusy(false)
    }
  }

  async function handleResetAccount(accountId: string) {
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      const result = await resetAccountTwoFactor(accountId)
      setResetPreview(result)
      setNotice(`Se reinició el doble factor de @${result.usuario}. Deberá escanear el nuevo QR en su próximo acceso.`)
      load()
    } catch (failure) {
      if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
      else setError(failure instanceof AdminApiError ? failure.message : 'No pudimos reiniciar el doble factor.')
    } finally {
      setBusy(false)
    }
  }

  const coverage = summary.total ? Math.round(100 * summary.active / summary.total) : 0
  return (
    <div className="tfa-grid">
      <section className="admin-card tfa-panel">
        <div className="admin-head">
          <div>
            <h1>Autenticación de doble factor (2FA)</h1>
            <p className="admin-muted">
              Obligatoria para las cuentas de administración, soporte y docentes.
            </p>
          </div>
          <button type="button" className="admin-btn admin-btn--quiet" onClick={() => load()} disabled={busy}>
            <RefreshCw size={16} aria-hidden="true" />
            Actualizar
          </button>
        </div>

        {notice && <p className="admin-feedback admin-feedback--ok" role="status">{notice}</p>}
        {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}

        {overview && (
          <div className="tfa-overview"><div className="tfa-own-box">
            <div className="tfa-own-status"><ShieldCheck className="tfa-shield" aria-hidden="true" />
              <div>
                <span className="tfa-eyebrow">Tu cuenta · @{admin.usuario}</span>
                <h2>
                  {overview.propio.verificado
                    ? 'Doble factor activado'
                    : 'Pendiente de escanear código QR'}
                </h2>
                <p className="admin-muted">
                  {overview.propio.activadoEn
                    ? `Activado el ${formatDateTime(overview.propio.activadoEn)}`
                    : 'Escanea el QR con tu aplicación autenticadora para vincular tu dispositivo.'}
                </p>
              </div>
              <button
                type="button"
                className="admin-btn admin-btn--sky"
                onClick={handleRotateOwn}
                disabled={busy}
              >
                <Plus size={16} aria-hidden="true" />
                {overview.propio.verificado ? 'Generar nuevo QR' : 'Rotar clave QR'}
              </button>
            </div>

          </div>
          {(overview.cuentas.length > 0 || overview.puedeGestionar) && ([
            ['TODOS', summary.total, 'Cuentas obligatorias', 'Ver todas'],
            ['ACTIVO', summary.active, 'Con 2FA activo', 'Filtrar activos'],
            ['PENDIENTE', summary.pending, 'Pendiente de QR', 'Filtrar pendientes'],
          ] as const).map(([filter, count, label, action]) => (
            <button key={filter} type="button" className="tfa-metric" data-filter={filter}
              aria-pressed={statusFilter === filter} onClick={() => setStatusFilter(filter)}>
              <strong>{count}</strong>
              {filter === 'ACTIVO' ? <span className="tfa-ring" style={{ backgroundImage: `conic-gradient(var(--metric-color) ${coverage}%, var(--adm-line) 0)` }}><b>{coverage} %</b></span>
                : filter === 'TODOS' ? <ShieldCheck/> : <TriangleAlert/>}
              <span>{label}</span><em>{action} →</em>
            </button>
          ))}
          </div>
        )}
        {overview && <>            {overview.propio.otpauthUri && overview.propio.secretoBase32 && (
              <div className="tfa-setup-wrap">
                <TwoFactorSetupCard
                  username={admin.usuario}
                  otpauthUri={overview.propio.otpauthUri}
                  secretBase32={overview.propio.secretoBase32}
                  busy={busy}
                  error={null}
                  submitLabel="Confirmar código QR"
                  onVerify={handleConfirmOwn}
                />
              </div>
            )}
</>}
        {resetPreview && (
          <div className="tfa-reset-preview" role="region" aria-label="Nuevo QR tras reinicio">
            <div className="tfa-reset-head">
              <div>
                <h3>QR reiniciado para @{resetPreview.usuario}</h3>
                <p className="admin-muted">
                  La persona también verá este mismo QR automáticamente la próxima vez que inicie sesión.
                </p>
              </div>
              <button type="button" className="admin-btn admin-btn--quiet" onClick={() => setResetPreview(null)}>
                Ocultar
              </button>
            </div>
            <div className="tfa-reset-body">
              <code>{resetPreview.otpauthUri}</code>
              <span>Clave manual: <strong>{resetPreview.secretoBase32}</strong></span>
            </div>
          </div>
        )}
      </section>

      {overview && (overview.cuentas.length > 0 || overview.puedeGestionar) && (
        <section className="admin-card tfa-panel">
          <div className="admin-filters">
            <label className="admin-search">
              <Search size={17} aria-hidden="true" />
              <input
                type="search"
                placeholder="Buscar usuario, nombre o rol…"
                value={search}
                onChange={event => setSearch(event.target.value)}
              />
            </label>
            <AdminSelect
              ariaLabel="Filtrar por estado de doble factor"
              value={statusFilter}
              options={[
                { value: 'TODOS', label: 'Todos los estados' },
                { value: 'ACTIVO', label: '2FA activo' },
                { value: 'PENDIENTE', label: 'Pendiente de QR' },
              ]}
              onChange={next => setStatusFilter(next as 'TODOS' | 'ACTIVO' | 'PENDIENTE')}
            />
          </div>

          {filteredAccounts.length === 0 ? (
            <p className="admin-empty-line" key={`${statusFilter}-empty`}>No hay cuentas obligatorias con ese filtro.</p>
          ) : (
            <div className="admin-table-wrap tfa-table-wrap" key={statusFilter}>
              <table className="admin-table tfa-table">
                <thead>
                  <tr>
                    <th>Nombre</th>
                    <th>Usuario</th>
                    <th>Roles</th>
                    <th>Pendiente QR</th>
                    {overview.puedeGestionar && <th className="tfa-col-actions">Acción</th>}
                  </tr>
                </thead>
                <tbody>
                  {filteredAccounts.map((row, idx) => {
                    const avatarIndex = Array.from(row.usuario).reduce((hash, c) => hash * 31 + c.charCodeAt(0) | 0, 0) >>> 0 & 3
                    return (
                      <tr key={row.id} style={{ '--row-i': idx } as CSSProperties}>
                        <td>
                          <div className="tfa-person-cell">
                            <img className="console-avatar" src={`/explorador-${avatarIndex}.png`} alt="" />
                            <div className="tfa-person-meta">
                              <strong>{row.nombre}</strong>
                              <small>{row.activadoEn ? `Activado: ${formatDateTime(row.activadoEn)}` : 'Pendiente de activación'}</small>
                            </div>
                          </div>
                        </td>
                        <td><span className="tfa-username">@{row.usuario}</span></td>
                        <td>
                          <div className="admin-chips">
                            {row.roles.map(code => (
                              <span key={code} className={`admin-chip admin-chip--role-${code.toLowerCase()}`}>
                                {ROLE_LABELS[code] ?? code}
                              </span>
                            ))}
                          </div>
                        </td>
                        <td>
                          <span className={`admin-chip ${row.verificado ? 'admin-chip--ok' : 'admin-chip--warn'}`}>
                            {row.verificado ? 'No' : 'Sí'}
                          </span>
                        </td>
                        {overview.puedeGestionar && (
                          <td className="tfa-col-actions">
                            <button
                              type="button"
                              className="admin-btn admin-btn--quiet admin-btn--compact"
                              disabled={busy}
                              onClick={() => handleResetAccount(row.id)}
                            >
                              <RotateCcw size={14} aria-hidden="true" />
                              Reiniciar QR
                            </button>
                          </td>
                        )}
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </div>
  )
}
