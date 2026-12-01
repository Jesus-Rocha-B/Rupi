import React, { useState, useRef, useEffect } from 'react'
import { X, Send, Volume2, Loader2, RotateCcw, Footprints, BookOpenCheck } from 'lucide-react'
import { askRupiTutor, fetchTutorConsent, fetchTutorSupport, type ChatMessage, type TutorConsent, type TutorSupport } from '../services/aiApi'
import { RupiCharacter, type EquippedAccessories } from './RupiCharacter'
import { speakText } from '../utils/speech'
import './RupiTutorChat.css'

interface Props {
  roadmapId?: string
  roadmapTitle?: string
  roadmapDescription?: string
  stopsSummary?: string
  currentGrade?: string
  currentSubject?: string
  stopTitle?: string
  lessonContent?: string
  accessories?: EquippedAccessories
}

/**
 * Parsea y formatea texto markdown seguro a componentes React:
 * - **palabra** o __palabra__ -> <strong>
 * - *palabra* -> <strong> (requisito explícito del usuario para negrilla)
 * - `código` -> <code>
 */
function renderInlineText(text: string): React.ReactNode[] {
  const regex = /(\*\*[^*]+\*\*|\*[^*\n]+\*|__[^_]+__|`[^`]+`)/g
  const parts = text.split(regex)

  return parts.map((part, idx) => {
    if (!part) return null

    // Negrita doble asterisco **palabra**
    if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
      return (
        <strong key={idx} className="rupi-chat-strong">
          {part.slice(2, -2)}
        </strong>
      )
    }

    // Negrita guión bajo __palabra__
    if (part.startsWith('__') && part.endsWith('__') && part.length > 4) {
      return (
        <strong key={idx} className="rupi-chat-strong">
          {part.slice(2, -2)}
        </strong>
      )
    }

    // Negrita/énfasis un asterisco *palabra*
    if (part.startsWith('*') && part.endsWith('*') && part.length > 2) {
      return (
        <strong key={idx} className="rupi-chat-strong">
          {part.slice(1, -1)}
        </strong>
      )
    }

    // Código en línea `codigo`
    if (part.startsWith('`') && part.endsWith('`') && part.length > 2) {
      return (
        <code key={idx} className="rupi-chat-code">
          {part.slice(1, -1)}
        </code>
      )
    }

    return <span key={idx}>{part}</span>
  })
}

/**
 * Renderiza el mensaje formateando párrafos, listas con viñetas y palabras resaltadas.
 */
function renderFormattedMessage(content: string): React.ReactNode {
  const lines = content.split('\n')
  const blocks: React.ReactNode[] = []
  let currentList: { type: 'ul' | 'ol'; items: string[] } | null = null

  const flushList = () => {
    if (currentList) {
      if (currentList.type === 'ul') {
        blocks.push(
          <ul key={`ul-${blocks.length}`} className="rupi-chat-ul">
            {currentList.items.map((item, i) => (
              <li key={i}>{renderInlineText(item)}</li>
            ))}
          </ul>
        )
      } else {
        blocks.push(
          <ol key={`ol-${blocks.length}`} className="rupi-chat-ol">
            {currentList.items.map((item, i) => (
              <li key={i}>{renderInlineText(item)}</li>
            ))}
          </ol>
        )
      }
      currentList = null
    }
  }

  for (let i = 0; i < lines.length; i++) {
    const rawLine = lines[i]
    const trimmed = rawLine.trim()

    if (!trimmed) {
      flushList()
      continue
    }

    // Elemento de lista con viñeta: "- item" o "* item"
    const bulletMatch = trimmed.match(/^[-*•]\s+(.+)$/)
    if (bulletMatch) {
      if (!currentList || currentList.type !== 'ul') {
        flushList()
        currentList = { type: 'ul', items: [] }
      }
      currentList.items.push(bulletMatch[1])
      continue
    }

    // Elemento de lista numerada: "1. item"
    const numMatch = trimmed.match(/^\d+[.)]\s+(.+)$/)
    if (numMatch) {
      if (!currentList || currentList.type !== 'ol') {
        flushList()
        currentList = { type: 'ol', items: [] }
      }
      currentList.items.push(numMatch[1])
      continue
    }

    // Párrafo normal
    flushList()
    blocks.push(
      <p key={`p-${blocks.length}`} className="rupi-chat-paragraph">
        {renderInlineText(trimmed)}
      </p>
    )
  }

  flushList()
  return <div className="rupi-formatted-content">{blocks}</div>
}

function loadHistoryFromStorage(key: string, fallbackGreeting: ChatMessage): ChatMessage[] {
  try {
    const saved = localStorage.getItem(key)
    if (saved) {
      const parsed = JSON.parse(saved)
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed
      }
    }
  } catch {
    // Si falla JSON.parse, se retorna el saludo inicial
  }
  return [fallbackGreeting]
}

export function RupiTutorChat({
  roadmapId,
  roadmapTitle,
  roadmapDescription,
  stopsSummary,
  currentGrade,
  currentSubject,
  stopTitle,
  lessonContent,
  accessories,
}: Props) {
  const [isOpen, setIsOpen] = useState(false)
  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [hasUnread, setHasUnread] = useState(true)
  const messagesEndRef = useRef<HTMLDivElement>(null)

  // Clave única de almacenamiento persistente por roadmap
  const cleanId = roadmapId || (roadmapTitle ? roadmapTitle.toLowerCase().replace(/[^a-z0-9]+/g, '_') : 'general')
  const storageKey = `rupi_tutor_history_${cleanId}`

  const defaultGreeting: ChatMessage = {
    role: 'assistant',
    content: `¡Hola! Soy Rupi, tu tutor de esta ruta escolar. 🦜✨ ¿Tienes alguna duda sobre "${stopTitle || roadmapTitle || 'esta lección'}"? Pregúntame con confianza y te responderé guiándome en los materiales de tu ruta.`,
  }

  const [prevKey, setPrevKey] = useState(storageKey)
  const [messages, setMessages] = useState<ChatMessage[]>(() =>
    loadHistoryFromStorage(storageKey, defaultGreeting)
  )

  // Actualización limpia cuando el componente cambia de roadmap
  if (prevKey !== storageKey) {
    setPrevKey(storageKey)
    setMessages(loadHistoryFromStorage(storageKey, defaultGreeting))
  }

  // HU-15: el docente decide si Rupi guía con pistas o explica directo; se consulta al abrir el chat.
  const [support, setSupport] = useState<TutorSupport | null>(null)
  const [consent, setConsent] = useState<TutorConsent | null>(null)
  const routeForSupport = roadmapId && /^[0-9a-f-]{36}$/i.test(roadmapId) ? roadmapId : ''
  useEffect(() => {
    if (!isOpen) return
    const controller = new AbortController()
    fetchTutorConsent(controller.signal).then(setConsent).catch(() => {})
    if (routeForSupport) {
      fetchTutorSupport(routeForSupport, controller.signal).then(setSupport).catch(() => {})
    }
    return () => controller.abort()
  }, [isOpen, routeForSupport])
  const directMode = support?.mode === 'EXPLICACION_DIRECTA'
  const consentBlocked = consent !== null && !consent.granted

  // Guardar mensajes automáticamente en localStorage al recibir o enviar
  useEffect(() => {
    if (messages.length > 1) {
      try {
        localStorage.setItem(storageKey, JSON.stringify(messages))
      } catch (err) {
        console.warn('No se pudo guardar el historial del tutor Rupi:', err)
      }
    }
  }, [messages, storageKey])

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }

  useEffect(() => {
    if (isOpen) {
      scrollToBottom()
    }
  }, [isOpen, messages])

  const handleSend = async (textToSend?: string) => {
    const text = (textToSend || input).trim()
    if (!text || loading || consentBlocked) return

    const newMessages: ChatMessage[] = [...messages, { role: 'user', content: text }]
    setMessages(newMessages)
    setInput('')
    setLoading(true)

    try {
      const reply = await askRupiTutor(
        text,
        {
          roadmapTitle: roadmapTitle || 'Ruta Escolar',
          roadmapDescription: roadmapDescription || '',
          stopsSummary: stopsSummary || '',
          currentGrade: currentGrade || '',
          currentSubject: currentSubject || '',
          stopTitle: stopTitle || 'Parada Activa',
          lessonContent: lessonContent || '',
          assistanceMode: support?.mode ?? 'PISTAS_GUIADAS',
        },
        // El servicio usa los últimos mensajes; mandar toda la conversación guardada solo pesaba más.
        newMessages.slice(-20)
      )

      setMessages((prev) => [...prev, { role: 'assistant', content: reply }])
    } catch {
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          content: '¡Uy! Tuve un pequeño tropiezo de conexión con las montañas. Inténtalo de nuevo en un ratito, ¡no te desanimes! 🧗‍♂️',
        },
      ])
    } finally {
      setLoading(false)
    }
  }

  const handleResetChat = () => {
    try {
      localStorage.removeItem(storageKey)
    } catch {
      // Ignorar error al limpiar
    }
    setMessages([
      {
        role: 'assistant',
        content: `¡Conversación reiniciada! 🦜🌱 Soy Rupi, tu tutor de esta ruta. ¿Qué duda o curiosidad tienes sobre "${stopTitle || roadmapTitle || 'esta lección'}"?`,
      },
    ])
  }

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') {
      e.preventDefault()
      handleSend()
    }
  }

  return (
    <div className="rupi-tutor-container">
      {/* Botón flotante inferior derecho con la cara y ropa de Rupi */}
      {!isOpen && (
        <button
          type="button"
          className="rupi-tutor-bubble-btn"
          onClick={() => {
            setIsOpen(true)
            setHasUnread(false)
          }}
          aria-label="Abrir tutor de ayuda Rupi"
          title="¿Dudas con la lección? ¡Pregúntale a Rupi!"
        >
          <div className="rupi-bubble-avatar">
            <RupiCharacter mood="idle" accessories={accessories} />
          </div>
          <div className="rupi-bubble-label">
            <span>¿Dudas?</span>
            <strong>Pregúntale a Rupi</strong>
          </div>
          {hasUnread && <span className="rupi-unread-dot" aria-hidden="true" />}
        </button>
      )}

      {/* Ventana de chat desplegable */}
      {isOpen && (
        <div className="rupi-chat-card" role="dialog" aria-label="Tutor Virtual Rupi">
          {/* Cabecera limpia y cercana */}
          <div className="rupi-chat-header">
            <div className="rupi-chat-header-info">
              <div className="rupi-header-icon">
                <RupiCharacter mood="cheering" accessories={accessories} />
              </div>
              <div>
                <div className="rupi-header-title">
                  <strong>Rupi Tutor</strong>
                </div>
                <p className="rupi-header-sub">
                  {stopTitle ? `Parada: ${stopTitle}` : roadmapTitle || 'Acompañante escolar'}
                </p>
              </div>
            </div>

            <div className="rupi-header-actions">
              <button
                type="button"
                className="rupi-reset-chat-btn"
                onClick={handleResetChat}
                title="Reiniciar conversación de este roadmap (Nuevo chat)"
                aria-label="Nuevo chat"
              >
                <RotateCcw size={13} aria-hidden="true" />
                <span>Nuevo chat</span>
              </button>
              <button
                type="button"
                className="rupi-close-btn"
                onClick={() => setIsOpen(false)}
                aria-label="Cerrar chat"
              >
                <X size={20} />
              </button>
            </div>
          </div>

          {support && (
            <p className={`rupi-mode-note ${directMode ? 'is-direct' : ''}`} role="note">
              {directMode ? <BookOpenCheck size={16} aria-hidden="true" /> : <Footprints size={16} aria-hidden="true" />}
              <span>
                {directMode
                  ? 'Rupi te explica paso a paso y te muestra el resultado.'
                  : 'Rupi te da pistas para que tú encuentres la respuesta.'}
                {support.source === 'AULA' && support.classroomName && <small> Lo eligió tu docente para {support.classroomName}.</small>}
              </span>
            </p>
          )}

          {/* Lista de mensajes */}
          <div className="rupi-chat-messages">
            {messages.map((m, idx) => (
              <div key={idx} className={`rupi-message-row ${m.role}`}>
                {m.role === 'assistant' && (
                  <div className="rupi-msg-avatar" aria-hidden="true">
                    <RupiCharacter mood="idle" accessories={accessories} />
                  </div>
                )}
                <div className="rupi-message-bubble">
                  {renderFormattedMessage(m.content)}
                  {m.role === 'assistant' && (
                    <button
                      type="button"
                      className="rupi-speak-btn"
                      onClick={() => speakText(m.content)}
                      title="Escuchar explicación de Rupi"
                      aria-label="Escuchar mensaje en voz alta"
                    >
                      <Volume2 size={15} />
                      <span>Escuchar</span>
                    </button>
                  )}
                </div>
              </div>
            ))}

            {loading && (
              <div className="rupi-message-row assistant">
                <div className="rupi-msg-avatar">
                  <RupiCharacter mood="thinking" accessories={accessories} />
                </div>
                <div className="rupi-message-bubble loading">
                  <Loader2 size={16} className="rupi-spin" />
                  <span>{directMode ? 'Rupi está preparando la explicación...' : 'Rupi está pensando una buena pista...'}</span>
                </div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          {consentBlocked && (
            <p className="rupi-mode-note" role="alert">
              <span>
                Para conversar con el Tutor Rupi con IA, pídele a tu apoderado que active el permiso en{' '}
                <strong>Mi Perfil → Permiso de Tutoría IA</strong>.
              </span>
            </p>
          )}

          {/* Formulario de entrada limpio sin barrita extra */}
          <div className="rupi-chat-input-bar">
            <input
              type="text"
              className="rupi-input"
              placeholder={consentBlocked ? 'Permiso del apoderado requerido en Mi Perfil...' : 'Hazle una pregunta a Rupi sobre el roadmap...'}
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              disabled={loading || consentBlocked}
              maxLength={2000}
              aria-label="Escribe tu pregunta para Rupi"
            />
            <button
              type="button"
              className="rupi-send-btn"
              onClick={() => handleSend()}
              disabled={!input.trim() || loading || consentBlocked}
              aria-label="Enviar mensaje"
            >
              <Send size={18} />
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
