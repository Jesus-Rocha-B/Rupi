import { useEffect, useState } from 'react'
import { reportsResponse } from '../../services/reportsApi'

export function useReportData<T>(path: string) {
  const [attempt, setAttempt] = useState(0)
  const key = `${path}:${attempt}`
  const [result, setResult] = useState<{ key: string; path: string; data?: T; error?: string } | null>(null)
  useEffect(() => {
    const controller = new AbortController()
    reportsResponse(path, controller.signal).then(response => response.json()).then((data: T) => {
      if (!controller.signal.aborted) setResult({ key, path, data })
    }).catch(() => {
      if (!controller.signal.aborted) setResult({ key, path, error: 'No pudimos consultar el reporte. Comprueba tu conexión y el acceso al aula.' })
    })
    return () => controller.abort()
  }, [path, key])
  // Al volver a consultar la misma ruta se conservan los datos anteriores: la vista no se desmonta ni parpadea.
  const fresh = result?.key === key
  return { data: fresh ? result.data : result?.path === path ? result.data : undefined, error: fresh ? result.error : undefined,
    refreshing: !fresh, retry: () => setAttempt(value => value + 1) }
}
