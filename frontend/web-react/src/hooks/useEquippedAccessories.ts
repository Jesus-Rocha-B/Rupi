import { useEffect, useState } from 'react'
import type { EquippedAccessories } from '../components/RupiCharacter'
import { fetchEquippedAccessories } from '../services/accessoriesApi'

let cachedAccessories: EquippedAccessories | null = null

function normalizeAccessories(data: Record<string, string>): EquippedAccessories {
  return {
    sombrero: data.sombrero ?? data.SOMBRERO ?? null,
    vestimenta: data.vestimenta ?? data.VESTIMENTA ?? null,
    fondo: data.fondo ?? data.FONDO ?? null,
    skin: data.skin ?? data.SKIN ?? null,
  }
}

export function useEquippedAccessories(): [EquippedAccessories, (next: EquippedAccessories) => void] {
  const [equipped, setEquipped] = useState<EquippedAccessories>(() => cachedAccessories ?? {})

  useEffect(() => {
    let active = true
    const load = () => {
      fetchEquippedAccessories()
        .then((data) => {
          if (!active) return
          const normalized = normalizeAccessories(data)
          cachedAccessories = normalized
          setEquipped(normalized)
        })
        .catch(() => {})
    }

    load()
    const onChanged = (event: Event) => {
      const custom = event as CustomEvent<EquippedAccessories | undefined>
      if (custom.detail) {
        cachedAccessories = custom.detail
        setEquipped(custom.detail)
      } else {
        load()
      }
    }
    window.addEventListener('rupi:accessories-changed', onChanged)
    return () => {
      active = false
      window.removeEventListener('rupi:accessories-changed', onChanged)
    }
  }, [])

  const updateEquipped = (next: EquippedAccessories) => {
    cachedAccessories = next
    setEquipped(next)
    window.dispatchEvent(new CustomEvent('rupi:accessories-changed', { detail: next }))
  }

  return [equipped, updateEquipped]
}
