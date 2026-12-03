/**
 * Vista previa del probador de Rupi (Tienda y Armario). Solo cambia lo que se ve: equipar, comprar o guardar
 * siempre pasa por la API, y lo equipado de verdad sigue marcado en las tarjetas aunque la vista previa esté vacía.
 */
import type { EquippedAccessories } from './RupiCharacter.tsx'
import type { AccessoryItem } from '../services/accessoriesApi.ts'

type PreviewItem = Pick<AccessoryItem, 'codigo' | 'tipo' | 'equipado'>

/** Lo que Rupi tiene equipado y guardado, según las tarjetas del armario. */
export function equippedFromItems(items: ReadonlyArray<PreviewItem>): EquippedAccessories {
  const saved: EquippedAccessories = {}
  for (const item of items) {
    if (!item.equipado) continue
    if (item.tipo === 'SOMBRERO') saved.sombrero = item.codigo
    if (item.tipo === 'VESTIMENTA') saved.vestimenta = item.codigo
    if (item.tipo === 'FONDO') saved.fondo = item.codigo
    if (item.tipo === 'SKIN') saved.skin = item.codigo
  }
  return saved
}

/** Probarse un accesorio: lo pone en su lugar (sombrero, ropa o efecto); si ya estaba puesto, lo quita. */
export function tryOnPreview(preview: EquippedAccessories, item: Pick<AccessoryItem, 'codigo' | 'tipo'>): EquippedAccessories {
  const next = { ...preview }
  const toggle = (current: string | null | undefined) => (current === item.codigo ? null : item.codigo)
  if (item.tipo === 'SOMBRERO') next.sombrero = toggle(preview.sombrero)
  if (item.tipo === 'VESTIMENTA') next.vestimenta = toggle(preview.vestimenta)
  if (item.tipo === 'FONDO') next.fondo = toggle(preview.fondo)
  if (item.tipo === 'SKIN') next.skin = toggle(preview.skin)
  return next
}

/** «Restablecer probador»: Rupi sin ningún accesorio en la vista previa (no desequipa nada guardado). */
export function resetPreview(): EquippedAccessories {
  return { sombrero: null, vestimenta: null, fondo: null, skin: null }
}

/** true si Rupi no lleva nada en la vista previa (el botón Restablecer ya no tiene qué quitar). */
export function isPreviewEmpty(preview: EquippedAccessories): boolean {
  return !preview.sombrero && !preview.vestimenta && !preview.fondo && !preview.skin
}
