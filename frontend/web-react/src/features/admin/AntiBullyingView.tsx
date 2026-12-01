import { useCallback, useEffect, useState } from 'react'
import { AlertTriangle, CheckCircle2, Play, Plus, RefreshCw, ShieldAlert, Trash2 } from 'lucide-react'
import {
  AdminApiError,
  attendBullyingAlert,
  createBullyingTerm,
  deleteBullyingTerm,
  fetchBullyingAlerts,
  fetchBullyingTerms,
  verifyBullyingMessage,
  type Administrator,
  type BullyingAlert,
  type BullyingCheckResult,
  type BullyingTerm,
} from '../../services/adminApi'

export function AntiBullyingView({ admin, onSessionLost }: { admin: Administrator; onSessionLost: (message: string) => void }) {
  const [terminos, setTerminos] = useState<BullyingTerm[]>([])
  const [alertas, setAlertas] = useState<BullyingAlert[]>([])
  const [termino, setTermino] = useState('')
  const [categoria, setCategoria] = useState<BullyingTerm['categoria']>('INSULTO')
  const [severidad, setSeveridad] = useState<BullyingTerm['severidad']>('ALTA')
  const [mensajePrueba, setMensajePrueba] = useState('Ya c4ll4t3 t*o*n*t*o!!')
  const [resultado, setResultado] = useState<BullyingCheckResult | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')
  const writable = admin.permisos.includes('moderacion.gestionar')

  const fail = useCallback((e: unknown) => {
    if (e instanceof AdminApiError && e.status === 401) onSessionLost(e.message)
    else setError(e instanceof Error ? e.message : 'No se pudo completar la operación.')
  }, [onSessionLost])

  const cargarTodo = useCallback((signal?: AbortSignal) => {
    setError('')
    Promise.all([fetchBullyingTerms(signal), fetchBullyingAlerts(signal)])
      .then(([t, a]) => {
        if (signal?.aborted) return
        setTerminos(t.terminos)
        setAlertas(a.alertas)
      })
      .catch(e => {
        if (!signal?.aborted) fail(e)
      })
  }, [fail])

  useEffect(() => {
    const c = new AbortController()
    cargarTodo(c.signal)
    return () => c.abort()
  }, [cargarTodo])

  async function onAddTerm(e: React.FormEvent) {
    e.preventDefault()
    if (!termino.trim() || busy) return
    setBusy(true); setError(''); setFeedback('')
    try {
      const res = await createBullyingTerm(termino.trim(), categoria, severidad)
      setTerminos(res.terminos)
      setTermino('')
      setFeedback('Expresión agregada a la lista negra anti-acoso.')
    } catch (err) { fail(err) } finally { setBusy(false) }
  }

  async function onDeleteTerm(id: string) {
    if (busy) return
    setBusy(true); setError(''); setFeedback('')
    try {
      const res = await deleteBullyingTerm(id)
      setTerminos(res.terminos)
      setFeedback('Expresión retirada de la lista negra.')
    } catch (err) { fail(err) } finally { setBusy(false) }
  }

  async function onVerify(e: React.FormEvent) {
    e.preventDefault()
    if (!mensajePrueba.trim() || busy) return
    setBusy(true); setError(''); setFeedback('')
    try {
      const res = await verifyBullyingMessage(mensajePrueba, 'PRUEBA')
      setResultado(res)
      const alertsRes = await fetchBullyingAlerts()
      setAlertas(alertsRes.alertas)
    } catch (err) { fail(err) } finally { setBusy(false) }
  }

  async function onAttend(id: string) {
    if (busy) return
    setBusy(true); setError(''); setFeedback('')
    try {
      const res = await attendBullyingAlert(id)
      setAlertas(res.alertas)
      setFeedback('Alerta marcada como atendida por tutoría.')
    } catch (err) { fail(err) } finally { setBusy(false) }
  }

  return (
    <section className="language-admin admin-card" aria-labelledby="antibullying-title">
      <header className="admin-section-head language-heading">
        <div className="language-heading-copy">
          <h1 id="antibullying-title">Filtro anti-acoso escolar (HU-56)</h1>
          <p className="admin-muted">Lista negra dinámica, detección ante evasiones ortográficas y alertas a tutoría escolar.</p>
        </div>
        <button type="button" className="admin-btn" disabled={busy} onClick={() => cargarTodo()}>
          <RefreshCw size={15} /> Actualizar
        </button>
      </header>

      {error && <p role="alert" className="admin-feedback admin-feedback--error">{error}</p>}
      {feedback && <p role="status" className="admin-feedback">{feedback}</p>}

      {writable && (
        <form onSubmit={onAddTerm} className="admin-inline-form" style={{ display: 'flex', flexWrap: 'wrap', gap: '8px', marginBottom: '16px' }}>
          <input
            type="text"
            value={termino}
            onChange={e => setTermino(e.target.value)}
            placeholder="Nueva expresión o modismo ofensivo..."
            minLength={3}
            maxLength={120}
            required
            style={{ flex: '1 1 240px' }}
          />
          <select value={categoria} onChange={e => setCategoria(e.target.value as BullyingTerm['categoria'])}>
            <option value="INSULTO">Insulto</option>
            <option value="EXCLUSION">Exclusión</option>
            <option value="AMENAZA">Amenaza</option>
            <option value="MODISMO">Modismo</option>
          </select>
          <select value={severidad} onChange={e => setSeveridad(e.target.value as BullyingTerm['severidad'])}>
            <option value="ALTA">Severidad Alta</option>
            <option value="MEDIA">Severidad Media</option>
          </select>
          <button type="submit" className="admin-btn admin-btn--primary" disabled={busy}>
            <Plus size={15} /> Agregar
          </button>
        </form>
      )}

      <h2>Lista negra activa ({terminos.length})</h2>
      <div style={{ display: 'grid', gap: '8px', marginBottom: '20px' }}>
        {terminos.map(item => (
          <div key={item.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 12px', border: '1px solid var(--admin-border, #334155)', borderRadius: '8px' }}>
            <div>
              <strong>{item.termino}</strong>{' '}
              <span className="admin-muted">· {item.categoria} · {item.severidad}</span>
            </div>
            {writable && (
              <button type="button" className="admin-btn" disabled={busy} onClick={() => onDeleteTerm(item.id)} aria-label={`Retirar ${item.termino}`}>
                <Trash2 size={14} />
              </button>
            )}
          </div>
        ))}
      </div>

      <h2>Probar interceptor en tiempo real (anti-evasión)</h2>
      <form onSubmit={onVerify} style={{ display: 'flex', gap: '8px', marginBottom: '12px' }}>
        <input
          type="text"
          value={mensajePrueba}
          onChange={e => setMensajePrueba(e.target.value)}
          placeholder="Escribe un mensaje con símbolos o leetspeak (ej. 3r3s un p.e.r.d.e.d.0.r)..."
          style={{ flex: 1 }}
        />
        <button type="submit" className="admin-btn admin-btn--primary" disabled={busy}>
          <Play size={15} /> Verificar
        </button>
      </form>

      {resultado && (
        <div role="status" className={`admin-feedback ${resultado.bloqueado ? 'admin-feedback--error' : ''}`} style={{ marginBottom: '20px' }}>
          {resultado.bloqueado ? (
            <>
              <ShieldAlert size={16} /> <strong>Mensaje bloqueado</strong> — Detectados: {resultado.detectados.map(d => d.termino).join(', ')}.
              {' '}Reincidencias: {resultado.reincidencias}. {resultado.alertaTutoria ? '⚠️ Alerta enviada a Tutoría Escolar.' : ''}
            </>
          ) : (
            <><CheckCircle2 size={16} /> Mensaje permitido: sin indicios de acoso escolar.</>
          )}
        </div>
      )}

      <h2>Alertas enviadas a Tutoría Escolar ({alertas.length})</h2>
      {alertas.length === 0 ? (
        <p className="admin-muted">No hay alertas registradas aún.</p>
      ) : (
        <div style={{ display: 'grid', gap: '8px' }}>
          {alertas.map(alerta => (
            <div key={alerta.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '10px 12px', border: '1px solid var(--admin-border, #334155)', borderRadius: '8px' }}>
              <div>
                <div>
                  <AlertTriangle size={14} /> <strong>[{alerta.estado}]</strong> Canal: {alerta.canal} · Reincidencias: {alerta.reincidencias}
                </div>
                <div className="admin-muted">Mensaje: &quot;{alerta.mensaje_bloqueado}&quot; · Términos: {alerta.terminos_detectados.map(t => t.termino).join(', ')}</div>
              </div>
              {writable && alerta.estado === 'PENDIENTE' && (
                <button type="button" className="admin-btn" disabled={busy} onClick={() => onAttend(alerta.id)}>
                  Marcar atendida
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
