package pe.rupi.mobile.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import pe.rupi.mobile.data.model.AchievementsOverview
import pe.rupi.mobile.data.model.ClassroomLeaderboard
import pe.rupi.mobile.data.model.LeaderboardPrivacy
import pe.rupi.mobile.data.model.DailyChallenge
import pe.rupi.mobile.data.model.DailyChallengeCompletion
import pe.rupi.mobile.data.model.DailyGoalDashboard
import pe.rupi.mobile.data.model.ProfileSummary
import pe.rupi.mobile.data.model.Wardrobe
import pe.rupi.mobile.data.model.QuestionFeedback
import pe.rupi.mobile.data.remote.RupiRemoteDataSource

/**
 * Repositorio de gamificación: logros/aula, meta diaria y reto diario.
 */
interface GamificationRepository {
 suspend fun getAchievements(sort: String = LeaderboardPrivacy.SORT_XP, board: String = "RUPI"): AchievementsOverview
 suspend fun getLeaderboard(sort: String, board: String = "RUPI"): ClassroomLeaderboard
 suspend fun getLeaderboardPrivacy(): LeaderboardPrivacy
 suspend fun updateLeaderboardPrivacy(privacy: LeaderboardPrivacy): LeaderboardPrivacy
 suspend fun getProfileSummary(): ProfileSummary
 suspend fun getWardrobe(): Wardrobe
 suspend fun getEquippedAccessories(): Map<String, String>
 suspend fun unlockAccessory(code: String)
 suspend fun equipAccessory(code: String, equip: Boolean)
 suspend fun getDailyGoalDashboard(): DailyGoalDashboard
 suspend fun updateDailyGoalTarget(target: Int)
 suspend fun getDailyChallenge(): DailyChallenge
 suspend fun answerChallengeQuestion(activityVersionId: String, questionId: String, selectedOptionId: String): QuestionFeedback
 suspend fun completeDailyChallenge(challengeId: String): DailyChallengeCompletion
}

class DefaultGamificationRepository(
 private val remote: RupiRemoteDataSource
) : GamificationRepository {

 override suspend fun getLeaderboard(sort: String, board: String): ClassroomLeaderboard = remote.getLeaderboard(sort, board)

 override suspend fun getLeaderboardPrivacy(): LeaderboardPrivacy = remote.getLeaderboardPrivacy()

 override suspend fun updateLeaderboardPrivacy(privacy: LeaderboardPrivacy): LeaderboardPrivacy =
  remote.updateLeaderboardPrivacy(privacy)

 override suspend fun getAchievements(sort: String, board: String): AchievementsOverview = coroutineScope {
  val experienceDeferred = async { remote.getExperience() }
  val streakDeferred = async { remote.getStreak() }
  val leaderboardDeferred = async { remote.getLeaderboard(sort, board) }
  val badgesDeferred = async { remote.getBadges() }
  AchievementsOverview(
   experience = experienceDeferred.await(),
   streak = streakDeferred.await(),
   leaderboard = leaderboardDeferred.await(),
   badges = badgesDeferred.await()
  )
 }

 override suspend fun getProfileSummary(): ProfileSummary = remote.getProfileSummary()

 override suspend fun getWardrobe(): Wardrobe = remote.getWardrobe()

 override suspend fun getEquippedAccessories(): Map<String, String> = remote.getEquippedAccessories()

 override suspend fun unlockAccessory(code: String) = remote.unlockAccessory(code)

 override suspend fun equipAccessory(code: String, equip: Boolean) = remote.equipAccessory(code, equip)

 override suspend fun getDailyGoalDashboard(): DailyGoalDashboard =
  remote.getDailyGoalDashboard()

 override suspend fun updateDailyGoalTarget(target: Int) {
  remote.updateDailyGoalTarget(target)
 }

 override suspend fun getDailyChallenge(): DailyChallenge =
  remote.getDailyChallenge()

 override suspend fun answerChallengeQuestion(
  activityVersionId: String,
  questionId: String,
  selectedOptionId: String
 ): QuestionFeedback = remote.answerQuestion(activityVersionId, questionId, selectedOptionId)

 override suspend fun completeDailyChallenge(challengeId: String): DailyChallengeCompletion =
  remote.completeDailyChallenge(challengeId)
}
