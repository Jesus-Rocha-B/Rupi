package pe.rupi.mobile.ui.screens

import pe.rupi.mobile.R

private val topicIllustrations = mapOf(
    "valle sagrado" to R.drawable.camino_valle,
    "crónicas" to R.drawable.ruta_cronicas,
    "taller de cuentos" to R.drawable.ruta_taller,
    "vocales" to R.drawable.ruta_vocales,
    "argumentativos" to R.drawable.ruta_argumentos,
    "informativos" to R.drawable.ruta_oral,
    "mitos y narraciones" to R.drawable.ruta_mitos,
    "primeros números" to R.drawable.ruta_numeros,
    "fracciones" to R.drawable.ruta_fracciones,
    "decimales" to R.drawable.ruta_decimales,
    "proporcionalidad" to R.drawable.ruta_algebra,
    "ciudadela wari" to R.drawable.ruta_wari,
    "plaza" to R.drawable.ruta_plaza,
    "sentidos" to R.drawable.ruta_sentidos,
    "fuerza del sol" to R.drawable.ruta_energia,
    "ecosistemas" to R.drawable.ruta_ecosistemas,
    "cuerpo humano" to R.drawable.ruta_nutricion,
    "renovables" to R.drawable.ruta_renovables,
    "retablos" to R.drawable.ruta_arte,
    "religiosa" to R.drawable.ruta_religion,
    "música" to R.drawable.ruta_musica,
    "agua" to R.drawable.ruta_agua,
    "comunidad" to R.drawable.ruta_comunidad,
    "lectura" to R.drawable.ruta_lectura,
    "biodiversidad" to R.drawable.ruta_bio,
    "geometría en ayacucho" to R.drawable.ruta_algebra
)

internal fun routeIllustration(title: String, area: String): Int {
    topicIllustrations.entries.firstOrNull { title.contains(it.key, ignoreCase = true) }?.let { return it.value }
    return when {
        area.contains("comunic", true) -> R.drawable.ruta_lectura
        area.contains("matem", true) -> R.drawable.ruta_numeros
        area.contains("ciencia", true) -> R.drawable.ruta_bio
        area.contains("arte", true) -> R.drawable.ruta_arte
        area.contains("relig", true) -> R.drawable.ruta_religion
        else -> R.drawable.ruta_comunidad
    }
}
