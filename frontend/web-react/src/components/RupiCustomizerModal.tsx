import React, { useState, useEffect, useRef } from 'react'
import { friendlyErrorMessage } from '../services/http'
import {
  X,
  Sparkles,
  Award,
  Check,
  Lock,
  Shirt,
  RotateCcw,
  Star,
} from 'lucide-react'
import {
  fetchWardrobe,
  unlockAccessory,
  equipAccessory,
  type AccessoryItem,
} from '../services/accessoriesApi'
import { RupiCharacter, type EquippedAccessories } from './RupiCharacter'
import { equippedFromItems, isPreviewEmpty, resetPreview, tryOnPreview } from './wardrobePreview'
import './RupiCustomizerModal.css'

interface Props {
  isOpen: boolean
  onClose: () => void
  onEquippedChange?: (equipped: EquippedAccessories) => void
}

type FilterCategory = 'TODOS' | 'SOMBRERO' | 'VESTIMENTA' | 'FONDO' | 'SKIN'

const WARDROBE_ERROR = 'No pudimos cargar el armario de Rupi. Revisa tu conexión e inténtalo de nuevo.'

export const RupiCustomizerModal: React.FC<Props> = ({
  isOpen,
  onClose,
  onEquippedChange,
}) => {
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [successMsg, setSuccessMsg] = useState<string | null>(null)
  const [totalXp, setTotalXp] = useState(0)
  const [items, setItems] = useState<AccessoryItem[]>([])
  const [filter, setFilter] = useState<FilterCategory>('TODOS')
  const [actionBusy, setActionBusy] = useState<string | null>(null)

  // Vista previa interactiva de accesorios
  const [previewAccessories, setPreviewAccessories] = useState<EquippedAccessories>({})
  // Aviso para lectores de pantalla al restablecer el probador.
  const [previewNote, setPreviewNote] = useState('')

  // Volver a pedir el armario sin recargar la página (botón Reintentar).
  const [reloadKey, setReloadKey] = useState(0)
  // La función del padre se guarda en una ref: el Perfil la pasa nueva en cada render y, como dependencia del
  // efecto, cada aviso al padre volvía a pedir el armario y a avisar otra vez (otra cadena de peticiones sin fin).
  const onEquippedChangeRef = useRef(onEquippedChange)
  useEffect(() => {
    onEquippedChangeRef.current = onEquippedChange
  }, [onEquippedChange])

  const refreshWardrobe = async () => {
    try {
      const data = await fetchWardrobe()
      setTotalXp(data.totalXp)
      setItems(data.items)
      setError(null)
    } catch (err: unknown) {
      setError(friendlyErrorMessage(err, WARDROBE_ERROR))
    }
  }

  useEffect(() => {
    if (!isOpen) return
    const controller = new AbortController()
    fetchWardrobe(controller.signal)
      .then((data) => {
        setTotalXp(data.totalXp)
        setItems(data.items)
        // Un fallo anterior ya no aplica: antes el aviso quedaba encima del armario ya cargado.
        setError(null)

        // Inicializar accesorios equipados guardados
        const initialEquipped = equippedFromItems(data.items)
        setPreviewAccessories(initialEquipped)
        onEquippedChangeRef.current?.(initialEquipped)
      })
      .catch((err: unknown) => {
        // Cerrar el modal cancela la carga: no es un error que mostrar.
        if (controller.signal.aborted) return
        setError(friendlyErrorMessage(err, WARDROBE_ERROR))
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [isOpen, reloadKey])

  const retryWardrobe = () => {
    setError(null)
    setLoading(true)
    setReloadKey((key) => key + 1)
  }

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen) onClose()
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [isOpen, onClose])

  if (!isOpen) return null

  const handleUnlock = async (item: AccessoryItem) => {
    try {
      setActionBusy(item.codigo)
      setError(null)
      setSuccessMsg(null)
      await unlockAccessory(item.codigo)
      setSuccessMsg(`¡Desbloqueaste "${item.nombre}" con éxito!`)
      await refreshWardrobe()
    } catch (err: unknown) {
      setError(friendlyErrorMessage(err, 'No se pudo desbloquear el accesorio.'))
    } finally {
      setActionBusy(null)
    }
  }

  const handleToggleEquip = async (item: AccessoryItem) => {
    try {
      setActionBusy(item.codigo)
      setError(null)
      setSuccessMsg(null)
      const shouldEquip = !item.equipado
      await equipAccessory(item.codigo, shouldEquip)

      // Actualizar vista previa
      setPreviewAccessories((prev) => {
        const next = { ...prev }
        if (item.tipo === 'SOMBRERO') next.sombrero = shouldEquip ? item.codigo : null
        if (item.tipo === 'VESTIMENTA') next.vestimenta = shouldEquip ? item.codigo : null
        if (item.tipo === 'FONDO') next.fondo = shouldEquip ? item.codigo : null
        if (item.tipo === 'SKIN') next.skin = shouldEquip ? item.codigo : null
        onEquippedChangeRef.current?.(next)
        return next
      })

      await refreshWardrobe()
    } catch (err: unknown) {
      setError(friendlyErrorMessage(err, 'No se pudo equipar el accesorio.'))
    } finally {
      setActionBusy(null)
    }
  }

  const handlePreviewTryOn = (item: AccessoryItem) => {
    setPreviewNote('')
    setPreviewAccessories((prev) => tryOnPreview(prev, item))
  }

  // «Restablecer»: Rupi queda sin ningún accesorio en la vista previa. No desequipa ni borra compras:
  // lo guardado sigue marcado como «Equipado» y se conserva al cerrar con la X, Escape o un clic fuera.
  const handleResetPreview = () => {
    setPreviewAccessories(resetPreview())
    setPreviewNote('Vista previa restablecida: Rupi está sin accesorios.')
  }
  const previewEmpty = isPreviewEmpty(previewAccessories)

  const handleSaveWardrobe = async () => {
    if (actionBusy) return
    try {
      setActionBusy('SAVE_ALL')
      setError(null)
      const slots: Array<{ key: 'sombrero' | 'vestimenta' | 'fondo'; tipo: AccessoryItem['tipo'] }> = [
        { key: 'sombrero', tipo: 'SOMBRERO' },
        { key: 'vestimenta', tipo: 'VESTIMENTA' },
        { key: 'fondo', tipo: 'FONDO' },
      ]
      const nextEquipped: EquippedAccessories = {
        sombrero: previewAccessories.sombrero ?? null,
        vestimenta: previewAccessories.vestimenta ?? null,
        fondo: previewAccessories.fondo ?? null,
      }
      for (const slot of slots) {
        const currentEquipped = items.find((i) => i.tipo === slot.tipo && i.equipado)
        const targetCode = previewAccessories[slot.key] ?? null
        const targetItem = targetCode ? items.find((i) => i.codigo === targetCode) : null

        if (targetItem && !targetItem.desbloqueado) {
          // Si solo estaba probando un accesorio bloqueado, conservar lo equipado actualmente
          nextEquipped[slot.key] = currentEquipped?.codigo ?? null
          continue
        }
        if (targetCode && currentEquipped?.codigo !== targetCode) {
          await equipAccessory(targetCode, true)
        } else if (!targetCode && currentEquipped) {
          await equipAccessory(currentEquipped.codigo, false)
        }
      }
      onEquippedChangeRef.current?.(nextEquipped)
      onClose()
    } catch (err: unknown) {
      setError(friendlyErrorMessage(err, 'No se pudieron guardar los cambios.'))
    } finally {
      setActionBusy(null)
    }
  }

  const filteredItems = items.filter((item) => {
    if (filter === 'TODOS') return true
    return item.tipo === filter
  })

  return (
    <div
      className="customizer-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="customizer-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose()
      }}
    >
      <div className="customizer-modal-box">
        {/* Encabezado */}
        <header className="customizer-header">
          <div className="customizer-title-group">
            <span className="customizer-icon-badge" aria-hidden="true">
              <Shirt size={22} />
            </span>
            <div>
              <h2 id="customizer-title" className="customizer-title">
                Tienda y Armario de Rupi
              </h2>
              <p className="customizer-subtitle">
                Usa tus puntos de experiencia (XP) para desbloquear accesorios y vestir a tu compañero.
              </p>
            </div>
          </div>

          <div className="customizer-header-right">
            <div className="customizer-xp-pill" title="Tus puntos de experiencia acumulados">
              <Star size={16} className="star-icon" fill="#ffd26a" stroke="#d49a24" aria-hidden="true" />
              <span><strong>{totalXp}</strong> XP</span>
            </div>
            <button
              type="button"
              className="customizer-close-btn"
              onClick={onClose}
              title="Cerrar tienda (Esc)"
              aria-label="Cerrar tienda de accesorios"
            >
              <X size={20} />
            </button>
          </div>
        </header>

        {/* Mensajes de estado */}
        {error && (
          <div className="customizer-banner error connection-error" role="alert">
            <span>{error}</span>
            <button type="button" className="status-action-btn" onClick={retryWardrobe} disabled={loading}>
              <RotateCcw size={16} aria-hidden="true" />
              <span>Reintentar</span>
            </button>
          </div>
        )}
        {successMsg && (
          <div className="customizer-banner success" role="status">
            <Check size={16} />
            <span>{successMsg}</span>
          </div>
        )}

        {/* Contenido principal dividido: Vista previa interactiva (izquierda) y Tienda (derecha) */}
        <div className="customizer-body">
          {/* Columna Izquierda: Probador en vivo de Rupi */}
          <aside className="customizer-preview-col">
            <div className="customizer-avatar-stage">
              <RupiCharacter
                mood="cheering"
                accessories={previewAccessories}
                className="customizer-stage-rupi"
              />
            </div>

            <div className="customizer-stage-info">
              <button
                type="button"
                className="stage-reset-btn"
                onClick={handleResetPreview}
                disabled={previewEmpty}
                aria-label="Restablecer: quitar todos los accesorios de la vista previa de Rupi"
                title={previewEmpty ? 'Rupi ya está sin accesorios en la vista previa' : 'Quitar todos los accesorios de la vista previa'}
              >
                <span>Restablecer</span>
              </button>
              <button
                type="button"
                className="customizer-save-btn"
                onClick={handleSaveWardrobe}
                disabled={actionBusy !== null}
              >
                <span>{actionBusy === 'SAVE_ALL' ? 'Guardando…' : 'Guardar'}</span>
              </button>
              <p className="route-stage-status" role="status" aria-live="polite">{previewNote}</p>
            </div>
          </aside>

          {/* Columna Derecha: Catálogo de Accesorios */}
          <section className="customizer-catalog-col">
            {/* Pestañas de categoría */}
            <div className="customizer-tabs" role="tablist" aria-label="Categorías de accesorios">
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'TODOS'}
                className={`customizer-tab ${filter === 'TODOS' ? 'active' : ''}`}
                onClick={() => setFilter('TODOS')}
              >
                Todos ({items.length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'SOMBRERO'}
                className={`customizer-tab ${filter === 'SOMBRERO' ? 'active' : ''}`}
                onClick={() => setFilter('SOMBRERO')}
              >
                Sombreros ({items.filter((i) => i.tipo === 'SOMBRERO').length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'VESTIMENTA'}
                className={`customizer-tab ${filter === 'VESTIMENTA' ? 'active' : ''}`}
                onClick={() => setFilter('VESTIMENTA')}
              >
                Vestimentas ({items.filter((i) => i.tipo === 'VESTIMENTA').length})
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={filter === 'FONDO'}
                className={`customizer-tab ${filter === 'FONDO' ? 'active' : ''}`}
                onClick={() => setFilter('FONDO')}
              >
                Efectos ({items.filter((i) => i.tipo === 'FONDO').length})
              </button>
              {items.some((i) => i.tipo === 'SKIN') && (
                <button
                  type="button"
                  role="tab"
                  aria-selected={filter === 'SKIN'}
                  className={`customizer-tab ${filter === 'SKIN' ? 'active' : ''}`}
                  onClick={() => setFilter('SKIN')}
                >
                  Skins ({items.filter((i) => i.tipo === 'SKIN').length})
                </button>
              )}
            </div>

            {/* Cuadrícula de tarjetas */}
            {loading ? (
              <div className="customizer-loading">
                <span>Cargando armario de accesorios…</span>
              </div>
            ) : (
              <div key={filter} className="customizer-grid">
                {filteredItems.map((item) => {
                  const isBusy = actionBusy === item.codigo
                  const isEquipped = item.equipado
                  const isUnlocked = item.desbloqueado
                  const canAfford = totalXp >= item.costoExperiencia

                  return (
                    <article
                      key={item.codigo}
                      className={`accessory-card ${isEquipped ? 'is-equipped' : ''} ${!isUnlocked ? 'is-locked' : ''}`}
                      onClick={() => handlePreviewTryOn(item)}
                      title="Haz clic para probarlo en Rupi"
                    >
                      <div className="accessory-card-header">
                        <span className="accessory-type-badge">
                          {item.tipo === 'SOMBRERO' ? 'Sombrero' : item.tipo === 'VESTIMENTA' ? 'Ropa' : item.tipo === 'SKIN' ? 'Skin' : 'Efecto'}
                        </span>
                        <span className={`accessory-cost-badge ${item.soloEvento ? 'event' : item.costoExperiencia === 0 ? 'free' : ''}`}>
                          {item.soloEvento ? (
                            item.desbloqueado ? 'Ganado en evento' : 'Evento'
                          ) : item.costoExperiencia === 0 ? (
                            'Gratis'
                          ) : (
                            <>
                              <Star size={12} fill="#ffd26a" stroke="#d49a24" />
                              <span>{item.costoExperiencia} XP</span>
                            </>
                          )}
                        </span>
                      </div>

                      <div className="accessory-card-body">
                        <h4 className="accessory-card-title">{item.nombre}</h4>
                        <p className="accessory-card-desc">{item.descripcion}</p>
                      </div>

                      <div className="accessory-card-actions" onClick={(e) => e.stopPropagation()}>
                        {isEquipped ? (
                          <button
                            type="button"
                            className="acc-btn equipped"
                            disabled={isBusy}
                            onClick={() => handleToggleEquip(item)}
                          >
                            <Check size={14} />
                            <span>Equipado</span>
                          </button>
                        ) : isUnlocked ? (
                          <button
                            type="button"
                            className="acc-btn equip"
                            disabled={isBusy}
                            onClick={() => handleToggleEquip(item)}
                          >
                            <span>Equipar</span>
                          </button>
                        ) : item.soloEvento ? (
                          <button type="button" className="acc-btn locked" disabled>
                            <Lock size={13} />
                            <span>Gánala en el evento</span>
                          </button>
                        ) : canAfford ? (
                          <button
                            type="button"
                            className="acc-btn unlock"
                            disabled={isBusy}
                            onClick={() => handleUnlock(item)}
                          >
                            <Sparkles size={14} />
                            <span>Desbloquear</span>
                          </button>
                        ) : (
                          <button type="button" className="acc-btn locked" disabled>
                            <Lock size={13} />
                            <span>Faltan {item.costoExperiencia - totalXp} XP</span>
                          </button>
                        )}
                      </div>
                    </article>
                  )
                })}
              </div>
            )}
          </section>
        </div>

        {/* Pie del modal */}
        <footer className="customizer-footer">
          <div className="customizer-footer-tip">
            <Award size={16} className="tip-icon" aria-hidden="true" />
            <span title="Tip escolar: Cada parada completada en tus rutas didácticas te otorga +50 XP. ¡Supera tus retos diarios para desbloquear todos los atuendos!">
              <strong>Tip escolar:</strong> Cada parada completada en tus rutas didácticas te otorga <strong>+50 XP</strong>. ¡Supera tus retos diarios para desbloquear todos los atuendos!
            </span>
          </div>
        </footer>
      </div>
    </div>
  )
}
