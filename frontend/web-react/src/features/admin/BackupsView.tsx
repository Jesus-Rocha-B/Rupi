import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  Bell,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock,
  Copy,
  Database,
  HardDrive,
  Archive,
  RefreshCw,
  Save,
  ShieldAlert,
  Terminal,
  XCircle,
} from 'lucide-react'
import {
  AdminApiError,
  fetchBackups,
  formatDateTime,
  runBackupNow,
  saveBackupPolicy,
  testBackupAlert,
  type Administrator,
  type BackupFrequency,
  type BackupPolicy,
  type BackupRecord,
  type BackupsState,
  type BackupStorageType,
} from '../../services/adminApi'
import { AdminSelect } from './AdminSelect'
import { SESSION_LOST } from './accountStatus'
import './BackupsView.css'
import { RecoveryDrillPanel } from './RecoveryDrillPanel'

interface Props {
  admin: Administrator
  onSessionLost: (message: string) => void
}

interface Draft {
  habilitado: boolean
  horaProgramada: string
  frecuencia: BackupFrequency
  diaSemana: string
  retencionDias: string
  almacenamientoExternoTipo: BackupStorageType
  almacenamientoExternoRuta: string
  cifradoActivo: boolean
  alertarSiFalla: boolean
  emailAlerta: string
}

const WEEKDAYS = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo']

const STORAGE_LABELS: Record<BackupStorageType, string> = {
  CARPETA_SEGURA: 'Carpeta externa segura (fuera de MySQL)',
  S3_COMPATIBLE: 'Almacenamiento S3 compatible (HTTPS)',
  SFTP_REMOTO: 'Servidor SFTP remoto',
}

const STATUS_LABELS: Record<BackupRecord['estado'], string> = {
  VERIFICADO: 'Verificado (SHA-256)',
  CORRECTO: 'Completado',
  FALLIDO: 'Fallido',
  EN_CURSO: 'En curso',
}

function toDraft(policy: BackupPolicy): Draft {
  return {
    habilitado: policy.habilitado,
    horaProgramada: policy.horaProgramada,
    frecuencia: policy.frecuencia,
    diaSemana: String(policy.diaSemana ?? 6),
    retencionDias: String(policy.retencionDias),
    almacenamientoExternoTipo: policy.almacenamientoExternoTipo,
    almacenamientoExternoRuta: policy.almacenamientoExternoRuta,
    cifradoActivo: policy.cifradoActivo,
    alertarSiFalla: policy.alertarSiFalla,
    emailAlerta: policy.emailAlerta || '',
  }
}

function formatBytes(bytes: number | null): string {
  if (bytes == null || bytes < 0) return '—'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

/** HU-57: Programación de respaldos automáticos nocturnos, almacenamiento externo y alertas por fallo. */
export function BackupsView({ admin, onSessionLost }: Props) {
  const [data, setData] = useState<BackupsState | null>(null)
  const [draft, setDraft] = useState<Draft | null>(null)
  const [reload, setReload] = useState(0)
  const [busy, setBusy] = useState(false)
  const [runningNow, setRunningNow] = useState(false)
  const [testingAlert, setTestingAlert] = useState(false)
  const [copiedKey, setCopiedKey] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [message, setMessage] = useState<string | null>(null)

  const writable = admin.permisos.includes('respaldos.gestionar')

  const fail = useCallback((failure: unknown, fallback: string) => {
    if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
    else setError(failure instanceof AdminApiError ? failure.message : fallback)
  }, [onSessionLost])

  useEffect(() => {
    const controller = new AbortController()
    fetchBackups(controller.signal)
      .then(value => {
        setData(value)
        setDraft(toDraft(value.politica))
        setError(null)
      })
      .catch(failure => {
        if (!controller.signal.aborted) fail(failure, 'No pudimos cargar la programación de respaldos.')
      })
    return () => controller.abort()
  }, [reload, fail])

  const saved = data ? toDraft(data.politica) : null
  const dirty = !!draft && !!saved && (Object.keys(saved) as (keyof Draft)[]).some(key => saved[key] !== draft[key])

  function validate(current: Draft): string | null {
    const match = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(current.horaProgramada.trim())
    if (!match) return 'Escribe la hora en formato HH:MM (por ejemplo, 02:30).'
    const hour = Number(match[1])
    if (hour < 0 || hour > 5) {
      return 'Elige una hora de madrugada entre 00:00 y 05:59 para no afectar el tráfico escolar.'
    }
    const ret = Number(current.retencionDias.trim())
    const minRet = data?.limites.retencionDias.min ?? 7
    const maxRet = data?.limites.retencionDias.max ?? 365
    if (!Number.isInteger(ret) || ret < minRet || ret > maxRet) {
      return `Los días de retención deben estar entre ${minRet} y ${maxRet}.`
    }
    const ruta = current.almacenamientoExternoRuta.trim()
    if (!ruta) return 'Indica la ruta o URI del almacenamiento externo seguro.'
    if (ruta.includes('..') || ruta.toLowerCase().includes('mysql-data')) {
      return 'El almacenamiento externo debe quedar fuera del directorio de datos de MySQL.'
    }
    if (current.emailAlerta.trim() && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(current.emailAlerta.trim())) {
      return 'El correo para alertas nocturnas no tiene un formato válido.'
    }
    return null
  }

  const formProblem = draft ? validate(draft) : null

  async function handleSave(event: FormEvent) {
    event.preventDefault()
    if (!draft || formProblem || busy) return
    setBusy(true)
    setError(null)
    setMessage(null)
    try {
      const updated = await saveBackupPolicy({
        habilitado: draft.habilitado,
        horaProgramada: draft.horaProgramada.trim(),
        frecuencia: draft.frecuencia,
        diaSemana: draft.frecuencia === 'SEMANAL' ? Number(draft.diaSemana) : null,
        retencionDias: Number(draft.retencionDias),
        almacenamientoExternoTipo: draft.almacenamientoExternoTipo,
        almacenamientoExternoRuta: draft.almacenamientoExternoRuta.trim(),
        cifradoActivo: draft.cifradoActivo,
        alertarSiFalla: draft.alertarSiFalla,
        emailAlerta: draft.emailAlerta.trim(),
      })
      setData(updated)
      setDraft(toDraft(updated.politica))
      setMessage('Programación de respaldos guardada correctamente en Django.')
    } catch (failure) {
      fail(failure, 'No pudimos guardar la programación de respaldos.')
    } finally {
      setBusy(false)
    }
  }

  async function handleRunNow() {
    if (runningNow || busy) return
    setRunningNow(true)
    setError(null)
    setMessage(null)
    try {
      const result = await runBackupNow()
      setMessage(`Respaldo completado y verificado en almacenamiento externo: ${result.ubicacionReferencia}`)
      setReload(v => v + 1)
    } catch (failure) {
      fail(failure, 'El respaldo manual falló y disparó la alerta de notificación.')
      setReload(v => v + 1)
    } finally {
      setRunningNow(false)
    }
  }

  async function handleTestAlert() {
    if (testingAlert || busy) return
    setTestingAlert(true)
    setError(null)
    setMessage(null)
    try {
      const res = await testBackupAlert()
      const emailPart = res.emailEnviado
        ? `Correo enviado a ${res.destinatarioEmail}`
        : `Correo no entregado (${res.errorEmail || 'revisar SMTP'})`
      setMessage(`Prueba de alerta nocturna ejecutada: ${emailPart}.`)
    } catch (failure) {
      fail(failure, 'No pudimos probar la alerta de fallo de respaldo.')
    } finally {
      setTestingAlert(false)
    }
  }

  async function copyCommand(key: string, text: string) {
    try {
      await navigator.clipboard.writeText(text)
      setCopiedKey(key)
      setTimeout(() => setCopiedKey(current => (current === key ? null : current)), 2000)
    } catch {
      setError('El navegador bloqueó la copia. Abre «Ver comando» para copiarlo manualmente.')
    }
  }

  return (
    <section className="admin-card backups-view" aria-labelledby="backups-title">
      <div className="admin-section-head">
        <div>
          <h1 id="backups-title">Respaldos automáticos</h1>
        </div>
        <div className="admin-actions">
          <button
            type="button"
            className="admin-btn admin-btn--quiet"
            disabled={busy || runningNow}
            onClick={() => {
              if (!dirty || window.confirm('Hay cambios sin guardar. ¿Quieres recargar?')) {
                setMessage(null)
                setReload(v => v + 1)
              }
            }}
          >
            <RefreshCw size={18} aria-hidden="true" />
            Actualizar
          </button>
          {writable && (
            <button
              type="button"
              className="admin-btn admin-btn--sky"
              disabled={busy || runningNow}
              onClick={handleRunNow}
            >
              <Database size={18} aria-hidden="true" />
              {runningNow ? 'Respaldando…' : 'Respaldar ahora'}
            </button>
          )}
        </div>
      </div>

      {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}
      {message && <p className="admin-feedback admin-feedback--ok" role="status">{message}</p>}
      {!data && !error && <p className="admin-loading">Cargando programación de respaldos…</p>}

      {data && draft && <>
        <div className="backups-strip">
          <Clock size={38} aria-hidden="true" />
          <div>Próximo respaldo<strong>{data.politica.habilitado ? formatDateTime(data.politica.proximoRespaldoEn ?? null) : 'Pausado'}</strong></div>
          <span className="backups-status" data-active={data.politica.habilitado}>Programación {data.politica.habilitado ? 'activa' : 'pausada'}</span>
          <small>Hora de Perú · America/Lima</small>
        </div>
        <div className="backups-layout">
        <form className="backups-form" onSubmit={handleSave} noValidate>
          <header><h2>Programación</h2>
            <input type="checkbox" role="switch" aria-label="Activar programación de respaldos" className="backups-toggle"
              checked={draft.habilitado} disabled={!writable || busy}
              onChange={e => { setDraft({ ...draft, habilitado: e.target.checked }); setMessage(null) }} />
          </header>
          <p className="admin-muted">
            Ventana permitida: de <strong>00:00</strong> a <strong>05:59</strong> (hora de Perú, America/Lima) para no
            competir con clases ni sincronizaciones en colegios.
          </p>
          <div className="backups-fields">
              <label className="admin-field">
                <span>Hora (00:00–05:59)</span>
                <input
                  type="time"
                  min="00:00"
                  max="05:59"
                  value={draft.horaProgramada}
                  disabled={!writable || busy}
                  onChange={e => { setDraft({ ...draft, horaProgramada: e.target.value }); setMessage(null) }}
                />
              </label>
              <AdminSelect
                label="Frecuencia"
                value={draft.frecuencia}
                disabled={!writable || busy}
                options={[
                  { value: 'DIARIO', label: 'Diario (cada madrugada)' },
                  { value: 'SEMANAL', label: 'Semanal' },
                ]}
                onChange={next => { setDraft({ ...draft, frecuencia: next as BackupFrequency }); setMessage(null) }}
              />
              {draft.frecuencia === 'SEMANAL' && (
                <AdminSelect
                  label="Día de la semana"
                  value={draft.diaSemana}
                  disabled={!writable || busy}
                  options={WEEKDAYS.map((day, idx) => ({ value: String(idx), label: day }))}
                  onChange={next => { setDraft({ ...draft, diaSemana: next }); setMessage(null) }}
                />
              )}
              <label className="admin-field">
                <span>Retención (días)</span>
                <div className="backups-retention-ctrl">
                  <span className={`access-stepper${!writable || busy ? ' is-disabled' : ''}`}>
                    <input
                      type="number"
                      inputMode="numeric"
                      min={data.limites.retencionDias.min}
                      max={data.limites.retencionDias.max}
                      value={draft.retencionDias}
                      disabled={!writable || busy}
                      onChange={e => { setDraft({ ...draft, retencionDias: e.target.value }); setMessage(null) }}
                    />
                    <span className="access-stepper-btns">
                      <button
                        type="button"
                        className="access-stepper-btn"
                        aria-label="Aumentar días de retención"
                        disabled={!writable || busy || Number(draft.retencionDias) >= data.limites.retencionDias.max}
                        onClick={() => {
                          const next = Math.min(data.limites.retencionDias.max, (Number(draft.retencionDias) || data.limites.retencionDias.min) + 1)
                          setDraft({ ...draft, retencionDias: String(next) }); setMessage(null)
                        }}
                      >
                        <ChevronUp size={14} aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        className="access-stepper-btn"
                        aria-label="Disminuir días de retención"
                        disabled={!writable || busy || Number(draft.retencionDias) <= data.limites.retencionDias.min}
                        onClick={() => {
                          const next = Math.max(data.limites.retencionDias.min, (Number(draft.retencionDias) || data.limites.retencionDias.min) - 1)
                          setDraft({ ...draft, retencionDias: String(next) }); setMessage(null)
                        }}
                      >
                        <ChevronDown size={14} aria-hidden="true" />
                      </button>
                    </span>
                  </span>
                  <small>Entre {data.limites.retencionDias.min} y {data.limites.retencionDias.max} días.</small>
                </div>
              </label>
          </div>
          <details>
            <summary><HardDrive size={17} aria-hidden="true" /><span>Almacenamiento externo y seguridad</span><ChevronDown size={16} className="backups-chevron" aria-hidden="true" /></summary>
            <p className="admin-muted">
              Las copias comprimidas y verificadas con SHA-256 se envían fuera de la base de datos para resistir fallas de disco.
            </p>
            <div className="backups-grid">
              <AdminSelect
                label="Destino externo"
                value={draft.almacenamientoExternoTipo}
                disabled={!writable || busy}
                options={(Object.keys(STORAGE_LABELS) as BackupStorageType[]).map(key => ({
                  value: key,
                  label: STORAGE_LABELS[key],
                }))}
                onChange={next => {
                  setDraft({ ...draft, almacenamientoExternoTipo: next as BackupStorageType })
                  setMessage(null)
                }}
              />
              <label className="admin-field">
                <span>Ruta o URI de destino</span>
                <input
                  type="text"
                  value={draft.almacenamientoExternoRuta}
                  disabled={!writable || busy}
                  placeholder="backups-externos/rupi"
                  onChange={e => { setDraft({ ...draft, almacenamientoExternoRuta: e.target.value }); setMessage(null) }}
                />
                <small>
                  Carpeta externa montada, URI <code>s3://bucket/prefijo</code> o <code>usuario@host:/ruta</code>.
                </small>
              </label>
            </div>
            <label className="backups-switch">
              <input
                type="checkbox"
                checked={draft.cifradoActivo}
                disabled={!writable || busy}
                onChange={e => { setDraft({ ...draft, cifradoActivo: e.target.checked }); setMessage(null) }}
              />
              <span>
                Cifrar copias con AES-256 cuando el servidor tenga <code>RUPI_BACKUP_ENCRYPTION_KEY</code>
              </span>
            </label>
          </details>
          <details open>
            <summary><Bell size={17} aria-hidden="true" /><span>Correo de alertas</span><ChevronDown size={16} className="backups-chevron" aria-hidden="true" /></summary>
            <label className="backups-switch">
              <input
                type="checkbox"
                checked={draft.alertarSiFalla}
                disabled={!writable || busy}
                onChange={e => { setDraft({ ...draft, alertarSiFalla: e.target.checked }); setMessage(null) }}
              />
              <span>Avisar si falla el respaldo</span>
            </label>
            <div className="backups-grid">
              <label className="admin-field">
                <span>Correo de destino</span>
                <input
                  type="email"
                  value={draft.emailAlerta}
                  disabled={!writable || busy || !draft.alertarSiFalla}
                  placeholder={data.canalesAlerta.emailResponsable}
                  onChange={e => { setDraft({ ...draft, emailAlerta: e.target.value }); setMessage(null) }}
                />
                <small>Si queda vacío, usa el correo institucional ({data.canalesAlerta.emailResponsable}).</small>
              </label>
            </div>
          </details>

          {formProblem && <p className="admin-feedback admin-feedback--error" role="alert">{formProblem}</p>}

          <div className="backups-footer">
            <small className="admin-muted">
              {data.politica.actualizadoEn ? `Último ajuste: ${formatDateTime(data.politica.actualizadoEn)}` : 'Configuración inicial.'}
            </small>
            {writable ? (
              <div className="admin-actions">
                <button
                  type="button"
                  className="admin-btn admin-btn--quiet"
                  disabled={busy || testingAlert}
                  onClick={handleTestAlert}
                >
                  <ShieldAlert size={18} aria-hidden="true" />
                  {testingAlert ? 'Probando alerta…' : 'Probar alerta de fallo'}
                </button>
                <button
                  type="submit"
                  className="admin-btn admin-btn--leaf"
                  disabled={busy || !dirty || !!formProblem}
                >
                  <Save size={18} aria-hidden="true" />
                  {busy ? 'Guardando…' : 'Guardar programación'}
                </button>
              </div>
            ) : (
              <p className="admin-muted">Tu rol puede consultar los respaldos, pero solo Administración los configura.</p>
            )}
          </div>
        </form>

        <div className="backups-side">
        <section className="backups-section" aria-labelledby="backups-server-title">
          <h2 id="backups-server-title"><Terminal size={18} aria-hidden="true" /> Tarea del servidor</h2>
          <div className="backups-tasks-grid">
            <article className="backups-terminal">
              <header className="backups-terminal-bar">
                <span className="backups-terminal-dots" aria-hidden="true">
                  <i /><i /><i />
                </span>
                <span className="backups-terminal-title">PowerShell</span>
                <button
                  type="button"
                  className="admin-btn admin-btn--quiet backups-copy-btn"
                  onClick={() => copyCommand('win', data.tareaServidor.windowsInstalador)}
                >
                  <Copy size={14} aria-hidden="true" />
                  {copiedKey === 'win' ? 'Copiado' : 'Copiar'}
                </button>
              </header>
              <pre className="backups-code"><code>{renderCommandTokens(data.tareaServidor.windowsInstalador)}</code></pre>
            </article>
            <article className="backups-terminal">
              <header className="backups-terminal-bar">
                <span className="backups-terminal-dots" aria-hidden="true">
                  <i /><i /><i />
                </span>
                <span className="backups-terminal-title">Linux Bash</span>
                <button
                  type="button"
                  className="admin-btn admin-btn--quiet backups-copy-btn"
                  onClick={() => copyCommand('cron', data.tareaServidor.cronLinea)}
                >
                  <Copy size={14} aria-hidden="true" />
                  {copiedKey === 'cron' ? 'Copiado' : 'Copiar'}
                </button>
              </header>
              <pre className="backups-code"><code>{renderCommandTokens(data.tareaServidor.cronLinea)}</code></pre>
            </article>
          </div>
        </section>

        <section className="backups-section" aria-labelledby="backups-history-title">
          <div className="backups-history-head">
            <h2 id="backups-history-title"><Database size={18} aria-hidden="true" /> Historial de respaldos</h2>
            {data.estadisticas.total30d > 0 && (
              <span className="backups-history-stat">
                Éxito 30d: <strong>{data.estadisticas.tasaExitoPercent}%</strong> ({data.estadisticas.exitosos30d}/{data.estadisticas.total30d})
              </span>
            )}
          </div>
          {data.historial.length === 0 ? (
            <p className="backups-empty"><Archive size={44} aria-hidden="true" />Aún no hay copias registradas.</p>
          ) : (
            <ul className="backups-history-list">
              {data.historial.map(item => {
                const ok = item.estado === 'VERIFICADO' || item.estado === 'CORRECTO'
                return (
                  <li key={item.id} className={`backups-history-row ${item.estado === 'FALLIDO' ? 'is-failed' : ''}`}>
                    <div className="backups-history-top">
                      <div>
                        <strong>{item.origen === 'PROGRAMADO' ? 'Respaldo nocturno' : 'Respaldo manual'}</strong>
                        <small>{formatDateTime(item.iniciadoEn)}</small>
                      </div>
                      <div className="backups-badges">
                        <span className={`admin-chip ${ok ? 'admin-chip--ok' : item.estado === 'FALLIDO' ? 'admin-chip--danger' : 'admin-chip--warn'}`}>
                          {ok ? <CheckCircle2 size={14} aria-hidden="true" /> : <XCircle size={14} aria-hidden="true" />}
                          {STATUS_LABELS[item.estado]}
                        </span>
                        {item.alertaEnviada && <span className="admin-chip admin-chip--warn">Alerta enviada</span>}
                      </div>
                    </div>
                    <dl className="backups-meta-grid">
                      <div>
                        <dt>Destino</dt>
                        <dd><code title={item.ubicacionReferencia || item.almacenamientoExterno || ''}>{item.ubicacionReferencia || item.almacenamientoExterno || 'Pendiente'}</code></dd>
                      </div>
                      <div>
                        <dt>Tamaño</dt>
                        <dd>{formatBytes(item.tamanoBytes)}{item.duracionSegundos != null ? ` · ${item.duracionSegundos} s` : ''}</dd>
                      </div>
                      {item.checksumSha256 && (
                        <div>
                          <dt>SHA-256</dt>
                          <dd><code>{item.checksumSha256.slice(0, 16)}…</code></dd>
                        </div>
                      )}
                      {item.detalleError && (
                        <div className="is-error">
                          <dt>Error</dt>
                          <dd>{item.detalleError}</dd>
                        </div>
                      )}
                    </dl>
                  </li>
                )
              })}
            </ul>
          )}
        </section>
        </div>
        </div>
        <RecoveryDrillPanel backups={data.historial} writable={writable} onSessionLost={onSessionLost} />
      </>}
    </section>
  )
}

function renderCommandTokens(command: string) {
  const parts = command.split(/(\s+|"[^"]*"|'[^']*')/g)
  let seenCmd = false
  return parts.map((part, idx) => {
    if (!part) return null
    if (/^\s+$/.test(part)) return part
    let cls = 'tok-plain'
    if (/^["']/.test(part) || /[\\/]/.test(part)) cls = 'tok-str'
    else if (/^-{1,2}[A-Za-z0-9_-]+$/.test(part)) cls = 'tok-flag'
    else if (/^\d+$/.test(part) || /^\*$/.test(part)) cls = 'tok-num'
    else if (!seenCmd) {
      cls = 'tok-cmd'
      seenCmd = true
    }
    return <span key={idx} className={cls}>{part}</span>
  })
}
