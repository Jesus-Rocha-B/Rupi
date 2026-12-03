package pe.rupi.mobile.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Avance de la cuenta en un evento, tal como lo guarda el servidor (el mismo que ve la web). */
data class EventProgressData(
 val videoWatched: Boolean,
 val bestScore: Int?,
 val attempts: Int,
 val completed: Boolean
)

data class EventRewardData(val code: String, val name: String, val won: Boolean, val equipped: Boolean)

data class EventSummaryData(
 val code: String,
 val title: String,
 val goal: Int,
 val totalQuestions: Int,
 val startsAt: String,
 val endsAt: String?,
 /** PROXIMO, ACTIVO o TERMINADO. */
 val state: String,
 val progress: EventProgressData,
 val reward: EventRewardData?
)

data class EventOptionData(val id: String, val text: String, val image: String?)
data class EventQuestionData(val id: String, val order: Int, val prompt: String, val options: List<EventOptionData>)
data class EventDetailData(val summary: EventSummaryData, val videoId: String?, val questions: List<EventQuestionData>)
data class EventCheckData(val correct: Boolean, val correctOptionId: String, val explanation: String)
data class EventAttemptData(
 val score: Int,
 val total: Int,
 val reachedGoal: Boolean,
 val prizeJustWon: Boolean,
 val summary: EventSummaryData
)

/**
 * Eventos de Rupi (`/api/v1/student/events`). Va aparte de RupiRemoteDataSource para no tocar sus dobles de
 * prueba; usa la misma sesión. El servidor califica y guarda el avance: el celular solo lo muestra.
 */
class RupiEventsRemote(private val sessionHolder: SessionClientHolder) {

 suspend fun list(): List<EventSummaryData> = withContext(Dispatchers.IO) {
  val array = JSONArray(sessionHolder.require().request("/api/v1/student/events"))
  List(array.length()) { parseSummary(array.getJSONObject(it)) }
 }

 suspend fun detail(code: String): EventDetailData = withContext(Dispatchers.IO) {
  val json = JSONObject(sessionHolder.require().request(base(code)))
  val questions = json.optJSONArray("preguntas") ?: JSONArray()
  EventDetailData(
   summary = parseSummary(json.getJSONObject("evento")),
   videoId = text(json, "videoYoutubeId"),
   questions = List(questions.length()) { i ->
    val q = questions.getJSONObject(i)
    val options = q.optJSONArray("opciones") ?: JSONArray()
    EventQuestionData(
     id = q.getString("id"),
     order = q.optInt("orden", i + 1),
     prompt = q.optString("enunciado"),
     options = List(options.length()) { j ->
      val o = options.getJSONObject(j)
      EventOptionData(o.getString("id"), o.optString("texto"), text(o, "imagen"))
     }
    )
   }
  )
 }

 suspend fun markVideoWatched(code: String): EventSummaryData = withContext(Dispatchers.IO) {
  parseSummary(JSONObject(sessionHolder.require().request("${base(code)}/video-visto", "POST")))
 }

 suspend fun check(code: String, questionId: String, optionId: String): EventCheckData = withContext(Dispatchers.IO) {
  val body = JSONObject().put("preguntaId", questionId).put("opcionId", optionId)
  val json = JSONObject(sessionHolder.require().request("${base(code)}/comprobar", "POST", body))
  EventCheckData(json.optBoolean("correcta"), json.optString("opcionCorrectaId"), json.optString("explicacion"))
 }

 suspend fun submit(code: String, answers: Map<String, String>): EventAttemptData = withContext(Dispatchers.IO) {
  val list = JSONArray()
  answers.forEach { (question, option) -> list.put(JSONObject().put("preguntaId", question).put("opcionId", option)) }
  val json = JSONObject(sessionHolder.require().request("${base(code)}/intentos", "POST", JSONObject().put("respuestas", list)))
  EventAttemptData(
   score = json.optInt("aciertos"),
   total = json.optInt("total"),
   reachedGoal = json.optBoolean("metaAlcanzada"),
   prizeJustWon = json.optBoolean("premioRecienGanado"),
   summary = parseSummary(json.getJSONObject("evento"))
  )
 }

 /** Lo que este celular guardó antes de que el evento viviera en el servidor (el servidor lo acepta una sola vez). */
 suspend fun importLocal(code: String, best: Int?, watched: Boolean, won: Boolean, equipped: Boolean): EventSummaryData =
  withContext(Dispatchers.IO) {
   val body = JSONObject()
    .put("mejorPuntaje", best ?: JSONObject.NULL)
    .put("videoVisto", watched)
    .put("ganado", won)
    .put("equipado", equipped)
   parseSummary(JSONObject(sessionHolder.require().request("${base(code)}/progreso-local", "POST", body)))
  }

 suspend fun equipReward(code: String, equip: Boolean) {
  withContext(Dispatchers.IO) {
   sessionHolder.require().request(
    "/api/v1/student/accessories/${DefaultRupiRemoteDataSource.safePathSegment(code)}/equip?equip=$equip", "PUT"
   )
  }
 }

 private fun base(code: String) = "/api/v1/student/events/${DefaultRupiRemoteDataSource.safePathSegment(code)}"

 companion object {
  fun parseSummary(json: JSONObject): EventSummaryData {
   val progress = json.optJSONObject("progreso") ?: JSONObject()
   val reward = json.optJSONObject("premio")
   return EventSummaryData(
    code = json.optString("codigo"),
    title = json.optString("titulo"),
    goal = json.optInt("metaAciertos", 8),
    totalQuestions = json.optInt("totalPreguntas", 10),
    startsAt = json.optString("iniciaEn"),
    endsAt = text(json, "terminaEn"),
    state = json.optString("estado", "ACTIVO"),
    progress = EventProgressData(
     videoWatched = progress.optBoolean("videoVisto"),
     bestScore = if (progress.isNull("mejorPuntaje") || !progress.has("mejorPuntaje")) null else progress.optInt("mejorPuntaje"),
     attempts = progress.optInt("intentos"),
     completed = progress.optBoolean("completado")
    ),
    reward = reward?.let {
     EventRewardData(it.optString("codigo"), it.optString("nombre"), it.optBoolean("ganado"), it.optBoolean("equipado"))
    }
   )
  }

  private fun text(json: JSONObject, key: String): String? =
   if (json.isNull(key)) null else json.optString(key).takeIf { it.isNotBlank() && it != "null" }
 }
}
