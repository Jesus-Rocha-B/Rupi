package pe.rupi.mobile.data.model

data class ExperienceSummary(val totalXp: Int)

data class StreakSummary(val days: Int, val atRisk: Boolean)

/** Insignia del catálogo del servidor; `earned` indica si el estudiante ya la ganó. */
data class StudentBadge(val code: String, val name: String, val description: String?, val earned: Boolean)

data class LeaderboardEntry(
 val rank: Int,
 val displayName: String,
 val totalXp: Int,
 val streakDays: Int,
 val isCurrentUser: Boolean,
 val aliasPublico: String? = null,
 /** Lo que lleva puesto el Rupi del compañero (SOMBRERO/VESTIMENTA/FONDO), como `equipped` de la web. */
 val equipped: Map<String, String> = emptyMap()
)

data class ClassroomLeaderboard(
 val classroomName: String,
 val myRank: Int,
 val totalStudents: Int,
 val entries: List<LeaderboardEntry>,
 /** XP o RACHA, como `?sort=` de la web. */
 val sortBy: String = LeaderboardPrivacy.SORT_XP,
 val myPrivacy: LeaderboardPrivacy? = null,
 /** Tablero mostrado: RUPI (top global) o el id de versión de un roadmap de comunidad. */
 val activeBoardId: String = LeaderboardBoardOption.RUPI,
 /** Tableros que el estudiante puede elegir, como `availableBoards` de leaderboardApi.ts. */
 val availableBoards: List<LeaderboardBoardOption> = emptyList()
) {
 val isGlobal: Boolean get() = activeBoardId == LeaderboardBoardOption.RUPI
}

/** Opción del selector «Rupi / roadmaps de comunidad» del Top de Logros. */
data class LeaderboardBoardOption(val id: String, val label: String, val type: String) {
 companion object {
  const val RUPI = "RUPI"
  val DEFAULT = LeaderboardBoardOption(RUPI, "Rupi", RUPI)
 }
}

/** Privacidad en la tabla del aula (`/student/leaderboard/privacy`), como PrivacySettings de leaderboardApi.ts. */
data class LeaderboardPrivacy(
 val mostrarEnClasificacion: Boolean = true,
 val aliasPublico: String? = null,
 /** NOMBRE o ALIAS. */
 val mostrarComo: String = ALIAS
) {
 companion object {
  const val ALIAS = "ALIAS"
  const val NOMBRE = "NOMBRE"
  const val SORT_XP = "XP"
  const val SORT_STREAK = "RACHA"
  /** Misma regla que el servidor (ClassroomLeaderboardService.ALIAS_PATTERN). */
  private val ALIAS_PATTERN = Regex("^[a-zA-Z0-9_]{3,30}$")

  const val LOAD_ERROR = "No se pudo cargar la tabla de posiciones del aula."
  const val PRIVACY_LOAD_ERROR = "No se pudo consultar tus opciones de privacidad."
  const val SAVE_ERROR = "No se pudo actualizar la privacidad."
  const val SAVED = "¡Tus opciones de privacidad se guardaron correctamente!"
  const val ALIAS_INVALID = "El seudónimo debe tener entre 3 y 30 caracteres alfanuméricos o guion bajo."
  const val ALIAS_TAKEN = "Este seudónimo ya está siendo usado por otro compañero. Elige uno diferente."

  /** null si el seudónimo es aceptable (vacío también: el servidor conserva o genera uno). */
  fun aliasProblem(alias: String?): String? {
   val clean = alias?.trim().orEmpty()
   return if (clean.isEmpty() || ALIAS_PATTERN.matches(clean)) null else ALIAS_INVALID
  }
 }
}

data class AchievementsOverview(
 val experience: ExperienceSummary,
 val streak: StreakSummary,
 val leaderboard: ClassroomLeaderboard,
 val badges: List<StudentBadge>
)

data class DailyGoalDay(
 val isToday: Boolean,
 val dayOfWeek: String,
 val isGoalMet: Boolean,
 val completedLessons: Int,
 val targetLessons: Int
)

data class DailyGoalOverview(
 val completedLessons: Int,
 val targetLessons: Int,
 val pendingLessons: Int,
 val isGoalMet: Boolean,
 val motivationalMessage: String,
 val currentStreakDays: Int,
 val currentDailyTargetSetting: Int,
 val availableTargetOptions: List<Int>,
 val weeklyHistory: List<DailyGoalDay>
)

data class ScoreComparison(
 val todayExperience: Int,
 val yesterdayExperience: Int,
 val todayLessons: Int,
 val yesterdayLessons: Int,
 val trend: String,
 val message: String
)

data class DailyGoalDashboard(
 val overview: DailyGoalOverview,
 val comparison: ScoreComparison
)

data class DailyChallenge(
 val id: String,
 val date: String,
 val activityVersionId: String,
 val skill: String,
 val estimatedMinutes: Int,
 val experienceReward: Int,
 val title: String,
 val description: String,
 val readingText: String,
 val isCompleted: Boolean,
 val answeredToday: Map<String, QuestionFeedback>,
 val questions: List<LessonQuestion>
)

data class DailyChallengeCompletion(val rupiMessage: String)

/** Resumen del panel del estudiante (mismo `/student/dashboard/summary` que usa la web). */
data class ProfileSummary(
 val studentName: String,
 val schoolName: String,
 val gradeName: String,
 val completedLessons: Int,
 val pendingLessons: Int,
 val enrolledLessons: Int,
 val completionPercentage: Int,
 val lessonsCompletedToday: Int,
 val streakDays: Int,
 val totalXp: Int
)
