import { fetchWithRetry } from './http'

export interface AccessoryItem {
  id: string
  codigo: string
  nombre: string
  descripcion: string
  tipo: 'SOMBRERO' | 'VESTIMENTA' | 'FONDO' | 'MARCO' | 'ANIMACION' | 'SKIN'
  costoExperiencia: number
  desbloqueado: boolean
  equipado: boolean
  /** Solo se gana en un evento (Rupi Inca): no se desbloquea con XP. */
  soloEvento?: boolean
}

export interface StudentWardrobe {
  totalXp: number
  items: AccessoryItem[]
}

const DEFAULT_TIMEOUT_MS = 15000

function buildOptions(options: RequestInit = {}, signal?: AbortSignal): RequestInit {
  return {
    credentials: 'same-origin',
    redirect: 'error',
    ...options,
    headers: {
      'X-Requested-With': 'XMLHttpRequest',
      ...options.headers,
    },
    signal: signal
      ? AbortSignal.any([signal, AbortSignal.timeout(DEFAULT_TIMEOUT_MS)])
      : AbortSignal.timeout(DEFAULT_TIMEOUT_MS),
  }
}

// Solo las escrituras (desbloquear, equipar) avisan con 'rupi:accessories-changed'. Antes las lecturas también lo
// hacían: useEquippedAccessories vuelve a leer al recibir el aviso, esa lectura volvía a avisar y así sin fin.
// La ráfaga de peticiones agotaba al navegador y el armario mostraba «Failed to fetch».
export async function fetchWardrobe(signal?: AbortSignal): Promise<StudentWardrobe> {
  const res = await fetchWithRetry('/api/v1/student/accessories', buildOptions({}, signal))
  if (!res.ok) {
    throw new Error('No se pudo cargar el armario de accesorios de Rupi.')
  }
  return res.json()
}

export async function unlockAccessory(codigo: string): Promise<AccessoryItem> {
  const res = await fetchWithRetry(
    `/api/v1/student/accessories/${encodeURIComponent(codigo)}/unlock`,
    buildOptions({ method: 'POST' })
  )
  if (!res.ok) {
    const errorData = await res.json().catch(() => null)
    throw new Error(errorData?.message || 'No se pudo desbloquear el accesorio.')
  }
  const updated = await res.json()
  window.dispatchEvent(new CustomEvent('rupi:accessories-changed'))
  return updated
}

export async function equipAccessory(codigo: string, equip = true): Promise<AccessoryItem[]> {
  const flag = encodeURIComponent(String(Boolean(equip)))
  const res = await fetchWithRetry(
    `/api/v1/student/accessories/${encodeURIComponent(codigo)}/equip?equip=${flag}`,
    buildOptions({ method: 'PUT' })
  )
  if (!res.ok) {
    const errorData = await res.json().catch(() => null)
    throw new Error(errorData?.message || 'No se pudo equipar el accesorio.')
  }
  const updated = await res.json()
  window.dispatchEvent(new CustomEvent('rupi:accessories-changed'))
  return updated
}

export async function fetchEquippedAccessories(signal?: AbortSignal): Promise<Record<string, string>> {
  const res = await fetchWithRetry('/api/v1/student/accessories/equipped', buildOptions({}, signal))
  if (!res.ok) {
    return {}
  }
  return res.json()
}
