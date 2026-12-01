import { useCallback, useEffect, useState } from 'react'
import { CheckCircle2, RotateCcw, ShieldCheck, XCircle } from 'lucide-react'
import { AdminApiError, fetchRecoveryDrills, formatDateTime, runRecoveryDrill,
  type BackupRecord, type RecoveryDrillReport } from '../../services/adminApi'
import { AdminSelect } from './AdminSelect'
import { SESSION_LOST } from './accountStatus'
import './RecoveryDrillPanel.css'

export function RecoveryDrillPanel({ backups, writable, onSessionLost }: {
  backups: BackupRecord[]; writable: boolean; onSessionLost: (message: string) => void
}) {
  const available = backups.filter(backup => backup.estado === 'VERIFICADO')
  const [selected, setSelected] = useState('')
  const [reports, setReports] = useState<RecoveryDrillReport[]>([])
  const [running, setRunning] = useState(false)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)
  const [loadedAt] = useState(() => Date.now())
  const choice = available.find(backup => backup.id === selected) || available[0]
  const backupId = choice?.id || ''

  const fail = useCallback((cause: unknown) => {
    if (cause instanceof AdminApiError && cause.status === 401) onSessionLost(cause.message || SESSION_LOST)
    else setError(cause instanceof Error ? cause.message : 'No se pudo cargar el simulacro.')
  }, [onSessionLost])

  useEffect(() => {
    const controller = new AbortController()
    fetchRecoveryDrills(controller.signal).then(data => {
      if (!controller.signal.aborted) setReports(data.simulacros)
    }).catch(cause => { if (!controller.signal.aborted) fail(cause) })
    return () => controller.abort()
  }, [reload, fail])

  async function run() {
    if (!backupId || running) return
    setRunning(true); setError('')
    try {
      const result = await runRecoveryDrill(backupId)
      setReports(current => [result, ...current.filter(item => item.id !== result.id)])
    } catch (cause) { fail(cause); setReload(value => value + 1) }
    finally { setRunning(false) }
  }

  return <section className="backups-section recovery-drill" aria-labelledby="recovery-drill-title">
    <header className="recovery-drill-head">
      <div><h2 id="recovery-drill-title"><ShieldCheck size={20} aria-hidden="true" /> Simulacro de recuperación</h2>
        <p>Restaura una copia en un MySQL temporal sin acceso a la red. Comprueba tablas y relaciones antes de generar el reporte.</p></div>
      {writable && <button type="button" className="admin-btn admin-btn--leaf" disabled={running || !backupId} onClick={run}>
        <RotateCcw size={16} aria-hidden="true" />{running ? 'Restaurando y verificando…' : 'Ejecutar simulacro'}
      </button>}
    </header>
    {writable && <div className="recovery-drill-controls">
      <label htmlFor="recovery-backup">Respaldo verificado</label>
      {available.length ? <AdminSelect id="recovery-backup" value={backupId} disabled={running}
        options={available.map(item => ({ value: item.id, label: `${formatDateTime(item.iniciadoEn)} · ${item.id.slice(0, 8)}` }))}
        onChange={setSelected} /> : <span>Aún no hay un respaldo verificado para restaurar.</span>}
    </div>}
    {choice && <p className="recovery-drill-age">Copia seleccionada: {formatDateTime(choice.iniciadoEn)}.
      {loadedAt - new Date(choice.iniciadoEn).getTime() > 24 * 60 * 60 * 1000 && <strong> Tiene más de 24 horas; el simulacro puede salir bien, pero perderías cambios posteriores a esa fecha.</strong>}</p>}
    {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}
    <div className="admin-table-wrap recovery-drill-table-wrap" role="region" aria-label="Reportes de simulacros" tabIndex={0}>
      <table className="admin-table recovery-drill-table"><thead><tr>
        <th scope="col">Fecha</th><th scope="col">Entorno</th><th scope="col">Respaldo</th><th scope="col">Resultado</th><th scope="col">Integridad</th><th scope="col">Duración</th>
      </tr></thead><tbody>{reports.length ? reports.map(report =>
        <tr key={report.id}>
          <td>{formatDateTime(report.inicioEn)}</td><td>{report.entorno || 'MySQL local aislado'}</td><td><code>{report.respaldoId.slice(0, 8)}…</code></td>
          <td><span className={`admin-chip ${report.estado === 'SUPERADO' ? 'admin-chip--ok' : 'admin-chip--danger'}`}>
            {report.estado === 'SUPERADO' ? <CheckCircle2 size={15} aria-hidden="true" /> : <XCircle size={15} aria-hidden="true" />}
            {report.estado === 'SUPERADO' ? 'Superado' : 'Fallido'}</span>{report.detalle && <small>{report.detalle}</small>}</td>
          <td>{report.checksumVerificado ? 'SHA-256 válido' : 'SHA-256 pendiente'} · {report.tablasComprobadas} tablas · {report.relacionesComprobadas} relaciones{report.comprobacionAplicacion && <small>{report.comprobacionAplicacion}</small>}</td>
          <td>{report.duracionSegundos == null ? '—' : `${report.duracionSegundos} s`}</td>
        </tr>) : <tr><td colSpan={6} className="recovery-drill-empty">Todavía no hay simulacros registrados.</td></tr>}</tbody></table>
    </div>
  </section>
}
