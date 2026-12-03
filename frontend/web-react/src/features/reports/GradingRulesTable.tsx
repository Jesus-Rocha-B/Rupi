import { useEffect, useState } from 'react'
import { CheckCircle2, ChevronDown } from 'lucide-react'
import {
  ATTEMPT_LABELS, DEFAULT_GRADING_RULES, WEIGHT_LABELS, alertText, fetchGradingRules, resetGradingRules, saveGradingRules, scaleText,
  type GradingAttempt, type GradingRules, type GradingRulesInput, type GradingWeight,
} from '../../services/gradingRulesApi'

type RuleKey = 'scale' | 'attempt' | 'alert' | 'weight'
type Draft = { ad: string; a: string; b: string; attempt: GradingAttempt; alertPercent: string; alertMinimum: string; weight: GradingWeight }
const FIELDS: Record<RuleKey, (keyof Draft)[]> = { scale: ['ad', 'a', 'b'], attempt: ['attempt'], alert: ['alertPercent', 'alertMinimum'], weight: ['weight'] }
const RULES: { key: RuleKey; title: string; hint: string }[] = [
  { key: 'scale', title: 'Escala de letras', hint: 'Convierte la nota sobre 20 en AD, A, B o C' },
  { key: 'attempt', title: 'Intento que cuenta', hint: 'Qué intento de cada actividad entra al promedio' },
  { key: 'alert', title: 'Alerta de acompañamiento', hint: 'Cuándo marcar «Requiere atención» y sugerir refuerzo' },
  { key: 'weight', title: 'Peso de las actividades', hint: 'Cómo se combinan las actividades de una unidad' },
]
const toDraft = (r: GradingRules): Draft => ({ ad: String(r.ad), a: String(r.a), b: String(r.b), attempt: r.attempt,
  alertPercent: String(r.alertPercent), alertMinimum: String(r.alertMinimum), weight: r.weight })
const num = (text: string) => Number(text.replace(',', '.'))
const toInput = (d: Draft): GradingRulesInput => ({ ad: num(d.ad), a: num(d.a), b: num(d.b), attempt: d.attempt,
  alertPercent: num(d.alertPercent), alertMinimum: num(d.alertMinimum), weight: d.weight })
const oneDecimal = (n: number) => Number.isFinite(n) && Math.round(n * 10) === n * 10
function problem(key: RuleKey, d: Draft): string | null {
  const r = toInput(d)
  if (key === 'scale') {
    if (![r.ad, r.a, r.b].every(oneDecimal)) return 'Usa números con un decimal como máximo.'
    if (!(r.b > 0 && r.b < r.a && r.a < r.ad && r.ad <= 20)) return 'Debe quedar 0 < B < A < AD ≤ 20.'
  }
  if (key === 'alert') {
    if (!Number.isInteger(r.alertPercent) || r.alertPercent < 10 || r.alertPercent > 100) return 'El porcentaje va de 10 a 100.'
    if (!Number.isInteger(r.alertMinimum) || r.alertMinimum < 1 || r.alertMinimum > 20) return 'El mínimo de respuestas va de 1 a 20.'
  }
  return null
}

/** Reglas de calificación del aula, en una tabla: cada regla se ajusta y se aplica por separado. */
export function GradingRulesTable({ room, roomName, onApplied }: { room: string; roomName: string; onApplied: (rules: GradingRules) => void }) {
  const [saved, setSaved] = useState<GradingRules | null>(null)
  const [draft, setDraft] = useState<Draft | null>(null)
  const [busy, setBusy] = useState<RuleKey | 'reset' | null>(null)
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null)
  const [loadError, setLoadError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    fetchGradingRules(room, controller.signal)
      .then(rules => { setSaved(rules); setDraft(toDraft(rules)); setLoadError('') })
      .catch(error => { if (!controller.signal.aborted) setLoadError(error instanceof Error ? error.message : 'No pudimos leer las reglas.') })
    return () => controller.abort()
  }, [room])
  if (loadError) return <p role="alert" className="soft-alert">{loadError}</p>
  if (!saved || !draft) return <p role="status">Leyendo las reglas de calificación…</p>
  const savedDraft = toDraft(saved)
  const changed = (key: RuleKey) => FIELDS[key].some(f => num(String(draft[f])) !== num(String(savedDraft[f])) && draft[f] !== savedDraft[f])
  const isDefault = (key: RuleKey) => FIELDS[key].every(f => String(saved[f]) === String(DEFAULT_GRADING_RULES[f]))
  const set = (patch: Partial<Draft>) => { setDraft({ ...draft, ...patch }); setMessage(null) }
  async function apply(key: RuleKey) {
    const error = problem(key, draft!)
    if (error) { setMessage({ ok: false, text: error }); return }
    // Solo cambia esta regla: las demás se envían tal como están guardadas.
    const next: Draft = { ...savedDraft }
    for (const f of FIELDS[key]) Object.assign(next, { [f]: draft![f] })
    setBusy(key); setMessage(null)
    try {
      const rules = await saveGradingRules(room, toInput(next))
      setSaved(rules); setDraft(d => d && ({ ...d, ...Object.fromEntries(FIELDS[key].map(f => [f, toDraft(rules)[f]])) }))
      setMessage({ ok: true, text: `«${RULES.find(r => r.key === key)!.title}» aplicada. Los promedios y alertas ya usan esta regla.` }); onApplied(rules)
    } catch (e) { setMessage({ ok: false, text: e instanceof Error ? e.message : 'No pudimos guardar la regla.' }) }
    finally { setBusy(null) }
  }
  async function reset() {
    setBusy('reset'); setMessage(null)
    try { const rules = await resetGradingRules(room); setSaved(rules); setDraft(toDraft(rules)); setMessage({ ok: true, text: 'Volviste a los valores de Rupi.' }); onApplied(rules) }
    catch (e) { setMessage({ ok: false, text: e instanceof Error ? e.message : 'No pudimos restablecer las reglas.' }) }
    finally { setBusy(null) }
  }
  const number = (field: keyof Draft, label: string, props: { min: number; max: number; step: number }) =>
    <label className="rule-number"><span>{label}</span><input type="number" inputMode="decimal" {...props} value={draft[field]}
      onChange={e => set({ [field]: e.target.value } as Partial<Draft>)} /></label>
  const config: Record<RuleKey, React.ReactNode> = {
    scale: <details className="rule-config"><summary>{scaleText(toInput(draft))} <ChevronDown size={16} aria-hidden="true" /></summary>
      <div className="rule-config-body">{number('ad', 'AD desde', { min: 0.5, max: 20, step: 0.5 })}{number('a', 'A desde', { min: 0.5, max: 20, step: 0.5 })}
        {number('b', 'B desde', { min: 0.5, max: 20, step: 0.5 })}<p>Debajo de B queda C. Todo sobre 20.</p></div></details>,
    attempt: <label className="rule-select"><span className="visually-hidden">Intento que cuenta</span>
      <select value={draft.attempt} onChange={e => set({ attempt: e.target.value as GradingAttempt })}>
        {Object.entries(ATTEMPT_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>,
    alert: <details className="rule-config"><summary>{alertText(toInput(draft))} <ChevronDown size={16} aria-hidden="true" /></summary>
      <div className="rule-config-body">{number('alertPercent', 'Aciertos menores a (%)', { min: 10, max: 100, step: 5 })}
        {number('alertMinimum', 'Con al menos (respuestas)', { min: 1, max: 20, step: 1 })}<p>Con menos respuestas se muestra «Falta evidencia».</p></div></details>,
    weight: <label className="rule-select"><span className="visually-hidden">Peso de las actividades</span>
      <select value={draft.weight} onChange={e => set({ weight: e.target.value as GradingWeight })}>
        {Object.entries(WEIGHT_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>,
  }
  return <section className="grading-rules" aria-labelledby="grading-rules-title">
    <div className="grading-rules-head"><div><h3 id="grading-rules-title">Cómo se califica en {roomName}</h3>
      <p>Ajusta cada regla y pulsa «Aplicar». Las notas se recalculan al momento; las respuestas de los estudiantes no cambian.</p></div>
      {saved.custom && <button type="button" className="soft-chip" disabled={busy !== null} onClick={() => void reset()}>{busy === 'reset' ? 'Restableciendo…' : 'Volver a los valores de Rupi'}</button>}
    </div>
    <div className="soft-table-wrap" role="region" aria-label="Reglas de calificación del aula" tabIndex={0}>
      <table className="soft-table rules-table"><thead><tr><th scope="col">Regla</th><th scope="col">Configuración</th><th scope="col">Acción</th><th scope="col">Estado</th></tr></thead>
        <tbody>{RULES.map(rule => <tr key={rule.key}>
          <th scope="row"><span className="soft-row-title">{rule.title}</span><span className="soft-cell-sub">{rule.hint}</span></th>
          <td>{config[rule.key]}</td>
          <td><button type="button" className="soft-chip" disabled={!changed(rule.key) || busy !== null} onClick={() => void apply(rule.key)}
            aria-label={`Aplicar ${rule.title.toLowerCase()}`}>{busy === rule.key ? 'Aplicando…' : 'Aplicar'}</button></td>
          <td>{changed(rule.key)
            ? <span className="soft-pill is-pending">Sin aplicar</span>
            : <span className="soft-pill is-ok"><CheckCircle2 size={15} aria-hidden="true" />Activa</span>}
            <span className="soft-cell-sub">{isDefault(rule.key) ? 'Valor de Rupi' : 'Ajustada por ti'}</span></td>
        </tr>)}</tbody></table></div>
    {message && <p role={message.ok ? 'status' : 'alert'} className={message.ok ? 'soft-ok' : 'soft-alert'}>{message.text}</p>}
  </section>
}
