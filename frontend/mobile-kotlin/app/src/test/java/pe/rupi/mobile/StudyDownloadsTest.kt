package pe.rupi.mobile

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import pe.rupi.mobile.data.model.CurriculumUnitGroup
import pe.rupi.mobile.data.model.DownloadItem
import pe.rupi.mobile.data.model.DownloadStatus
import pe.rupi.mobile.data.model.LearningRouteSummary
import pe.rupi.mobile.data.model.RouteDetail
import pe.rupi.mobile.data.model.RouteNode
import pe.rupi.mobile.data.model.RouteNodeState
import pe.rupi.mobile.data.model.UnitDownloads
import pe.rupi.mobile.data.remote.PackageIntegrityException
import pe.rupi.mobile.data.remote.RupiHttpException
import pe.rupi.mobile.data.remote.SessionClientHolder
import pe.rupi.mobile.data.repository.DefaultAuthRepository
import pe.rupi.mobile.data.repository.DefaultLearningRepository
import pe.rupi.mobile.ui.viewmodel.RouteToolsViewModel
import java.security.MessageDigest

/** Descargas de unidad/parada y libros MINEDU, como unitDownloads.ts y learningRoutesApi.ts. */
class StudyDownloadsTest {

 @get:Rule
 val mainDispatcherRule = MainDispatcherRule()

 private fun node(id: String, seq: Int) = RouteNode(id, "Parada $id", seq, RouteNodeState.DISPONIBLE)

 @Test
 fun `unidades y paradas descargables como la web`() {
  val detail = RouteDetail(
   LearningRouteSummary("r", "Matemática 3", areaName = "Matemática"),
   listOf(
    CurriculumUnitGroup("Unidad 1", listOf(node("a", 1), node("b", 2)), id = "u-1", code = "U1"),
    CurriculumUnitGroup("Otras paradas", listOf(node("c", 3)), id = null, code = "OTRAS")
   ),
   emptyList()
  )
  assertEquals(
   listOf(DownloadItem("u-1", "Unidad 1", "U1", 2, false), DownloadItem("otras", "Otras paradas", null, 1, false)),
   UnitDownloads.units(detail)
  )
  assertEquals("Parada 3 · Parada c", UnitDownloads.nodes(detail).last().title)
  val withoutUnits = RouteDetail(LearningRouteSummary("r", "Ruta", areaName = "Comunicación"), emptyList(), listOf(node("x", 1)))
  assertEquals(listOf(DownloadItem("otras", "Cuaderno completo de Comunicación", null, 1, false)), UnitDownloads.units(withoutUnits))
 }

 @Test
 fun `nombre del archivo desde Content-Disposition o uno seguro`() {
  assertEquals("unidad 1.zip", UnitDownloads.fileName("attachment; filename*=UTF-8''unidad%201.zip", "x"))
  assertEquals("paquete.zip", UnitDownloads.fileName("attachment; filename=\"paquete.zip\"", "x"))
  assertEquals("evil.zip", UnitDownloads.fileName("attachment; filename=\"../../evil.zip\"", "x"))
  assertEquals("rupi-matematica-3-unidad-1.zip", UnitDownloads.fileName(null, "rupi-Matemática 3-Unidad 1"))
 }

 @Test
 fun `descarga con las rutas de la web y verifica el SHA-256`() = runTest {
  val zip = "PK-contenido".toByteArray()
  val sha = MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }
  var goodHash = true
  MiniHttpServer { _, path ->
   when {
    path.endsWith("/study-resources") -> MiniHttpServer.Response(200,
     """[{"grade":3,"areaCode":"MAT","title":"Cuaderno de trabajo","publisher":"MINEDU","year":2024,"sourceUrl":"https://www.minedu.gob.pe/x","checkedOn":"2026-01-01","note":null,"exercises":[]}]""")
    else -> MiniHttpServer.Response(200, String(zip), mapOf(
     "X-Rupi-Paquete-Sha256" to (if (goodHash) sha else "0".repeat(64)),
     "Content-Disposition" to "attachment; filename=\"unidad.zip\""
    ))
   }
  }.use { server ->
   val remote = server.remote()
   assertEquals("Cuaderno de trabajo", remote.getStudyResources("r-1").single().title)
   val unit = remote.downloadStudyPackage("r-1", "u-1", isNode = false)
   assertArrayEquals(zip, unit.bytes)
   assertEquals("attachment; filename=\"unidad.zip\"", unit.contentDisposition)
   remote.downloadStudyPackage("r-1", "n-1", isNode = true)
   goodHash = false
   assertThrows(PackageIntegrityException::class.java) {
    kotlinx.coroutines.runBlocking { remote.downloadStudyPackage("r-1", "u-1", isNode = false) }
   }
   assertEquals(
    listOf(
     "GET /api/v1/student/learning-routes/r-1/study-resources",
     "GET /api/v1/student/learning-routes/r-1/units/u-1/package",
     "GET /api/v1/student/learning-routes/r-1/nodes/n-1/package",
     "GET /api/v1/student/learning-routes/r-1/units/u-1/package"
    ),
    server.requests
   )
  }
 }

 @Test
 fun `estados de descarga con los mensajes de la web`() = runTest {
  val remote = FakeRupiRemoteDataSource()
  val tools = RouteToolsViewModel(DefaultLearningRepository(remote), DefaultAuthRepository(remote, SessionClientHolder(), FakeSessionAlertsDataSource()))
  val item = DownloadItem("u-1", "Unidad 1", null, 2, false)
  val saved = mutableListOf<String>()
  tools.download("r", "Ruta", item) { name, _ -> saved += name; "Descargas" }
  assertEquals(DownloadStatus.Done("unidad-1.zip", "Descargas"), tools.downloads.value["unit:u-1"])
  assertEquals(listOf("unidad-1.zip"), saved)

  remote.packageHandler = { _, _, _ -> throw PackageIntegrityException() }
  tools.download("r", "Ruta", item) { _, _ -> "Descargas" }
  assertEquals(DownloadStatus.Failed(UnitDownloads.INCOMPLETE), tools.downloads.value["unit:u-1"])

  remote.packageHandler = { _, _, _ -> throw RupiHttpException(409, "Esta unidad aún no tiene materiales.") }
  tools.download("r", "Ruta", item) { _, _ -> "Descargas" }
  assertEquals(DownloadStatus.Failed("Esta unidad aún no tiene materiales."), tools.downloads.value["unit:u-1"])

  remote.packageHandler = { _, _, _ -> throw java.net.SocketTimeoutException() }
  tools.download("r", "Ruta", item) { _, _ -> "Descargas" }
  assertEquals(DownloadStatus.Failed(UnitDownloads.TIMEOUT), tools.downloads.value["unit:u-1"])

  remote.packageHandler = { _, _, _ -> throw RupiHttpException(500, "boom") }
  tools.download("r", "Ruta", item) { _, _ -> "Descargas" }
  assertEquals(DownloadStatus.Failed(UnitDownloads.GENERIC), tools.downloads.value["unit:u-1"])
 }
}
