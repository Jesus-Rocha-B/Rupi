/** Textos y rutas de imagen de los eventos, sin depender de la API (se prueban en tests/eventText.test.ts). */
import type { EventSummary } from '../../services/eventsApi.ts'

/** Ilustraciones de cada evento (las mismas que usa Android), dentro de /images/eventos/<codigo>/. */
export interface EventArt {
  card: string
  cover: string
  prize: string
  skin: string
}

const EVENT_ART: Record<string, EventArt> = {
  'reto-de-los-incas': {
    card: 'inca_event_scene.webp',
    cover: 'inca_chasquis.webp',
    prize: 'inca_tunic.webp',
    skin: 'inca_skin.webp',
  },
}

export function eventArt(codigo: string): EventArt | null {
  return EVENT_ART[codigo] ?? null
}

/** Carpeta de las ilustraciones del evento (las mismas que usa Android). */
export const eventAsset = (codigo: string, file: string) => `/images/eventos/${encodeURIComponent(codigo)}/${file}`

/** Texto corto de las fechas, en hora de Perú: «Hasta el 31 de enero», «Desde el 1 de diciembre» o «Terminó el …». */
export function eventDatesLabel(event: Pick<EventSummary, 'estado' | 'iniciaEn' | 'terminaEn'>): string {
  const format = (iso: string) =>
    new Intl.DateTimeFormat('es-PE', { day: 'numeric', month: 'long', timeZone: 'America/Lima' }).format(new Date(iso))
  if (event.estado === 'PROXIMO') return `Empieza el ${format(event.iniciaEn)}`
  if (!event.terminaEn) return 'Disponible todo el año'
  if (event.estado === 'TERMINADO') return `Terminó el ${format(event.terminaEn)}`
  return `Hasta el ${format(event.terminaEn)}`
}

/** Estado de la tarjeta, igual que en Android: pendiente, con intentos o completado. */
export function eventStatusText(event: EventSummary): string {
  const { progreso, metaAciertos, totalPreguntas } = event
  if (progreso.completado) {
    return progreso.mejorPuntaje != null
      ? `Mejor intento: ${progreso.mejorPuntaje} de ${totalPreguntas} · Premio ganado`
      : `Meta lograda (${metaAciertos} o más aciertos) · Premio ganado`
  }
  if (progreso.mejorPuntaje != null) return `Mejor intento: ${progreso.mejorPuntaje} de ${totalPreguntas} · Meta: ${metaAciertos}`
  return `Consigue ${metaAciertos} de ${totalPreguntas} aciertos`
}
