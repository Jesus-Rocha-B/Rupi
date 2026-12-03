import { useEffect, useRef, useState, type FormEvent } from 'react'
import { AtSign, Check, ChevronDown, Eye, EyeOff, GraduationCap, KeyRound, Mail, User } from 'lucide-react'
import { apiClient } from '../../services/http'

type FieldConfig = {
  name: string
  label: string
  type: 'email' | 'text' | 'password'
  complete: string
  placeholder: string
  max?: number
}

const emailField: FieldConfig = {
  name: 'correo',
  label: 'Correo electrónico',
  type: 'email',
  complete: 'email',
  placeholder: 'tu.correo@colegio.edu.pe',
  max: 254,
}

const identityFields: FieldConfig[] = [
  { name: 'nombres', label: 'Nombres', type: 'text', complete: 'given-name', placeholder: 'Tu nombre', max: 100 },
  { name: 'alias', label: 'Alias', type: 'text', complete: 'username', placeholder: 'ej. lucia.perez', max: 40 },
]

const passwordFields: FieldConfig[] = [
  { name: 'clave', label: 'Contraseña', type: 'password', complete: 'new-password', placeholder: 'Mín. 8 caracteres' },
  { name: 'confirmacion', label: 'Repite contraseña', type: 'password', complete: 'new-password', placeholder: 'Repite tu clave' },
]

const GRADE_OPTIONS = [
  { value: '1', label: '1.° de Primaria' },
  { value: '2', label: '2.° de Primaria' },
  { value: '3', label: '3.° de Primaria' },
  { value: '4', label: '4.° de Primaria' },
  { value: '5', label: '5.° de Primaria' },
  { value: '6', label: '6.° de Primaria' },
  { value: '0', label: 'Sin grado' },
]

function FieldIcon({ name }: { name: string }) {
  if (name === 'correo') return <Mail size={18} aria-hidden="true" />
  if (name === 'nombres') return <User size={18} aria-hidden="true" />
  if (name === 'alias') return <AtSign size={18} aria-hidden="true" />
  return <KeyRound size={18} aria-hidden="true" />
}

type Props = {
  onRegistered: (alias: string) => void
  onBack: () => void
}

export function StudentRegistrationForm({ onRegistered, onBack }: Props) {
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  const [showClave, setShowClave] = useState(false)
  const [showConfirm, setShowConfirm] = useState(false)
  const [grade, setGrade] = useState('1')
  const [gradeOpen, setGradeOpen] = useState(false)
  const gradeRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!gradeOpen) return
    function handleOutside(e: MouseEvent) {
      if (gradeRef.current && !gradeRef.current.contains(e.target as Node)) {
        setGradeOpen(false)
      }
    }
    function handleEsc(e: KeyboardEvent) {
      if (e.key === 'Escape') setGradeOpen(false)
    }
    document.addEventListener('mousedown', handleOutside)
    document.addEventListener('keydown', handleEsc)
    return () => {
      document.removeEventListener('mousedown', handleOutside)
      document.removeEventListener('keydown', handleEsc)
    }
  }, [gradeOpen])

  const selectedGradeLabel = GRADE_OPTIONS.find((opt) => opt.value === grade)?.label ?? '1.° de Primaria'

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

  function renderField(field: FieldConfig) {
    const isPassword = field.type === 'password'
    const visible = field.name === 'clave' ? showClave : showConfirm
    const toggleVisible = field.name === 'clave'
      ? () => setShowClave((prev) => !prev)
      : () => setShowConfirm((prev) => !prev)

    return (
      <div key={field.name} className="form-group">
        <label className="field-label" htmlFor={field.name}>
          <FieldIcon name={field.name} />
          <span>{field.label}</span>
        </label>
        <div className={`input-shell ${isPassword ? 'with-toggle' : ''}`}>
          <input
            id={field.name}
            className="field-input"
            name={field.name}
            type={isPassword ? (visible ? 'text' : 'password') : field.type}
            placeholder={field.placeholder}
            autoComplete={field.complete}
            maxLength={field.max}
            required
            disabled={busy}
            minLength={isPassword ? 8 : field.name === 'alias' ? 3 : undefined}
          />
          {isPassword && (
            <button
              type="button"
              className="password-toggle-btn"
              onClick={toggleVisible}
              aria-label={visible ? 'Ocultar contraseña' : 'Ver contraseña'}
              title={visible ? 'Ocultar' : 'Ver'}
            >
              {visible ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
            </button>
          )}
        </div>
      </div>
    )
  }

  return (
    <form className="student-login-form student-register-form" onSubmit={submit}>
      <div className="register-form-row">
        {renderField(emailField)}
        <div className="form-group" ref={gradeRef}>
          <label className="field-label" id="grado-label">
            <GraduationCap size={18} aria-hidden="true" />
            <span>Grado</span>
          </label>
          <input type="hidden" name="grado" value={grade} />
          <div className={`reg-select ${gradeOpen ? 'is-open' : ''}`}>
            <button
              type="button"
              className="reg-select-trigger"
              aria-haspopup="listbox"
              aria-expanded={gradeOpen}
              aria-labelledby="grado-label"
              disabled={busy}
              onClick={() => setGradeOpen((prev) => !prev)}
            >
              <span className="reg-select-value">{selectedGradeLabel}</span>
              <ChevronDown size={18} className="reg-select-chevron" aria-hidden="true" />
            </button>
            {gradeOpen && (
              <ul className="reg-select-menu" role="listbox" aria-labelledby="grado-label">
                {GRADE_OPTIONS.map((option) => {
                  const active = option.value === grade
                  return (
                    <li key={option.value} role="option" aria-selected={active}>
                      <button
                        type="button"
                        className={`reg-select-option ${active ? 'is-selected' : ''}`}
                        onClick={() => {
                          setGrade(option.value)
                          setGradeOpen(false)
                        }}
                      >
                        <span className="reg-select-option-label">{option.label}</span>
                        {active && <Check size={16} className="reg-select-check" aria-hidden="true" />}
                      </button>
                    </li>
                  )
                })}
              </ul>
            )}
          </div>
        </div>
      </div>
      <div className="register-form-row">
        {identityFields.map(renderField)}
      </div>
      <div className="register-form-row">
        {passwordFields.map(renderField)}
      </div>
      {message && <p role="alert" className="auth-feedback error">{message}</p>}
      <button className="primary-login-btn" disabled={busy}>
        {busy ? 'Creando cuenta…' : 'Crear mi cuenta'}
      </button>
      <div className="login-register-prompt">
        <span className="login-register-prompt-text">¿Ya tienes una cuenta?</span>
        <button
          type="button"
          className="login-register-prompt-btn"
          disabled={busy}
          onClick={onBack}
        >
          Inicia sesión
        </button>
      </div>
    </form>
  )
}
