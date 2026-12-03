/**
 * Videos elegidos por el docente para una parada. No se infieren videos por tema.
 */

export interface EducationalVideo {
  id: string
  title: string
  embedUrl: string
  watchUrl: string
  description?: string
  isDirectVideo?: boolean
}

function buildEmbedUrl(videoId: string): string {
  const origin = typeof window !== 'undefined' && window.location.origin ? window.location.origin : ''
  const originParam = origin ? `&origin=${encodeURIComponent(origin)}` : ''
  // Usar standard youtube.com/embed con enablejsapi y origin para evitar Error 153
  return `https://www.youtube.com/embed/${videoId}?enablejsapi=1${originParam}&rel=0&modestbranding=1`
}

/**
 * Extrae el ID puro de YouTube a partir de cualquier formato de URL.
 */
export function extractYouTubeId(urlStr: string | null | undefined): string | null {
  if (!urlStr) return null
  try {
    const url = new URL(urlStr)
    if (url.hostname === 'youtube.com' || url.hostname.endsWith('.youtube.com') || url.hostname === 'youtube-nocookie.com' || url.hostname.endsWith('.youtube-nocookie.com')) {
      if (url.pathname.startsWith('/embed/') || url.pathname.startsWith('/shorts/')) {
        return url.pathname.split('/')[2]?.split('?')[0].split('&')[0] || null
      }
      return url.searchParams.get('v')
    }
    if (url.hostname === 'youtu.be') {
      return url.pathname.replace('/', '').split('?')[0].split('&')[0]
    }
    return null
  } catch {
    return null
  }
}

/**
 * Resuelve únicamente un bloque de video explícito de la parada.
 */
export function resolveEducationalVideo(
  blocks?: Array<{ url?: string | null; type?: string | null; text?: string | null }>,
  title?: string | null
): EducationalVideo | null {
  // Solo mostrar material VIDEO que el docente haya guardado explícitamente.
  if (blocks && blocks.length > 0) {
    for (const b of blocks) {
      if (b.type !== 'VIDEO' || !b.url?.trim()) continue
      const vidId = extractYouTubeId(b.url)
      if (vidId) {
        return {
          id: vidId,
          title: b.text || title || 'Video didáctico de la lección',
          embedUrl: buildEmbedUrl(vidId),
          watchUrl: `https://www.youtube.com/watch?v=${vidId}`,
          description: 'Observa la explicación didáctica antes de responder.',
          isDirectVideo: false,
        }
      } else if (b.url && (/\.(mp4|webm|ogg)($|\?)/i.test(b.url) || /^\/api\/v1\/materials\/[a-f0-9-]{36}\/download$/i.test(b.url))) {
        return {
          id: 'custom-video',
          title: b.text || title || 'Video didáctico de la lección',
          embedUrl: b.url,
          watchUrl: b.url,
          description: 'Observa el video compartido por tu profesor.',
          isDirectVideo: true,
        }
      }
    }
  }

  return null
}
