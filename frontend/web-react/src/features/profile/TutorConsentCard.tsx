import { useEffect, useState } from 'react'
import { ShieldCheck, ShieldOff } from 'lucide-react'
import { fetchTutorConsent, updateTutorConsent, type TutorConsent } from '../../services/aiApi'

export function TutorConsentCard() {
  const [consent, setConsent] = useState<TutorConsent | null>(null)
  const [tutorName, setTutorName] = useState('')
  const [relation, setRelation] = useState('Madre / Padre')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')

  useEffect(() => {
    const c = new AbortController()
    fetchTutorConsent(c.signal)
      .then((res) => {
        if (c.signal.aborted) return
        setConsent(res)
        if (res.tutorName) setTutorName(res.tutorName)
        if (res.relation) setRelation(res.relation)
      })
      .catch(() => {})
    return () => c.abort()
  }, [])

  async function toggleConsent(grant: boolean) {
    if (busy) return
    setBusy(true); setError(''); setFeedback('')
    try {
      const updated = await updateTutorConsent(grant, tutorName, relation)
      setConsent(updated)
      setFeedback(
        grant
          ? 'Permiso de Tutoría IA activado por el apoderado.'
          : 'Permiso de Tutoría IA revocado. El chat con IA quedó desactivado.'
      )
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo actualizar el permiso.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="profile-section-card" aria-labelledby="tutor-consent-heading" style={{ marginTop: '16px', padding: '18px', borderRadius: '14px', background: 'var(--surface-card, #ffffff)', border: '1px solid var(--border-soft, #e2e8f0)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }}>
        <div>
          <h3 id="tutor-consent-heading" style={{ margin: 0, display: 'flex', alignItems: 'center', gap: '8px' }}>
            {consent?.granted ? <ShieldCheck size={20} color="#0f766e" /> : <ShieldOff size={20} color="#b45309" />}
            Permiso de Tutoría IA (Apoderado)
          </h3>
          <p style={{ margin: '4px 0 0', fontSize: '0.9rem', color: '#475569' }}>
            Estado actual: <strong>{consent ? consent.state : 'Cargando...'}</strong>
            {consent?.tutorName ? ` · Registrado por: ${consent.tutorName}` : ''}
          </p>
        </div>
      </div>

      {error && <p role="alert" style={{ color: '#be123c', fontWeight: 600, marginTop: '10px' }}>{error}</p>}
      {feedback && <p role="status" style={{ color: '#0f766e', fontWeight: 600, marginTop: '10px' }}>{feedback}</p>}

      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px', marginTop: '12px' }}>
        <input
          type="text"
          value={tutorName}
          onChange={(e) => setTutorName(e.target.value)}
          placeholder="Nombre completo del padre o apoderado"
          aria-label="Nombre del apoderado"
          style={{ flex: '1 1 220px', padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1' }}
        />
        <select
          value={relation}
          onChange={(e) => setRelation(e.target.value)}
          aria-label="Parentesco del apoderado"
          style={{ padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1' }}
        >
          <option value="Madre / Padre">Madre / Padre</option>
          <option value="Tutor legal">Tutor legal</option>
          <option value="Apoderado escolar">Apoderado escolar</option>
        </select>
        {consent?.granted ? (
          <button
            type="button"
            disabled={busy}
            onClick={() => toggleConsent(false)}
            style={{ padding: '8px 14px', borderRadius: '8px', border: 'none', background: '#be123c', color: '#fff', fontWeight: 600, cursor: 'pointer' }}
          >
            Revocar permiso
          </button>
        ) : (
          <button
            type="button"
            disabled={busy}
            onClick={() => toggleConsent(true)}
            style={{ padding: '8px 14px', borderRadius: '8px', border: 'none', background: '#0f766e', color: '#fff', fontWeight: 600, cursor: 'pointer' }}
          >
            Otorgar permiso
          </button>
        )}
      </div>
    </section>
  )
}
