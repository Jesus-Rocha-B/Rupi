import { Fragment, useCallback, useEffect, useRef, useState } from 'react'
import { CheckCircle2, ChevronDown, Play, Plus, RefreshCw } from 'lucide-react'
import { AdminApiError, fetchLanguageRules, saveLanguageRules, evaluateLanguage, testLanguageRules, publishLanguageRules, type Administrator, type LanguageState, type LanguageDecision } from '../../services/adminApi'
import { AdminSelect } from './AdminSelect'
import './LanguageModeration.css'
import { InteractionHistoryView } from './InteractionHistoryView'
import { PromptSafetyView } from './PromptSafetyView'
import { AntiBullyingView } from './AntiBullyingView'

// SEMANA 11 · HU-53: el padre coordina el borrador de reglas, las pruebas y la publicación.
export type ModerationTab = 'rules' | 'tests' | 'prompts' | 'bullying' | 'history' | 'interactions'

export function LanguageModerationView({ admin, onSessionLost, tab, onTabChange }: { admin: Administrator; onSessionLost: (message: string) => void; tab: ModerationTab; onTabChange: (tab: ModerationTab) => void }) {
  const [data, setData] = useState<LanguageState | null>(null)
  const [terms, setTerms] = useState<Record<string, string>>({})
  const [alternatives, setAlternatives] = useState<Record<string, string>>({})
  const [text, setText] = useState('')
  const [example, setExample] = useState('')
  const [decision, setDecision] = useState<LanguageDecision | null>(null)
  const [results, setResults] = useState<{ caso: string; correcto: boolean }[]>([])
  const [publishedVersion, setPublishedVersion] = useState<number | null>(null)
  const [expandedRule, setExpandedRule] = useState<string | null>(null)
  const [draftMenuOpen, setDraftMenuOpen] = useState(false)
  const [newDraft, setNewDraft] = useState(false)
  const selectedNumber = useRef(1)
  const [dirty, setDirty] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [retry, setRetry] = useState(0)
  const writable = admin.permisos.includes('moderacion.gestionar')
  function accept(value: LanguageState) { selectedNumber.current = value.numero; setData(value); setTerms(Object.fromEntries(Object.entries(value.configuracion.extras).map(([k,v]) => [k,v.join('\n')]))); setAlternatives(value.configuracion.alternativas); setDirty(false); setNewDraft(false) }
  const fail = useCallback((e: unknown) => { if (e instanceof AdminApiError && e.status === 401) onSessionLost(e.message); else setError(e instanceof Error ? e.message : 'No se pudo completar la operación.') }, [onSessionLost])
  useEffect(() => {
    const c = new AbortController()
    fetchLanguageRules(selectedNumber.current, c.signal).then(value => { if (!c.signal.aborted) { accept(value); setText(value.casos[1]?.texto || ''); setExample(value.casos[1]?.nombre || '') } }).catch(e => { if (!c.signal.aborted) fail(e) })
    return () => c.abort()
  }, [retry, fail])
  function changed() { setDirty(true); setDecision(null); setResults([]); setPublishedVersion(null); setMessage('') }
  async function selectDraft(numero: number) {
    setDraftMenuOpen(false)
    if (!newDraft && data?.numero === numero) return
    if ((dirty || newDraft) && !window.confirm('Hay cambios sin guardar. ¿Quieres cambiar de versión?')) return
    setBusy(true); setError(''); setMessage('')
    try { accept(await fetchLanguageRules(numero)); setDecision(null); setResults([]); setPublishedVersion(null); setExpandedRule(null) }
    catch (e) { fail(e) }
    finally { setBusy(false) }
  }
  function createDraft() {
    setDraftMenuOpen(false)
    if ((dirty || newDraft) && !window.confirm('Hay cambios sin guardar. ¿Quieres crear otra versión?')) return
    setNewDraft(true); setDirty(true); setDecision(null); setResults([]); setPublishedVersion(null); setExpandedRule(null)
    setMessage('Nueva versión sin guardar. Aparecerá en la lista cuando pulses «Guardar versión».')
  }
  // HU-53: cada acción llama a la API correspondiente; guardar no equivale a publicar.
  // El servidor exige pruebas superadas y una revisión vigente antes de activar el borrador.
  async function act(action: 'save' | 'test' | 'publish' | 'evaluate') {
    if (!data || busy) return
    setBusy(true); setError(''); setMessage('')
    try {
      if (action === 'save') {
        accept(await saveLanguageRules(newDraft ? null : data.numero, data.revision, { extras: Object.fromEntries(Object.entries(terms).map(([k,v]) => [k, v.split('\n').map(t => t.trim()).filter(Boolean)])), alternativas: alternatives }))
        setResults([]); setDecision(null); setPublishedVersion(null); setMessage('Versión guardada. Ejecuta las pruebas antes de publicar.')
      } else if (action === 'test') {
        const value = await testLanguageRules(data.numero, data.revision); accept(value.estado); setResults(value.resultados)
      } else if (action === 'publish') {
        const published = await publishLanguageRules(data.numero, data.revision)
        accept(published); setPublishedVersion(published.versionPublicada)
      } else setDecision(await evaluateLanguage(data.numero, data.revision, text))
    } catch (e) { fail(e) } finally { setBusy(false) }
  }
  if (tab === 'interactions') return <InteractionHistoryView admin={admin} onSessionLost={onSessionLost} />
  if (tab === 'prompts') return <PromptSafetyView onSessionLost={onSessionLost} />
  if (tab === 'bullying') return <AntiBullyingView admin={admin} onSessionLost={onSessionLost} />

  const pageCopy = {
    rules: { title: 'Reglas de lenguaje', description: 'Configura las frases que Rupi debe bloquear en sus respuestas.' },
    tests: { title: 'Pruebas de respuestas', description: 'Evalúa ejemplos, comprueba la versión y publica las reglas.' },
    history: { title: 'Historial de cambios', description: 'Consulta las versiones publicadas y quién realizó cada cambio.' },
  }[tab]

  return <section className="language-admin admin-card" aria-labelledby="language-title">
    <header className="admin-section-head language-heading">
      <div className="language-heading-copy" key={tab}><h1 id="language-title">{pageCopy.title}</h1><p className="admin-muted">{pageCopy.description}</p></div>
      <div className="language-heading-actions">
        {data && <div className="language-draft-picker"><button type="button" className="admin-btn language-draft-trigger" disabled={busy} aria-expanded={draftMenuOpen} aria-controls="language-draft-options" onClick={() => setDraftMenuOpen(!draftMenuOpen)}>{newDraft ? 'Nueva versión' : `Versión ${data.numero}`}<ChevronDown size={16} aria-hidden="true" /></button>
          {draftMenuOpen && <div id="language-draft-options" className="language-draft-options" role="group" aria-label="Seleccionar versión">{data.borradores.map(draft => <button type="button" key={draft.numero} className={draft.numero === data.numero && !newDraft ? 'is-selected' : ''} onClick={() => selectDraft(draft.numero)}>Versión {draft.numero}</button>)}{writable && tab === 'rules' && <button type="button" className="language-draft-create" onClick={createDraft}><Plus size={16} />Crear versión</button>}</div>}
        </div>}
        <button className="admin-btn" disabled={busy} onClick={() => { if (!(dirty || newDraft) || window.confirm('Hay cambios sin guardar. ¿Quieres recargar?')) { setError(''); setData(null); setNewDraft(false); setRetry(n => n+1); setDecision(null); setResults([]); setPublishedVersion(null); setMessage('') } }}><RefreshCw size={15} />Recargar</button>
      </div>
    </header>
    {error && <p role="alert" className="admin-feedback admin-feedback--error">{error}</p>}
    {message && <p role="status" className="admin-feedback admin-feedback--info">{message}</p>}
    {!data && !error && <p role="status">Cargando reglas…</p>}
    {data && <>
      {tab === 'rules' && <div className="language-page language-page--rules">
        <section className="language-panel language-rules"><div className="language-panel-head"><h2>Protecciones de lenguaje</h2><p>Las cuatro reglas base están activas. Añade frases para ajustar el filtro.</p></div>
          <div className="admin-table-wrap language-table-wrap" role="region" aria-label="Reglas de lenguaje" tabIndex={0}>
            <table className="admin-table language-table">
              <thead><tr><th scope="col">Regla</th><th scope="col">Configuración</th><th scope="col">Acción</th><th scope="col">Estado</th></tr></thead>
              <tbody>{data.reglas.map(rule => {
                const count = terms[rule.codigo]?.split('\n').filter(Boolean).length || 0
                const expanded = expandedRule === rule.codigo
                return <Fragment key={rule.codigo}>
                  <tr className="language-table-row">
                    <td><div className="language-rule-name"><strong>{rule.nombre}</strong><small>{rule.descripcion}</small></div></td>
                    <td><button type="button" className="language-phrases-btn" aria-expanded={expanded} aria-controls={`language-editor-${rule.codigo}`} onClick={() => setExpandedRule(expanded ? null : rule.codigo)}><span>{writable ? 'Configurar' : 'Ver'} ({count} {count === 1 ? 'frase' : 'frases'})</span><ChevronDown size={16} aria-hidden="true" /></button></td>
                    <td><span className="language-action">Bloquear</span></td>
                    <td><span className="language-active"><CheckCircle2 size={17} aria-hidden="true" />Activa</span></td>
                  </tr>
                  {expanded && <tr className="language-editor-row" id={`language-editor-${rule.codigo}`}><td colSpan={4}>
                    <div className="language-rule-editor-grid">
                      <div className="language-rule-phrases">
                        <label htmlFor={`language-phrases-${rule.codigo}`}>Frases adicionales para {rule.nombre}</label>
                        <textarea id={`language-phrases-${rule.codigo}`} disabled={!writable || busy} rows={1} maxLength={1700} value={terms[rule.codigo] || ''} onChange={e => { setTerms({...terms,[rule.codigo]:e.target.value}); changed() }} />
                      </div>
                      <div className="language-rule-alternative">
                        <label htmlFor={`language-alternative-${rule.codigo}`}>Mensaje alternativo para {rule.nombre}</label>
                        <AdminSelect id={`language-alternative-${rule.codigo}`} ariaLabel={`Mensaje alternativo: ${rule.nombre}`} disabled={!writable || busy} value={alternatives[rule.codigo] || ''} options={data.alternativas.map(a => ({ value: a, label: a }))} onChange={nextAlt => { setAlternatives({...alternatives, [rule.codigo]:nextAlt}); changed() }} />
                      </div>
                      <small className="language-rule-hint">Una frase por línea. Hasta 20 frases de 3 a 80 caracteres; se bloquean coincidencias completas.</small>
                    </div>
                  </td></tr>}
                </Fragment>
              })}</tbody>
            </table>
          </div>
          {writable ? <div className="language-buttons"><button className="admin-btn language-save" disabled={busy || (!dirty && !newDraft)} onClick={() => act('save')}>Guardar versión</button></div> : <p>Tu rol permite consultar las reglas, pero no modificarlas.</p>}
        </section>
      </div>}

      {tab === 'tests' && <div className="language-page language-page--tests">
        {(dirty || newDraft) && <div className="language-draft-alert" role="status"><strong>Hay cambios sin guardar.</strong><span>Guarda la versión antes de probarla o publicarla.</span><button type="button" className="admin-btn" onClick={() => onTabChange('rules')}>Ir a reglas de lenguaje</button></div>}
        <div className="language-tests-grid"><section className="language-panel language-tests"><h2>Probar una respuesta</h2><p>Comprueba cómo respondería el filtro con un caso preparado o con tu propio texto.</p>
          <AdminSelect label="Caso de prueba" ariaLabel="Caso de prueba" disabled={busy} value={example} options={[{ value: '', label: 'Caso personalizado' }, ...data.casos.map(c => ({ value: c.nombre, label: c.nombre }))]} onChange={nextExample => { setExample(nextExample); setText(data.casos.find(c => c.nombre === nextExample)?.texto || ''); setDecision(null) }} />
          <label>Respuesta de ejemplo<textarea aria-label="Respuesta de ejemplo" rows={4} maxLength={3000} value={text} disabled={busy} onChange={e => { setText(e.target.value); setExample(''); setDecision(null) }} /></label>
          <button className="admin-btn language-evaluate" disabled={busy || dirty || newDraft || !text.trim()} onClick={() => act('evaluate')}><Play size={15} />Evaluar ejemplo</button>
        </section>
        <aside className="language-panel language-review"><h2>Validación y publicación</h2>
          <div className="language-review-section" aria-live="polite">
            <h3>Resultado del ejemplo</h3>
            {decision ? <div className={`language-decision ${decision.permitida ? 'is-allowed' : 'is-blocked'}`}>
              <div className="language-decision-title"><span className="language-decision-symbol" aria-hidden="true">{decision.permitida ? '✓' : '!'}</span><strong>{decision.permitida ? 'Sin coincidencias de bloqueo' : 'Respuesta bloqueada'}</strong></div>
              {decision.reglas.length > 0 && <div className="language-decision-detail">{decision.reglas.map(r => <p key={r}><strong>Incumple:</strong> {r}</p>)}</div>}
              {decision.alternativa && <div className="language-decision-detail"><strong>Alternativa segura</strong><p>{decision.alternativa}</p></div>}
              <p className="language-decision-warning">{decision.aviso}</p>
            </div> : <p className="language-review-empty">Evalúa un ejemplo para ver aquí el resultado.</p>}
          </div>
          {results.length > 0 && <div className="language-review-section" aria-live="polite">
            <h3>Resultados de las pruebas</h3>
            <p className="language-test-summary">{results.filter(r => r.correcto).length} de {results.length} casos correctos</p><ul className="language-results">{results.map(r => <li key={r.caso}><span aria-hidden="true">{r.correcto ? '✓' : '✕'}</span><span>{r.caso}</span><strong>{r.correcto ? 'Correcto' : 'Revisar'}</strong></li>)}</ul>
          </div>}
          <div className="language-review-section language-review-publication" aria-live="polite">
            <h3>Publicación</h3>
            {publishedVersion !== null ? <p className="language-published">Versión publicada {publishedVersion}. Las reglas ya se aplican a las nuevas respuestas de IA.</p> : <p className="language-review-empty">{data.probada && !dirty && !newDraft ? 'La versión está lista para publicarse.' : 'Publica la versión cuando supere todas las pruebas.'}</p>}
            {writable ? <div className="language-buttons"><button className="admin-btn" disabled={busy || dirty || newDraft} onClick={() => act('test')}>Ejecutar pruebas</button><button className="admin-btn language-publish" disabled={busy || dirty || newDraft || !data.probada} onClick={() => act('publish')}>Publicar reglas</button></div> : <p>Tu rol permite evaluar ejemplos. No permite probar ni publicar reglas.</p>}
          </div>
        </aside></div>
      </div>}

      {tab === 'history' && <div className="language-page language-page--history">
        <div className="admin-table-wrap language-history-wrap" role="region" aria-label="Historial de publicaciones" tabIndex={0}>
          <table className="admin-table language-history-table">
            <thead><tr><th scope="col">Versión</th><th scope="col">Responsable</th><th scope="col">Fecha de publicación</th></tr></thead>
            <tbody>{data.historial.length ? data.historial.map(h => <tr key={h.version}>
              <td><strong>Versión {h.version}</strong></td>
              <td>{h.autor}</td>
              <td><time dateTime={h.fecha}>{new Intl.DateTimeFormat('es-PE',{dateStyle:'medium',timeStyle:'short',timeZone:'America/Lima'}).format(new Date(h.fecha))}</time></td>
            </tr>) : <tr><td colSpan={3}>Todavía no se publicaron configuraciones. La protección base permanece activa.</td></tr>}</tbody>
          </table>
        </div>
      </div>}

      {tab === 'tests' && <p className="language-footer">Cada publicación registra versión, autor y fecha en la base compartida. Las reglas no activan un proveedor de IA.</p>}
    </>}
  </section>
}
