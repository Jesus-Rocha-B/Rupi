import { useState, type FormEvent } from 'react'
import { apiClient } from '../../services/http'

const fields = [
  { name: 'correo', label: 'Correo electrónico', type: 'email', complete: 'email', max: 254 },
  { name: 'nombres', label: 'Nombres', type: 'text', complete: 'given-name', max: 100 },
  { name: 'alias', label: 'Alias', type: 'text', complete: 'username', max: 40 },
  { name: 'clave', label: 'Contraseña', type: 'password', complete: 'new-password' },
  { name: 'confirmacion', label: 'Repite tu contraseña', type: 'password', complete: 'new-password' },
]

type Props = {
  onRegistered: (alias: string) => void
  onBack: () => void
}

export function StudentRegistrationForm({ onRegistered, onBack }: Props) {
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const values = Object.fromEntries(new FormData(event.currentTarget)) as Record<string, string>
    if (values.clave !== values.confirmacion) {
      setMessage('Las contraseñas deben coincidir.')
      return
    }
    setBusy(true)
    setMessage('')
    try {
      const response = await apiClient.post<{ usuario?: string; detail?: string }>(
        '/api/v1/auth/register',
        values
      )
      const result = response.data ?? {}
      if (response.status < 200 || response.status >= 300 || !result.usuario) {
        setMessage(result.detail || 'No se pudo crear tu cuenta.')
        return
      }
      onRegistered(result.usuario)
    } catch {
      setMessage('No pudimos conectar con Rupi. Revisa tu conexión y vuelve a intentarlo.')
    } finally {
      setBusy(false)
    }
  }

  return <form className="student-login-form" onSubmit={submit}>
    {fields.map(field => <div key={field.name} className="form-group">
      <label className="field-label" htmlFor={field.name}>{field.label}</label>
      <div className="input-shell">
        <input id={field.name} className="field-input" name={field.name} type={field.type}
          autoComplete={field.complete} maxLength={field.max} required disabled={busy}
          minLength={field.type === 'password' ? 8 : field.name === 'alias' ? 3 : undefined} />
      </div>
    </div>)}
    {message && <p role="alert" className="auth-feedback error">{message}</p>}
    <button className="primary-login-btn" disabled={busy}>
      {busy ? 'Creando cuenta…' : 'Crear mi cuenta'}
    </button>
    <button className="dev-demo-trigger-btn" type="button" disabled={busy} onClick={onBack}>
      Volver a iniciar sesión
    </button>
  </form>
}
