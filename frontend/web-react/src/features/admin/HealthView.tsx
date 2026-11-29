import { useEffect, useState } from 'react'
import {
  ChevronRight, AlertTriangle, Bot, KeyRound, Database, Terminal, Megaphone, Stethoscope,
  CheckCircle2,
  CircleOff,
  Mail,
  MessageSquare,
  Pause,
  Play,
  RefreshCw,
  RotateCcw,
  Settings2,
  Timer,
  Zap,
} from 'lucide-react'
import {
  AdminApiError,
  fetchIncidents,
  fetchPlatformHealth,
  formatDateTime,
  restartService,
  testAlertChannels,
  triggerMonitoringCycle,
  type IncidentsResponse,
  type PlatformHealth,
  type ServiceHealth,
  type ServiceState,
} from '../../services/adminApi'
import './HealthView.css'
import { SESSION_LOST } from './accountStatus'
import { ms, serviceFacts, uptime } from './healthText'

interface Props {
  onSessionLost: (message: string) => void
}

const REFRESH_MS = 30_000

const STATE_TEXT: Record<ServiceState, string> = {
  OK: 'Responde bien',
  LENTO: 'Lento',
  CAIDO: 'No responde',
  SIN_CONFIGURAR: 'Sin configurar',
}

const STATE_ICON = { OK: CheckCircle2, LENTO: Timer, CAIDO: CircleOff, SIN_CONFIGURAR: Settings2 }

export function HealthView({ onSessionLost }: Props) {
  const [health, setHealth] = useState<PlatformHealth | null>(null)
  const [incidentsData, setIncidentsData] = useState<IncidentsResponse | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [paused, setPaused] = useState(false)
  const [tick, setTick] = useState(0)
  const [answeredTick, setAnsweredTick] = useState(-1)
  const checking = answeredTick !== tick

  // Estados de acciones operativas de emergencia (HU-47)
  const [testingAlerts, setTestingAlerts] = useState(false)
  const [alertFeedback, setAlertFeedback] = useState<string | null>(null)
  const [restartingKey, setRestartingKey] = useState<string | null>(null)
  const [actionFeedback, setActionFeedback] = useState<{ tipo: 'ok' | 'error'; mensaje: string } | null>(null)
  const [cycleLoading, setCycleLoading] = useState(false)

  // Se revisa al abrir, cada 30 s mientras la pestaña está visible y al pulsar «Revisar ahora».
  useEffect(() => {
    if (paused) return
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') setTick(value => value + 1)
    }, REFRESH_MS)
    return () => clearInterval(timer)
  }, [paused])

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      fetchPlatformHealth(controller.signal),
      fetchIncidents(undefined, controller.signal),
    ])
      .then(([healthRes, incRes]) => {
        setHealth(healthRes)
        setIncidentsData(incRes)
        setError(null)
        setAnsweredTick(tick)
      })
      .catch(failure => {
        if (controller.signal.aborted) return
        setAnsweredTick(tick)
        if (failure instanceof AdminApiError && failure.status === 401) onSessionLost(failure.message || SESSION_LOST)
        else setError(failure instanceof AdminApiError ? failure.message : 'No pudimos revisar la plataforma.')
      })
    return () => controller.abort()
  }, [tick, onSessionLost])

  const api = health?.servicios.find(item => item.clave === 'api')

  // 1. Probar canales de alerta (Correo y SMS/Webhook)
  const handleTestAlerts = async () => {
    setTestingAlerts(true)
    setAlertFeedback(null)
    setActionFeedback(null)
    try {
      const res = await testAlertChannels()
      const smsEstado = res.smsEnviado ? 'SMS/Webhook emitido' : 'SMS registrado en log'
      const emailEstado = res.emailEnviado ? `Correo enviado a ${res.destinatarioEmail}` : 'Fallo en envío de correo'
      setAlertFeedback(`✓ Prueba exitosa: ${emailEstado} · ${smsEstado}.`)
    } catch (err) {
      setActionFeedback({
        tipo: 'error',
        mensaje: err instanceof Error ? err.message : 'Error al probar los canales de alerta.',
      })
    } finally {
      setTestingAlerts(false)
    }
  }

  // 2. Disparar ciclo manual de monitoreo
  const handleTriggerCycle = async () => {
    setCycleLoading(true)
    setActionFeedback(null)
    try {
      const ciclo = await triggerMonitoringCycle()
      setTick(v => v + 1)
      const novedadesTxt = ciclo.novedades?.length
        ? `Novedades detectadas: ${ciclo.novedades.length} evento(s).`
        : 'Todos los servicios evaluados sin novedades críticas.'
      setActionFeedback({
        tipo: 'ok',
        mensaje: `Ciclo de monitoreo completado. Estado: ${ciclo.estadoGeneral}. ${novedadesTxt}`,
      })
    } catch (err) {
      setActionFeedback({
        tipo: 'error',
        mensaje: err instanceof Error ? err.message : 'Error al ejecutar el ciclo de monitoreo.',
      })
    } finally {
      setCycleLoading(false)
    }
  }

  // 3. Reiniciar servicio de emergencia
  const handleRestart = async (claveServicio: string) => {
    const claveParaScript = claveServicio === 'base' ? 'mysql' : claveServicio
    setRestartingKey(claveServicio)
    setActionFeedback(null)
    try {
      const res = await restartService(claveParaScript, true)
      setTick(v => v + 1)
      if (res.exito) {
        setActionFeedback({
          tipo: 'ok',
          mensaje: `✓ Servicio ${claveServicio.toUpperCase()} reiniciado correctamente en ${res.tiempoMs} ms.`,
        })
      } else {
        setActionFeedback({
          tipo: 'error',
          mensaje: `No se pudo reiniciar el servicio ${claveServicio}: ${res.mensaje}`,
        })
      }
    } catch (err) {
      setActionFeedback({
        tipo: 'error',
        mensaje: err instanceof Error ? err.message : `Error al reiniciar el servicio ${claveServicio}.`,
      })
    } finally {
      setRestartingKey(null)
    }
  }

  const canales = incidentsData?.canalesAlerta

  function serviceCard(key: ServiceHealth['clave']) {
    const service = health?.servicios.find(item => item.clave === key)
    return service && <ServiceCard key={key} service={service}
      restarting={restartingKey === key} onRestart={() => handleRestart(key)} />
  }
  return (
    <div className="admin-health">
      <section className="admin-card" aria-labelledby="admin-health-title">
        <div className="admin-section-head">
          <div>
            <h1 id="admin-health-title">Salud de la plataforma</h1>
            <p className="admin-muted">
              {health ? `Revisado ${formatDateTime(health.revisadoEn)}` : 'Revisando…'}
              {paused ? ' · revisión automática en pausa' : ' · se revisa sola cada 30 segundos'}
            </p>
          </div>
          <div className="admin-actions">
            <button type="button" className="admin-btn admin-btn--quiet" onClick={() => setPaused(value => !value)}>
              {paused ? <Play size={18} aria-hidden="true" /> : <Pause size={18} aria-hidden="true" />}
              {paused ? 'Reanudar' : 'Pausar'}
            </button>
            <button type="button" className="admin-btn admin-btn--sky" onClick={() => setTick(value => value + 1)} disabled={checking}>
              <RefreshCw size={18} className={checking ? 'admin-spin' : undefined} aria-hidden="true" />
              {checking ? 'Revisando…' : 'Revisar ahora'}
            </button>
          </div>
        </div>

        {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}
        {actionFeedback && (
          <p
            className={`admin-feedback admin-feedback--${actionFeedback.tipo === 'ok' ? 'success' : 'error'}`}
            role="status"
          >
            {actionFeedback.mensaje}
          </p>
        )}
        {alertFeedback && (
          <p className="admin-feedback admin-feedback--success" role="status">
            {alertFeedback}
          </p>
        )}

        <div className="health-dashboard">
          {health && (
            <section className="health-services">
              <h2><Stethoscope size={20}/> Estado de servicios</h2>
              <ul className="health-services-grid">{(['ia', 'api', 'base', 'consola'] as const).map(serviceCard)}</ul>
            </section>
          )}
          <div className="health-bottom-grid">
            {health && (
              <section className="health-alert-panel" aria-labelledby="admin-alerts-title">
                <header>
                  <h2 id="admin-alerts-title"><AlertTriangle size={18}/> Alertas automáticas del sistema</h2>
                  <span>{health.alertas?.length ?? 0} {health.alertas?.length === 1 ? 'alerta' : 'alertas'}</span>
                </header>
                <p className="admin-muted">Detección de saturación, demoras de red y fallos de los servicios.</p>
                {health.alertas?.length ? <ul>
                  {health.alertas.map((alerta, idx) => <li key={alerta.id} data-critical={alerta.nivel === 'CRITICA'}>
                    <details open={idx === 0}>
                      <summary>
                        <AlertTriangle size={18} aria-hidden="true"/>
                        <span><strong>{alerta.titulo}</strong><small>{alerta.impacto || alerta.mensaje}</small></span>
                        <em>{alerta.nivel === 'CRITICA' ? 'Crítica' : 'Advertencia'} · {alerta.servicio.toUpperCase()}</em>
                        <ChevronRight size={16} aria-hidden="true"/>
                      </summary>
                      <div className="health-alert-detail">
                        {alerta.impacto && <p>{alerta.mensaje}</p>}
                        {alerta.sugerencia && <p><strong>Acción sugerida:</strong> {alerta.sugerencia}</p>}
                        {!alerta.impacto && !alerta.sugerencia && <p>Servicio afectado: {alerta.servicio}</p>}
                      </div>
                    </details>
                  </li>)}
                </ul> : <p className="health-alert-clear"><CheckCircle2 size={18}/> Servicios dentro de los umbrales normales.</p>}
                <div className="health-thresholds-box">
                  <h3>Umbrales de alerta</h3>
                  <dl className="health-thresholds-grid">
                    <div><dt>Latencia lenta</dt><dd>{health.umbrales.latenciaLentaMs} ms</dd></div>
                    <div><dt>p95 máximo</dt><dd>{health.umbrales.p95LentoMs} ms</dd></div>
                    <div><dt>CPU alerta</dt><dd>{health.umbrales.cpuAlertaPercent ?? 70} %</dd></div>
                    <div><dt>Tasa de errores</dt><dd>{Math.round(health.umbrales.erroresAlerta * 100)} %</dd></div>
                  </dl>
                </div>
              </section>
            )}
            {/* Panel de Canales de Alerta Temprana y Monitoreo Continuo (HU-47) */}
            {canales && (
              <div className="admin-infra-banner">
                <h2><Megaphone size={20}/> Canales de alerta y monitoreo</h2>

                <div className="admin-channel-grid">
                  <div className="admin-channel-card">
                    <div className="admin-channel-icon" aria-hidden="true">
                      <Mail size={20} />
                    </div>
                    <div className="admin-channel-body">
                      <strong>Notificaciones por Correo</strong>
                      <p>{canales.emailResponsable}</p>
                      <span className="admin-channel-status">✓ Canal Activo</span>
                    </div>
                  </div>

                  <div className="admin-channel-card">
                    <div className="admin-channel-icon admin-channel-icon--sky" aria-hidden="true">
                      <MessageSquare size={20} />
                    </div>
                    <div className="admin-channel-body">
                      <strong>Alertas SMS / Webhook</strong>
                      <p>{canales.smsNumero ? canales.smsNumero : 'Simulado en consola'}</p>
                      <span className={`admin-channel-status ${canales.webhookConfigurado ? '' : 'admin-channel-status--simulated'}`}>
                        {canales.webhookConfigurado ? '✓ Webhook HTTP' : '✓ Registro Activo'}
                      </span>
                    </div>
                  </div>

                  <div className="admin-channel-card">
                    <div className="admin-channel-icon admin-channel-icon--sun" aria-hidden="true">
                      <Zap size={20} />
                    </div>
                    <div className="admin-channel-body">
                      <strong>Medidas de Autorreinicio</strong>
                      <p>Restablecimiento inmediato</p>
                      <span className="admin-channel-status">
                        {canales.autoreinicioHabilitado ? '✓ Scripts Activos' : '⚠ Deshabilitado'}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="admin-infra-actions">
                  <button
                    type="button"
                    className="admin-btn admin-btn--leaf"
                    onClick={handleTestAlerts}
                    disabled={testingAlerts}
                  >
                    <Mail size={16} aria-hidden="true" />
                    {testingAlerts ? 'Enviando…' : 'Probar canales'}
                  </button>
                  <button
                    type="button"
                    className="admin-btn admin-btn--quiet"
                    onClick={handleTriggerCycle}
                    disabled={cycleLoading}
                  >
                    <RotateCcw size={16} aria-hidden="true" />
                    {cycleLoading ? 'Verificando…' : 'Ejecutar ciclo ahora'}
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>

      </section>


      {api?.peticiones && (
        <section className="admin-card" aria-labelledby="admin-timing-title">
          <h2 id="admin-timing-title">Tiempos de respuesta de la API · últimos 15 minutos</h2>
          <p className="admin-muted">
            El p95 es el tiempo que no supera el 95 % de las peticiones: si sube, alguien en el aula ya está esperando.
          </p>
          <dl className="admin-timing-tiles">
            <div><dt>Peticiones</dt><dd>{api.peticiones.ventana.requests}</dd></div>
            <div><dt>Por minuto</dt><dd>{api.peticiones.ventana.perMinute}</dd></div>
            <div><dt>Mediana</dt><dd>{ms(api.peticiones.ventana.p50Ms)}</dd></div>
            <div className={api.peticiones.ventana.p95Ms >= (health?.umbrales.p95LentoMs ?? Infinity) ? 'is-warn' : undefined}>
              <dt>p95</dt><dd>{ms(api.peticiones.ventana.p95Ms)}</dd>
            </div>
            <div><dt>Máximo</dt><dd>{ms(api.peticiones.ventana.maxMs)}</dd></div>
            <div className={api.peticiones.ventana.serverErrors > 0 ? 'is-warn' : undefined}>
              <dt>Errores 5xx</dt><dd>{api.peticiones.ventana.serverErrors}</dd>
            </div>
          </dl>
          <h3 className="admin-subtitle">Rutas más lentas desde que arrancó la API</h3>
          {api.peticiones.rutasLentas.length === 0 ? (
            <p className="admin-empty-line">Todavía nadie ha usado la API desde que arrancó.</p>
          ) : (
            <div className="admin-table-wrap" role="region" aria-label="Rutas más lentas" tabIndex={0}>
              <table className="admin-matrix admin-timing-table">
                <caption className="admin-sr-only">Rutas ordenadas por p95, de la más lenta a la más rápida</caption>
                <thead>
                  <tr>
                    <th scope="col">Ruta</th>
                    <th scope="col">Peticiones</th>
                    <th scope="col">Mediana</th>
                    <th scope="col">p95</th>
                    <th scope="col">Máximo</th>
                    <th scope="col">Errores 5xx</th>
                  </tr>
                </thead>
                <tbody>
                  {api.peticiones.rutasLentas.map(route => (
                    <tr key={route.route}>
                      <th scope="row"><code>{route.route}</code></th>
                      <td>{route.requests}</td>
                      <td>{ms(route.p50Ms)}</td>
                      <td className={route.p95Ms >= (health?.umbrales.p95LentoMs ?? Infinity) ? 'is-warn' : undefined}>{ms(route.p95Ms)}</td>
                      <td>{ms(route.maxMs)}</td>
                      <td className={route.serverErrors > 0 ? 'is-warn' : undefined}>{route.serverErrors}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {health && (
            <p className="admin-muted admin-thresholds">
              Umbrales: lento si una revisión tarda {health.umbrales.latenciaLentaMs} ms o más, si el p95 llega a{' '}
              {health.umbrales.p95LentoMs} ms, si la CPU supera el {health.umbrales.cpuAlertaPercent ?? 70} % o si más del{' '}
              {Math.round(health.umbrales.erroresAlerta * 100)} % de las peticiones falla.
            </p>
          )}
        </section>
      )}
    </div>
  )
}

function ServiceCard({
  service,
  restarting,
  onRestart,
}: {
  service: ServiceHealth
  restarting?: boolean
  onRestart: () => void
}) {
  const Icon = STATE_ICON[service.estado]
  const ServiceIcon = { ia: Bot, api: KeyRound, base: Database, consola: Terminal }[service.clave]
  const facts = serviceFacts(service)
  const puedeReiniciarse = ['base', 'ia', 'api'].includes(service.clave)
  const esCaido = service.estado === 'CAIDO'

  return (
    <li className={`admin-service admin-service--${service.estado.toLowerCase()}`}>
      <div className="admin-service-head">
        <h3><ServiceIcon size={22}/> {service.nombre}</h3>
        <span className="admin-service-state">
          <Icon size={18} aria-hidden="true" />
          {STATE_TEXT[service.estado]}
        </span>
      </div>
      {service.latenciaMs !== null && service.estado !== 'CAIDO' && (
        <p className="admin-service-latency">{ms(service.latenciaMs)}<span> en responder</span></p>
      )}
      {typeof service.detalle.error === 'string' && (
        <p className="admin-service-error">{service.detalle.error}</p>
      )}
      {facts.length > 0 && (
        <dl className="admin-facts">
          {facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
          {typeof service.detalle.segundosActiva === 'number' && service.clave === 'consola' && (
            <div><dt>Encendida</dt><dd>Hace {uptime(service.detalle.segundosActiva)}</dd></div>
          )}
        </dl>
      )}

      {service.clave === 'api' && service.estado === 'SIN_CONFIGURAR' && (
        <details className="health-token-help">
          <summary>Configurar token</summary>
          <p>
            Define <code>RUPI_MONITOR_TOKEN</code> con el mismo valor en el entorno de Spring Boot y Django. Reinicia ambos servicios para aplicar la configuración.
          </p>
        </details>
      )}
      {puedeReiniciarse ? (
        <button
          type="button"
          className={`admin-btn admin-btn--mini-restart ${esCaido ? 'admin-btn--mini-danger' : 'admin-btn--quiet'}`}
          onClick={onRestart}
          disabled={restarting}
        >
          <RotateCcw size={14} className={restarting ? 'admin-spin' : undefined} aria-hidden="true" />
          {restarting
            ? 'Reiniciando…'
            : esCaido
            ? 'Reiniciar de emergencia'
            : 'Reiniciar servicio'}
        </button>
      ) : (
        <p className="health-service-foot">
          <Terminal size={14} aria-hidden="true" />
          Consola activa en este servidor
        </p>
      )}
    </li>
  )
}
