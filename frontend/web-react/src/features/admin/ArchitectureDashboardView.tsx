import { type CSSProperties } from 'react'
import {
  CheckCircle2,
  Clock,
  Database,
  Pause,
  Play,
  RefreshCw,
  Server,
  Smartphone,
  Sparkles,
} from 'lucide-react'
import {
  formatDateTime,
  type TimeSeriesPoint,
} from '../../services/adminApi'
import { useArchitectureDashboard } from './useArchitectureDashboard'
import './ArchitectureDashboardView.css'

interface Props {
  onSessionLost: (message: string) => void
}

export function ArchitectureDashboardView({ onSessionLost }: Props) {
  const {
    data,
    error,
    refreshInterval,
    setRefreshInterval,
    timeWindow,
    setTimeWindow,
    checking,
    activePointIndex,
    setActivePointIndex,
    resumen,
    serie,
    refreshNow,
  } = useArchitectureDashboard({ onSessionLost })

  const refreshOptions = [
    { value: 5000, label: '5s', title: 'Actualizar cada 5 segundos' },
    { value: 15000, label: '15s', title: 'Actualizar cada 15 segundos' },
    { value: 30000, label: '30s', title: 'Actualizar cada 30 segundos' },
  ] as const
  const refreshIndex = refreshInterval === 0 ? 3 : Math.max(0, refreshOptions.findIndex(opt => opt.value === refreshInterval))

  return (
    <section className="admin-card admin-architecture-dashboard" aria-labelledby="admin-arch-title">
      {/* Encabezado Principal y Controles de Tiempo Real (HU-48) */}
      <div className="admin-section-head">
        <div>
          <div className="uptime-title-row">
            <h1 id="admin-arch-title">Tablero de Arquitectura y Uptime</h1>
            <span className={`admin-live-badge ${refreshInterval === 0 ? 'is-paused' : ''}`}>
              <span className="admin-live-dot" />
              {refreshInterval === 0 ? 'Pausado' : 'En vivo'}
            </span>
          </div>
          <p className="admin-muted">
            {data ? `Actualizado ${formatDateTime(data.revisadoEn)}` : 'Conectando con el servidor…'}
            {' · '}Monitoreo constante de calidad técnica y fluidez escolar en aulas y tabletas.
          </p>
        </div>

        <div className="admin-actions admin-arch-controls">
          <div
            className="admin-pill-selector"
            role="group"
            aria-label="Intervalo de actualización"
            data-switch="true"
            style={{ '--pill-count': 4, '--pill-i': refreshIndex } as CSSProperties}
          >
            {refreshOptions.map(opt => (
              <button
                key={opt.value}
                type="button"
                className={`admin-pill-btn ${refreshInterval === opt.value ? 'is-active' : ''}`}
                onClick={() => setRefreshInterval(opt.value)}
                title={opt.title}
              >
                {opt.label}
              </button>
            ))}
            <button
              type="button"
              className={`admin-pill-btn ${refreshInterval === 0 ? 'is-active' : ''}`}
              onClick={() => setRefreshInterval(v => (v === 0 ? 15000 : 0))}
              title={refreshInterval === 0 ? 'Reanudar actualización' : 'Pausar actualización'}
              aria-label={refreshInterval === 0 ? 'Reanudar actualización' : 'Pausar actualización'}
            >
              {refreshInterval === 0 ? <Play size={14} aria-hidden="true" /> : <Pause size={14} aria-hidden="true" />}
            </button>
          </div>

          <button
            type="button"
            className="admin-btn admin-btn--sky"
            onClick={refreshNow}
            disabled={checking}
          >
            <RefreshCw size={17} className={checking ? 'admin-spin' : undefined} aria-hidden="true" />
            {checking ? 'Actualizando…' : 'Actualizar ahora'}
          </button>
        </div>
      </div>

      {error && <p className="admin-feedback admin-feedback--error" role="alert">{error}</p>}

      {data && resumen && <div className="uptime-layout">
        <div className="uptime-column">
          <section className="uptime-panel">
            <div className="admin-section-head">
              <h2>Métricas de fluidez y uptime ({timeWindow === '24h' ? '24 h' : '7 días'})</h2>
              <div className="admin-actions">
                <div
                  className="admin-pill-selector admin-pill-selector--wide"
                  data-switch="true"
                  style={{ '--pill-count': 2, '--pill-i': timeWindow === '24h' ? 0 : 1 } as CSSProperties}
                >
                  <button
                    type="button"
                    className={`admin-pill-btn ${timeWindow === '24h' ? 'is-active' : ''}`}
                    onClick={() => setTimeWindow('24h')}
                  >
                    Últimas 24 horas
                  </button>
                  <button
                    type="button"
                    className={`admin-pill-btn ${timeWindow === '7d' ? 'is-active' : ''}`}
                    onClick={() => setTimeWindow('7d')}
                  >
                    Últimos 7 días
                  </button>
                </div>
              </div>
            </div>
            <span className="admin-chart-legend">
              <span className="admin-legend-dot admin-legend-dot--leaf" />
              Disponibilidad (%)
            </span>
            <div className="uptime-chart-stage" key={timeWindow}>
              <UptimeSvgChart
                points={serie}
                activeIndex={activePointIndex}
                onHoverPoint={setActivePointIndex}
              />
            </div>
            <div className="uptime-highlights">
              <div><CheckCircle2/><span><strong>Uptime 24 h</strong><small>{resumen.uptime24h.toFixed(2)}% · {resumen.slaCalidad} · {resumen.tiempoCaidaTexto24h} caída</small></span></div>
              <div><Clock/><span><strong>Disponibilidad histórica</strong><small>7d: {resumen.uptime7d.toFixed(2)}% · 30d: {resumen.uptime30d.toFixed(2)}% · SLA ≥&nbsp;99%</small></span></div>
            </div>
          </section>
        </div>
        <div className="uptime-column">
          <section className="uptime-panel"><div className="admin-section-head"><h2>Servidor principal</h2><span className="uptime-status"><i className={`admin-server-dot admin-server-dot--${resumen.estadoServidor.toLowerCase()}`}/>{resumen.estadoServidor}</span></div>
            <p>Latencia promedio: <strong>{resumen.latenciaPromedioMs} ms</strong></p>
          </section>
          <section className="uptime-panel"><h2>Incidentes y errores (24 h)</h2>
            <strong className="uptime-count">{resumen.errores24h}</strong>
            <p>{resumen.incidentesAbiertos} incidentes abiertos · {resumen.totalErroresReportados} errores históricos</p>
            <details><summary>Ver frecuencia de errores ({timeWindow})</summary>
              <ErrorsBarChart
                points={serie}
                activeIndex={activePointIndex}
                onHoverPoint={setActivePointIndex}
              />
            </details>
          </section>
          <section className="uptime-panel uptime-panel--fill"><h2>Errores por subsistema</h2>
            <div className="uptime-systems-list">
              {data.desgloseErrores.map(cat => <details className="uptime-system" key={cat.categoria}>
                <summary><CategoryIcon name={cat.categoria}/><strong>{cat.categoria}</strong><small>{cat.cantidad} errores · {cat.porcentaje}%</small></summary>
                <p>{cat.descripcion}</p>
              </details>)}
            </div>
          </section>
        </div>
        <section className="uptime-panel uptime-outages">
          <div className="admin-section-head"><h2>Historial de caídas</h2><small>{data.historialCaidas.length} eventos registrados</small></div>
          {data.historialCaidas.length === 0 ? (
            <div className="admin-alert-empty" role="status">
              <CheckCircle2 size={24} aria-hidden="true" />
              <div>
                <strong>Servidor principal sin caídas registradas</strong>
                <p>No se han presentado interrupciones operativas en la infraestructura de las escuelas.</p>
              </div>
            </div>
          ) : (
            <div className="admin-incident-table-wrap">
              <table className="admin-matrix">
                <thead>
                  <tr>
                    <th scope="col">Tipo</th>
                    <th scope="col">Inicio</th>
                    <th scope="col">Duración</th>
                    <th scope="col">Motivo Técnico</th>
                  </tr>
                </thead>
                <tbody>
                  {data.historialCaidas.map(outage => (
                    <tr key={outage.id}>
                      <td>
                        <span
                          className={`admin-incident-badge ${
                            outage.tipoEvento === 'CAIDA'
                              ? 'admin-incident-badge--critica'
                              : 'admin-incident-badge--alta'
                          }`}
                        >
                          {outage.tipoEvento}
                        </span>
                      </td>
                      <td>{formatDateTime(outage.iniciadoEn)}</td>
                      <td>
                        <strong style={{ color: 'var(--adm-forest)' }}>{outage.duracionTexto}</strong>
                      </td>
                      <td>
                        <details><summary>{outage.motivo}</summary>
                          <p>{outage.servidor} · {outage.restablecidoEn ? formatDateTime(outage.restablecidoEn) : 'En curso'}</p>
                          <p>{outage.impactoColegios}</p>{outage.codigoError && <code>{outage.codigoError}</code>}
                        </details>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>}
    </section>
  )
}

function CategoryIcon({ name }: { name: string }) {
  if (name.includes('API')) return <Server size={16} color="var(--adm-orange)" />
  if (name.includes('Base')) return <Database size={16} color="var(--adm-forest)" />
  if (name.includes('Inteligencia')) return <Sparkles size={16} color="var(--adm-sun-dark)" />
  return <Smartphone size={16} color="var(--adm-sky)" />
}

/**
 * Gráfico SVG interactivo de curva de Uptime (Disponibilidad).
 * Hecho con precisión matemática, responsivo y sin dependencias externas pesadas.
 */
function UptimeSvgChart({
  points,
  activeIndex,
  onHoverPoint,
}: {
  points: TimeSeriesPoint[]
  activeIndex: number | null
  onHoverPoint: (idx: number | null) => void
}) {
  if (!points || points.length === 0) {
    return <div className="admin-chart-empty">Sin datos suficientes para graficar.</div>
  }

  // Asegura geometría y trazado válidos incluso con un solo punto registrado
  const chartPoints = points.length === 1 ? [points[0], points[0]] : points

  const width = 500
  const height = 204
  const paddingX = 40
  const paddingY = 14
  const chartW = width - paddingX * 2
  const chartH = height - paddingY * 2 - 12

  // Escala Y de 90 % a 100 % (o mínimo si hay caída mayor)
  const minUptime = Math.min(90.0, ...chartPoints.map(p => p.uptimePercent))
  const maxUptime = 100.0

  const getX = (i: number) => paddingX + (i / Math.max(1, chartPoints.length - 1)) * chartW
  const getY = (val: number) => {
    const ratio = (val - minUptime) / Math.max(0.1, maxUptime - minUptime)
    return paddingY + (1 - ratio) * chartH
  }

  const polyPoints = chartPoints.map((p, i) => `${getX(i)},${getY(p.uptimePercent)}`).join(' ')
  const areaPoints = `${getX(0)},${paddingY + chartH} ${polyPoints} ${getX(chartPoints.length - 1)},${paddingY + chartH}`

  const selected = Math.min(activeIndex ?? points.length - 1, points.length - 1)
  const activePoint = points[selected]

  return (
    <div
      className="admin-svg-wrapper uptime-explorer"
      onPointerLeave={() => onHoverPoint(null)}
    >
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="admin-chart-svg"
        preserveAspectRatio="xMidYMid meet"

      >
        <defs>
          <linearGradient id="uptimeGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#31724b" stopOpacity="0.25" />
            <stop offset="100%" stopColor="#31724b" stopOpacity="0.02" />
          </linearGradient>
        </defs>

        {/* Líneas guía horizontales (100%, 98%, 95%) */}
        {[100, 98, 95].map(tickVal => {
          if (tickVal < minUptime) return null
          const y = getY(tickVal)
          return (
            <g key={tickVal}>
              <line
                x1={paddingX}
                y1={y}
                x2={width - paddingX}
                y2={y}
                stroke="var(--adm-line)"
                strokeDasharray="4 4"
                strokeWidth="1"
              />
              <text
                x={paddingX - 6}
                y={y + 4}
                textAnchor="end"
                fontSize="10"
                fill="var(--adm-muted)"
                fontWeight="700"
              >
                {tickVal}%
              </text>
            </g>
          )
        })}

        {/* Área rellena bajo la curva */}
        <polygon points={areaPoints} fill="url(#uptimeGrad)" />

        {/* Línea poligonal principal */}
        <polyline
          points={polyPoints}
          fill="none"
          stroke="var(--adm-leaf)"
          strokeWidth="3"
          strokeLinecap="round"
          strokeLinejoin="round"
        />

        {/* Puntos interactivos con hover */}
        {points.map((p, i) => {
          const cx = getX(i)
          const cy = getY(p.uptimePercent)
          const isSelected = selected === i
          return (
            <g key={p.timestamp || i} onPointerEnter={() => onHoverPoint(i)} onClick={() => onHoverPoint(i)}>
              <circle cx={cx} cy={cy} r={11} fill="transparent" />
              <circle
                cx={cx}
                cy={cy}
                r={isSelected ? 6 : 4}
                fill={isSelected ? '#fff' : 'var(--adm-leaf)'}
                stroke="var(--adm-leaf)"
                strokeWidth={isSelected ? 3 : 2}
                style={{ cursor: 'pointer', transition: 'all 0.15s ease' }}
              />
              {/* Etiqueta X cada ciertos puntos para no saturar */}
              {i % Math.ceil(points.length / 6) === 0 && (
                <text
                  x={cx}
                  y={height - 6}
                  textAnchor="middle"
                  fontSize="10"
                  fill="var(--adm-muted)"
                  fontWeight="700"
                >
                  {p.etiqueta}
                </text>
              )}
            </g>
          )
        })}
      </svg>

      {/* Tooltip flotante al pasar el mouse */}
      {activePoint && activeIndex !== null && (
        <div
          className="admin-chart-tooltip"
          style={{
            left: `${(getX(activeIndex) / width) * 100}%`,
            top: `${(getY(activePoint.uptimePercent) / height) * 100}%`,
          }}
        >
          <strong>{activePoint.etiqueta}</strong>
          <div>Uptime: {activePoint.uptimePercent}%</div>
          <div>Latencia: {activePoint.latenciaMs} ms</div>
          {activePoint.errores > 0 && <div style={{ color: '#ff9b85' }}>Errores: {activePoint.errores}</div>}
        </div>
      )}
      <div className="uptime-reading">
        <strong>{activePoint.etiqueta}</strong>
        <span>Disponibilidad: {activePoint.uptimePercent}%</span>
        <span>Latencia: {activePoint.latenciaMs} ms</span>
        <span>Errores: {activePoint.errores}</span>
      </div>
    </div>
  )
}

/**
 * Gráfico SVG de barras de conteo de errores por intervalo.
 */
function ErrorsBarChart({
  points,
  activeIndex,
  onHoverPoint,
}: {
  points: TimeSeriesPoint[]
  activeIndex: number | null
  onHoverPoint: (idx: number | null) => void
}) {
  if (!points || points.length === 0) {
    return <div className="admin-chart-empty">Sin datos de errores suficientes.</div>
  }

  const width = 600
  const height = 220
  const paddingX = 40
  const paddingY = 24
  const chartW = width - paddingX * 2
  const chartH = height - paddingY * 2

  const maxErrors = Math.max(3, ...points.map(p => p.errores))
  const barWidth = Math.max(6, Math.min(22, (chartW / points.length) * 0.65))

  return (
    <div className="admin-svg-wrapper">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="admin-chart-svg"
        preserveAspectRatio="none"
        onMouseLeave={() => onHoverPoint(null)}
      >
        {/* Guías horizontales de errores */}
        {[0, Math.ceil(maxErrors / 2), maxErrors].map(tickVal => {
          const y = height - paddingY - (tickVal / maxErrors) * chartH
          return (
            <g key={tickVal}>
              <line
                x1={paddingX}
                y1={y}
                x2={width - paddingX}
                y2={y}
                stroke="var(--adm-line)"
                strokeDasharray="4 4"
                strokeWidth="1"
              />
              <text
                x={paddingX - 6}
                y={y + 4}
                textAnchor="end"
                fontSize="10"
                fill="var(--adm-muted)"
                fontWeight="700"
              >
                {tickVal}
              </text>
            </g>
          )
        })}

        {/* Barras de errores con volumen físico */}
        {points.map((p, i) => {
          const cx = paddingX + (i / Math.max(1, points.length - 1)) * chartW
          const barHeight = Math.max(p.errores > 0 ? 8 : 2, (p.errores / maxErrors) * chartH)
          const y = height - paddingY - barHeight
          const isSelected = activeIndex === i
          const hasError = p.errores > 0

          return (
            <g key={p.timestamp || i} onMouseEnter={() => onHoverPoint(i)}>
              <rect
                x={cx - barWidth / 2}
                y={y}
                width={barWidth}
                height={barHeight}
                rx={4}
                fill={hasError ? 'var(--adm-orange)' : 'var(--adm-leaf)'}
                opacity={isSelected ? 1 : hasError ? 0.9 : 0.45}
                stroke={hasError ? '#b8381c' : '#235838'}
                strokeWidth={isSelected ? 2 : 1}
                style={{ cursor: 'pointer', transition: 'all 0.15s ease' }}
              />
              {i % Math.ceil(points.length / 6) === 0 && (
                <text
                  x={cx}
                  y={height - 6}
                  textAnchor="middle"
                  fontSize="10"
                  fill="var(--adm-muted)"
                  fontWeight="700"
                >
                  {p.etiqueta}
                </text>
              )}
            </g>
          )
        })}
      </svg>
    </div>
  )
}