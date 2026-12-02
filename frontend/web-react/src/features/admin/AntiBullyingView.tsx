import { useCallback, useEffect, useState } from 'react'
import { AlertTriangle, CheckCircle2, Play, RefreshCw, ShieldAlert, Trash2 } from 'lucide-react'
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
import { AdminSelect } from './AdminSelect'
import './PromptSafetyView.css'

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
    <section className="admin-card prompt-safety" aria-labelledby="antibullying-title">
      <header className="admin-section-head prompt-safety-head">
        <div>
          <h1 id="antibullying-title">Filtro anti-acoso escolar</h1>
          <p className="admin-muted">Lista negra dinámica, detección ante evasiones ortográficas y alertas a tutoría escolar.</p>
        </div>
        <button type="button" className="admin-btn" disabled={busy} onClick={() => cargarTodo()}>
          <RefreshCw size={15} aria-hidden="true" /> Actualizar
        </button>
      </header>

      {error && <p role="alert" className="admin-feedback admin-feedback--error">{error}</p>}
      {feedback && <p role="status" className="admin-feedback">{feedback}</p>}

      <div className="prompt-safety-grid">
        <section className="prompt-safety-panel" aria-labelledby="blacklist-panel-title">
          <h2 id="blacklist-panel-title">Lista negra activa ({terminos.length})</h2>
          <p className="admin-muted">Expresiones detectadas incluso con símbolos, espacios o leetspeak.</p>

          {writable && (
            <form onSubmit={onAddTerm} className="admin-form" style={{ gap: 12 }}>
              <div>
                <label htmlFor="bullying-term-input">Nueva expresión o modismo</label>
                <input
                  id="bullying-term-input"
                  type="text"
                  value={termino}
                  onChange={e => setTermino(e.target.value)}
                  placeholder="Ej. eres un perdedor..."
                  minLength={3}
                  maxLength={120}
                  required
                />
              </div>
              <div className="bullying-form-grid">
                <AdminSelect
                  id="bullying-cat"
                  label="Categoría"
                  value={categoria}
                  onChange={val => setCategoria(val as BullyingTerm['categoria'])}
                  options={[
                    { value: 'INSULTO', label: 'Insulto' },
                    { value: 'EXCLUSION', label: 'Exclusión' },
                    { value: 'AMENAZA', label: 'Amenaza' },
                    { value: 'MODISMO', label: 'Modismo' },
                  ]}
                />
                <AdminSelect
                  id="bullying-sev"
                  label="Severidad"
                  value={severidad}
                  onChange={val => setSeveridad(val as BullyingTerm['severidad'])}
                  options={[
                    { value: 'ALTA', label: 'Severidad Alta' },
                    { value: 'MEDIA', label: 'Severidad Media' },
                  ]}
                />
              </div>
              <button type="submit" className="admin-btn admin-btn--leaf prompt-safety-run" style={{ marginTop: 2 }} disabled={busy}>
                Agregar a la lista
              </button>
            </form>
          )}

          <ul className="bullying-list bullying-list--fill">
            {terminos.map(item => (
              <li key={item.id} className="bullying-item">
                <strong className="bullying-term-text">{item.termino}</strong>
                <div className="bullying-item-right">
                  <span className="bullying-chip bullying-chip--cat">{item.categoria}</span>
                  <span className={`bullying-chip ${item.severidad === 'ALTA' ? 'bullying-chip--high' : 'bullying-chip--med'}`}>{item.severidad}</span>
                  {writable && (
                    <button type="button" className="admin-btn" disabled={busy} onClick={() => onDeleteTerm(item.id)} aria-label={`Retirar ${item.termino}`}>
                      <Trash2 size={15} aria-hidden="true" />
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        </section>

        <section className="prompt-safety-panel" aria-labelledby="verify-panel-title">
          <h2 id="verify-panel-title">Probar interceptor (anti-evasión)</h2>
          <p className="admin-muted">Escribe un mensaje con símbolos o leetspeak para probar la detección.</p>

          <form onSubmit={onVerify} className="admin-form" style={{ marginBottom: 14 }}>
            <div>
              <label htmlFor="bullying-test-msg">Mensaje de prueba</label>
              <textarea
                id="bullying-test-msg"
                rows={3}
                value={mensajePrueba}
                onChange={e => setMensajePrueba(e.target.value)}
                placeholder="Ej. 3r3s un p.e.r.d.e.d.0.r"
              />
            </div>
            <button type="submit" className="admin-btn admin-btn--leaf prompt-safety-run" style={{ marginTop: 2 }} disabled={busy || !mensajePrueba.trim()}>
              <Play size={16} aria-hidden="true" /> {busy ? 'Verificando…' : 'Verificar mensaje'}
            </button>
          </form>

          {resultado ? (
            <div className={`prompt-safety-decision ${resultado.bloqueado ? 'is-blocked' : 'is-allowed'}`} role="status">
              {resultado.bloqueado ? <ShieldAlert size={22} aria-hidden="true" /> : <CheckCircle2 size={22} aria-hidden="true" />}
              <div>
                <strong>{resultado.bloqueado ? 'Mensaje bloqueado por anti-acoso' : 'Mensaje permitido'}</strong>
                <p>
                  {resultado.bloqueado
                    ? `Detectados: ${resultado.detectados.map(d => d.termino).join(', ')} · Reincidencias: ${resultado.reincidencias}${resultado.alertaTutoria ? ' · Alerta enviada a tutoría' : ''}`
                    : 'Sin indicios de acoso escolar.'}
                </p>
              </div>
            </div>
          ) : (
            <p className="prompt-safety-empty">Verifica un mensaje para ver aquí el resultado.</p>
          )}

          <div className="prompt-safety-layers">
            <h3>Alertas a Tutoría Escolar ({alertas.length})</h3>
            {alertas.length === 0 ? (
              <p className="admin-muted">No hay alertas registradas aún.</p>
            ) : (
              <ul className="bullying-list bullying-list--fill">
                {alertas.map(alerta => (
                  <li key={alerta.id} className="bullying-item">
                    <div style={{ minWidth: 0 }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                        <AlertTriangle size={14} aria-hidden="true" />
                        <strong>{alerta.estado}</strong>
                        <span className="admin-muted">· {alerta.canal} · Reincidencias: {alerta.reincidencias}</span>
                      </div>
                      <p className="admin-muted" style={{ margin: '6px 0 0', wordBreak: 'break-word' }}>
                        &ldquo;{alerta.mensaje_bloqueado}&rdquo; ({alerta.terminos_detectados.map(t => t.termino).join(', ')})
                      </p>
                    </div>
                    {writable && alerta.estado === 'PENDIENTE' && (
                      <button type="button" className="admin-btn admin-btn--leaf" disabled={busy} onClick={() => onAttend(alerta.id)}>
                        Atender
                      </button>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      </div>
    </section>
  )
}
