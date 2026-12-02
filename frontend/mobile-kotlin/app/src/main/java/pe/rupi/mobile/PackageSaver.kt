package pe.rupi.mobile

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Guarda un paquete descargado (ZIP) donde el estudiante lo encuentre: en Android 10+ en la carpeta pública
 * Descargas (sin pedir permisos); en versiones anteriores, en la carpeta de descargas de la app.
 */
object PackageSaver {
 suspend fun save(context: Context, fileName: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
   val values = ContentValues().apply {
    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
    put(MediaStore.Downloads.IS_PENDING, 1)
   }
   val resolver = context.contentResolver
   val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    ?: error("No pudimos guardar el archivo en Descargas.")
   try {
    resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("No pudimos guardar el archivo en Descargas.")
    values.clear()
    values.put(MediaStore.Downloads.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
   } catch (e: Exception) {
    resolver.delete(uri, null, null)
    throw e
   }
   "Descargas"
  } else {
   val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "descargas")
   dir.mkdirs()
   File(dir, fileName).writeBytes(bytes)
   "la carpeta de descargas de Rupi"
  }
 }
}
