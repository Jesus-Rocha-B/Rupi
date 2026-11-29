import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { ChevronDown, LogOut, Pencil, UserCheck, UserX, X } from 'lucide-react'
import {
  AdminApiError,
  CLIENT_LABELS,
  ROLE_LABELS,
  assignRoles,
  closeAccountSession,
  auditLabel,
  deactivateAccount,
  displayName,
  fetchAccount,
  formatDateTime,
  reactivateAccount,
  updateAccount,
  type AccountChanges,
  type AccountDetail,
  type Administrator,
} from '../../services/adminApi'
import { SESSION_LOST, stateLabel, stateTone } from './accountStatus'
import { AccessBlock } from './AccessBlock'
import { RoleAssignment } from './RoleAssignment'
import { TemporaryPasswordTicket } from './TemporaryPasswordTicket'

interface Props {
  accountId: string
  created?: AccountDetail
  admin: Administrator
  onClose: () => void
  onChanged: () => void
  onSessionLost: (message: string) => void
}

function PanelSection({
  title,
  summary,
  open,
  onToggle,
  action,
  children,
}: {
  title: string
  summary?: string
  open: boolean
  onToggle: () => void
  action?: ReactNode
  children: ReactNode
}) {
  return (
    <div className="admin-panel-block">
      <div className="admin-block-head">
        <button type="button" className="admin-collapse-btn" aria-expanded={open} onClick={onToggle}>
          <span className="admin-collapse-title">
            <h3>{title}</h3>
            {!open && summary && <small>{summary}</small>}
          </span>
        </button>
        <span className="admin-block-controls">
          {open && action}
          <button
            type="button"
            className="admin-collapse-chevron"
            aria-expanded={open}
            aria-label={open ? `Ocultar ${title}` : `Mostrar ${title}`}
            onClick={onToggle}
          >
            <ChevronDown size={18} className="admin-collapse-arrow" aria-hidden="true" />
          </button>
        </span>
      </div>
      {open && <div className="admin-collapse-body">{children}</div>}
    </div>
  )
}

export function AccountPanel({ accountId, created, admin, onClose, onChanged, onSessionLost }: Props) {
  const [account, setAccount] = useState<AccountDetail | null>(created ?? null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [editing, setEditing] = useState(false)
  const [confirmingDeactivation, setConfirmingDeactivation] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const [openSections, setOpenSections] = useState<Record<string, boolean>>({
    datos: true,
    acceso: true,
    roles: false,
    sesion: false,
    historial: false,
    estado: false,
  })
  const toggleSection = (key: string) => {
    if (key === 'datos' && openSections.datos) setEditing(false)
    setOpenSections(prev => ({ ...prev, [key]: !prev[key] }))
  }
  const canManage = admin.permisos.includes('cuentas.gestionar')
  const canAssignRoles = admin.permisos.includes('roles.asignar')
  const canManageSessions = admin.permisos.includes('sesiones.gestionar')
  const canResetAccess = admin.permisos.includes('credenciales.restablecer')

  useEffect(() => {
    if (created) return
    const controller = new AbortController()
    fetchAccount(accountId, controller.signal)
      .then(setAccount)
      .catch(failure => {
        if (controller.signal.aborted) return
        if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
        else setError(failure instanceof AdminApiError ? failure.message : 'No pudimos abrir la cuenta.')
      })
    return () => controller.abort()
  }, [accountId, created, onSessionLost])

  async function run(
    action: () => Promise<AccountDetail>,
    success: string | ((account: AccountDetail) => string)
  ) {
    setBusy(true)
    setError(null)
    setMessage(null)
    try {
      const next = await action()
      setAccount(next)
      setMessage(typeof success === 'function' ? success(next) : success)
      onChanged()
      return true
    } catch (failure) {
      if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
      else setError(failure instanceof AdminApiError ? failure.message : 'No pudimos guardar el cambio.')
      return false
    } finally {
      setBusy(false)
    }
  }

  if (!account) {
    return (
      <section className="admin-card admin-panel" aria-busy={!error}>
        <div className="admin-panel-head">
          <h2>Cuenta</h2>
          <button type="button" className="admin-icon-btn" onClick={onClose} aria-label="Cerrar panel">
            <X size={20} aria-hidden="true" />
          </button>
        </div>
        {error ? <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>
          : <p className="admin-loading">Cargando la cuenta…</p>}
      </section>
    )
  }

  const isSelf = account.id === admin.id
  const disabled = account.estado === 'DESHABILITADO'
  // Igual que identidad/credenciales.py: la mesa de ayuda no cambia el acceso de cuentas de la consola.
  const isConsoleAccount = account.roles.some(code => code === 'ADMINISTRADOR' || code === 'SOPORTE')

  return (
    <section className="admin-card admin-panel" aria-labelledby="admin-account-title">
      <div className="admin-panel-head">
        <div>
          <h2 id="admin-account-title">{displayName(account)}</h2>
          <p className="admin-muted">@{account.usuario}</p>
        </div>
        <button type="button" className="admin-icon-btn" onClick={onClose} aria-label="Cerrar panel">
          <X size={20} aria-hidden="true" />
        </button>
      </div>

      {account.claveTemporal && (
        <TemporaryPasswordTicket
          username={account.usuario}
          password={account.claveTemporal}
          title={created?.claveTemporal === account.claveTemporal ? 'Cuenta creada' : 'Clave temporal nueva'}
          emailNotified={account.correoNotificado && account.correoDestino ? account.correoDestino : null}
        />
      )}
      {message && <p className="admin-feedback admin-feedback--ok" role="status">{message}</p>}
      {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}

      <PanelSection
        title="Datos"
        summary={stateLabel(account)}
        open={openSections.datos}
        onToggle={() => toggleSection('datos')}
        action={
          canManage && !editing ? (
            <button
              type="button"
              className="admin-btn admin-btn--quiet admin-btn--compact"
              onClick={() => {
                setOpenSections(prev => ({ ...prev, datos: true }))
                setEditing(true)
              }}
              disabled={busy}
            >
              <Pencil size={14} aria-hidden="true" />
              Editar
            </button>
          ) : undefined
        }
      >
        {editing ? (
          <AccountEditForm
            account={account}
            busy={busy}
            onCancel={() => setEditing(false)}
            onSave={async changes => {
              if (await run(() => updateAccount(account.id, changes), 'Datos guardados.')) setEditing(false)
            }}
          />
        ) : (
          <dl className="admin-facts">
            <div><dt>Nombre</dt><dd>{[account.nombre, account.apellido].filter(Boolean).join(' ') || '—'}</dd></div>
            <div><dt>Le dicen</dt><dd>{account.nombrePreferido || '—'}</dd></div>
            <div>
              <dt>Correo</dt>
              <dd>
                {account.correo || '—'}
                {!account.datosCompletos && account.correo && <small className="admin-masked-note">Oculto para tu rol</small>}
              </dd>
            </div>
            <div>
              <dt>Roles</dt>
              <dd>
                <span className="admin-chips">
                  {account.roles.length > 0 ? (
                    account.roles.map(code => (
                      <span key={code} className={`admin-chip admin-chip--role-${code.toLowerCase()}`}>
                        {ROLE_LABELS[code] ?? code}
                      </span>
                    ))
                  ) : (
                    <span className="admin-chip admin-chip--off">Sin rol asignado</span>
                  )}
                </span>
              </dd>
            </div>
            <div>
              <dt>Estado</dt>
              <dd><span className={`admin-chip admin-chip--${stateTone(account)}`}>{stateLabel(account)}</span></dd>
            </div>
            <div><dt>Creada</dt><dd>{formatDateTime(account.creadoEn)}</dd></div>
            <div><dt>Último ingreso</dt><dd>{formatDateTime(account.ultimoIngreso)}</dd></div>
          </dl>
        )}
      </PanelSection>

      {canResetAccess && !isSelf && !disabled && (!isConsoleAccount || canAssignRoles) && (
        <PanelSection
          title="Acceso"
          summary={account.bloqueada ? 'Bloqueada' : 'Clave y bloqueo'}
          open={openSections.acceso}
          onToggle={() => toggleSection('acceso')}
        >
          <AccessBlock account={account} busy={busy} run={run} />
        </PanelSection>
      )}

      {canAssignRoles && (
        <PanelSection
          title="Roles"
          summary={account.roles.length > 0 ? account.roles.map(code => ROLE_LABELS[code] ?? code).join(', ') : 'Sin rol'}
          open={openSections.roles}
          onToggle={() => toggleSection('roles')}
        >
          <RoleAssignment
            key={`${account.id}-${account.roles.join()}`}
            account={account}
            admin={admin}
            busy={busy}
            onSave={roles => run(() => assignRoles(account.id, roles), 'Roles actualizados.')}
          />
        </PanelSection>
      )}

      <PanelSection
        title="Sesión"
        summary={account.sesionActiva ? `Abierta en ${CLIENT_LABELS[account.sesionActiva.cliente]}` : 'Sin sesión abierta'}
        open={openSections.sesion}
        onToggle={() => toggleSection('sesion')}
      >
        {account.sesionActiva ? (
          <>
            <p className="admin-muted">
              Abierta en <strong>{CLIENT_LABELS[account.sesionActiva.cliente]}</strong> desde{' '}
              {formatDateTime(account.sesionActiva.desde)} · última actividad: {formatDateTime(account.sesionActiva.actividad)}
            </p>
            {canManageSessions && !isSelf && (
              <button
                type="button"
                className="admin-btn admin-btn--quiet"
                disabled={busy}
                onClick={() => run(() => closeAccountSession(account.id), 'Sesión cerrada. Tendrá que volver a ingresar.')}
              >
                <LogOut size={18} aria-hidden="true" />
                Cerrar su sesión
              </button>
            )}
          </>
        ) : (
          <p className="admin-muted">Sin sesión abierta. Rupi permite una sola sesión por cuenta entre la web y el celular.</p>
        )}
      </PanelSection>

      <PanelSection
        title="Historial"
        summary={account.historial.length ? `${account.historial.length} cambios` : 'Sin registros'}
        open={openSections.historial}
        onToggle={() => toggleSection('historial')}
      >
        {account.historial.length === 0 ? (
          <p className="admin-muted">Sin cambios registrados desde la consola.</p>
        ) : (
          <ol className="admin-history">
            {account.historial.map((entry, index) => (
              <li key={`${entry.fecha}-${index}`}>
                <span>{auditLabel(entry.accion)}</span>
                <time dateTime={entry.fecha ?? undefined}>{formatDateTime(entry.fecha)}</time>
              </li>
            ))}
          </ol>
        )}
      </PanelSection>

      {canManage && (
        <PanelSection
          title="Activo / Desactivado"
          summary={disabled ? 'Desactivado' : 'Activo'}
          open={openSections.estado}
          onToggle={() => toggleSection('estado')}
        >
          {disabled ? (
            <>
              <p className="admin-muted">Desactivada el {formatDateTime(account.desactivadoEn)}: no puede ingresar a Rupi.</p>
              <button
                type="button"
                className="admin-btn admin-btn--leaf"
                disabled={busy}
                onClick={() => run(() => reactivateAccount(account.id), 'Cuenta activada.')}
              >
                <UserCheck size={18} aria-hidden="true" />
                Activar cuenta
              </button>
            </>
          ) : confirmingDeactivation ? (
            <div className="admin-confirm" role="group" aria-label="Confirmar desactivación">
              <p>
                <strong>{displayName(account)}</strong> no podrá ingresar y se cerrará su sesión abierta.
                Su progreso y sus notas se conservan.
              </p>
              <div className="admin-actions">
                <button type="button" className="admin-btn admin-btn--quiet" onClick={() => setConfirmingDeactivation(false)}>
                  Cancelar
                </button>
                <button
                  type="button"
                  className="admin-btn admin-btn--danger"
                  disabled={busy}
                  onClick={async () => {
                    await run(() => deactivateAccount(account.id), 'Cuenta desactivada.')
                    setConfirmingDeactivation(false)
                  }}
                >
                  Sí, desactivar
                </button>
              </div>
            </div>
          ) : (
            <>
              <p className="admin-muted">
                {isSelf ? 'No puedes desactivar tu propia cuenta.' : 'Úsalo cuando alguien deja el colegio o ya no debe ingresar.'}
              </p>
              <button
                type="button"
                className="admin-btn admin-btn--danger-quiet"
                disabled={busy || isSelf}
                onClick={() => setConfirmingDeactivation(true)}
              >
                <UserX size={18} aria-hidden="true" />
                Desactivar cuenta
              </button>
            </>
          )}
        </PanelSection>
      )}
    </section>
  )
}

function AccountEditForm({ account, busy, onCancel, onSave }: {
  account: AccountDetail
  busy: boolean
  onCancel: () => void
  onSave: (changes: AccountChanges) => void
}) {
  const [form, setForm] = useState({
    nombre: account.nombre ?? '',
    apellido: account.apellido ?? '',
    nombrePreferido: account.nombrePreferido ?? '',
    correo: account.correo ?? '',
    usuario: account.usuario,
  })

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    // Un correo enmascarado no se reenvía: se guardaría «l•••@…» en lugar del dato real.
    onSave(account.datosCompletos ? form : { ...form, correo: undefined })
  }

  return (
    <form className="admin-facts-form" onSubmit={handleSubmit} noValidate>
      <dl className="admin-facts">
        <div>
          <dt><label htmlFor="edit-nombre">Nombre</label></dt>
          <dd className="admin-facts-pair">
            <input id="edit-nombre" aria-label="Nombre" placeholder="Nombre" value={form.nombre} maxLength={100} onChange={event => setForm({ ...form, nombre: event.target.value })} />
            <input aria-label="Apellido" placeholder="Apellido" value={form.apellido} maxLength={100} onChange={event => setForm({ ...form, apellido: event.target.value })} />
          </dd>
        </div>
        <div>
          <dt><label htmlFor="edit-apodo">Le dicen</label></dt>
          <dd>
            <input id="edit-apodo" placeholder="Opcional" value={form.nombrePreferido} maxLength={100} onChange={event => setForm({ ...form, nombrePreferido: event.target.value })} />
          </dd>
        </div>
        <div>
          <dt><label htmlFor="edit-usuario">Usuario</label></dt>
          <dd>
            <input id="edit-usuario" value={form.usuario} maxLength={80} autoCapitalize="none" spellCheck={false} onChange={event => setForm({ ...form, usuario: event.target.value })} />
          </dd>
        </div>
        <div>
          <dt><label htmlFor="edit-correo">Correo</label></dt>
          <dd>
            <input id="edit-correo" type="email" placeholder="Opcional" value={form.correo} maxLength={254} autoCapitalize="none" disabled={!account.datosCompletos} onChange={event => setForm({ ...form, correo: event.target.value })} />
            {!account.datosCompletos && <small className="admin-masked-note">Oculto para tu rol.</small>}
          </dd>
        </div>
      </dl>
      <div className="admin-actions">
        <button type="button" className="admin-btn admin-btn--quiet" onClick={onCancel} disabled={busy}>Cancelar</button>
        <button type="submit" className="admin-btn admin-btn--primary" disabled={busy}>{busy ? 'Guardando…' : 'Guardar'}</button>
      </div>
    </form>
  )
}
