package com.example.data.db

import com.example.data.model.GameType
import kotlinx.coroutines.flow.Flow

class ScoreRepository(private val scoreDao: ScoreDao) {
    fun getTopScores(categoryKey: String, gameTypeKey: String, difficultyKey: String, limit: Int = 10): Flow<List<ScoreRecord>> {
        val gameType = GameType.fromKey(gameTypeKey)
        return when (gameType.rankingType) {
            com.example.data.model.RankingType.SCORE_DESC -> scoreDao.getTopScoresByScore(categoryKey, gameTypeKey, difficultyKey, limit)
            com.example.data.model.RankingType.TIME_ASC -> {
                if (gameType.isSudoku) {
                    scoreDao.getTopScoresBySudoku(categoryKey, gameTypeKey, difficultyKey, limit)
                } else {
                    scoreDao.getTopScoresByTime(categoryKey, gameTypeKey, difficultyKey, limit)
                }
            }
        }
    }

    suspend fun getAllBestScoresPerGameAndDifficulty(): List<ScoreRecord> {
        val allScores = scoreDao.getAllScoresOnce()
        if (allScores.isEmpty()) return emptyList()
        return allScores
            .groupBy { it.gameTypeKey to it.difficultyKey }
            .mapNotNull { (key, records) ->
                val gameType = GameType.fromKey(key.first)
                val comparator: Comparator<ScoreRecord> = when (gameType.rankingType) {
                    com.example.data.model.RankingType.SCORE_DESC ->
                        compareByDescending<ScoreRecord> { it.score }
                            .thenBy { it.timestamp }
                            .thenBy { it.id }
                    com.example.data.model.RankingType.TIME_ASC -> {
                        if (gameType.isSudoku) {
                            compareBy<ScoreRecord> { it.wrongCount }
                                .thenBy { it.timeMillis }
                                .thenBy { it.timestamp }
                                .thenBy { it.id }
                        } else {
                            compareBy<ScoreRecord> { it.timeMillis }
                                .thenBy { it.timestamp }
                                .thenBy { it.id }
                        }
                    }
                }
                records.minWithOrNull(comparator)
            }
    }

    suspend fun insertScore(score: ScoreRecord) {
        scoreDao.insertScore(score)
    }

    suspend fun clearCategoryScores(categoryKey: String, gameTypeKey: String, difficultyKey: String) {
        scoreDao.clearGameScores(categoryKey, gameTypeKey, difficultyKey)
    }
}
