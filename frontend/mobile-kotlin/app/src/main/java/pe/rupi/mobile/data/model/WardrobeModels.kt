package pe.rupi.mobile.data.model

/** Un accesorio del armario de Rupi, tal como lo entrega el servidor (el mismo de la web). */
data class AccessoryItem(
 val code: String,
 val name: String,
 val description: String,
 /** SOMBRERO, VESTIMENTA o FONDO. */
 val type: String,
 val cost: Int,
 val unlocked: Boolean,
 val equipped: Boolean
)

data class Wardrobe(
 val totalXp: Int,
 val items: List<AccessoryItem>
) {
 /** Lo que Rupi lleva puesto, por tipo: SOMBRERO/VESTIMENTA/FONDO -> código. */
 val equippedByType: Map<String, String>
  get() = items.filter { it.equipped }.associate { it.type to it.code }
}
