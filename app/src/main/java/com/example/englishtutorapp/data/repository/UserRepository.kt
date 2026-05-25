package com.example.englishtutorapp.data.repository

import com.example.englishtutorapp.data.local.UserProgressDao
import com.example.englishtutorapp.data.local.UserProgressEntity
import com.example.englishtutorapp.data.local.VocabularyDao
import com.example.englishtutorapp.data.local.VocabularyEntity
import com.example.englishtutorapp.domain.model.UserProgress
import com.example.englishtutorapp.domain.model.VocabularyWord

class UserRepository(
    private val userProgressDao: UserProgressDao,
    private val vocabularyDao: VocabularyDao
) {
    suspend fun getUserProgress(userId: String): UserProgress? {
        return userProgressDao.getUserProgress(userId)?.let { toDomain(it) }
    }

    suspend fun saveUserProgress(progress: UserProgress) {
        userProgressDao.insertUserProgress(toEntity(progress))
    }

    suspend fun updateUserProgress(progress: UserProgress) {
        userProgressDao.updateUserProgress(toEntity(progress))
    }

    suspend fun updateScore(userId: String, newScore: Int) {
        userProgressDao.updateScore(userId, newScore)
    }

    suspend fun getWordsByUser(userId: String): List<VocabularyWord> {
        return vocabularyDao.getWordsByUser(userId).map { toDomain(it) }
    }

    suspend fun saveVocabularyWord(word: VocabularyWord) {
        vocabularyDao.insertWord(toEntity(word))
    }

    private fun toDomain(entity: UserProgressEntity): UserProgress {
        return UserProgress(
            userId = entity.userId,
            lastLessonScore = entity.lastLessonScore,
            wordsLearned = parseJsonArray(entity.wordsLearned),
            phrasesLearned = parseJsonArray(entity.phrasesLearned)
        )
    }

    private fun toEntity(domain: UserProgress): UserProgressEntity {
        return UserProgressEntity(
            userId = domain.userId,
            lastLessonScore = domain.lastLessonScore,
            wordsLearned = jsonFromList(domain.wordsLearned),
            phrasesLearned = jsonFromList(domain.phrasesLearned)
        )
    }

    private fun toDomain(entity: VocabularyEntity): VocabularyWord {
        return VocabularyWord(
            id = entity.id,
            userId = entity.userId,
            word = entity.word,
            translation = entity.translation,
            timestamp = entity.timestamp
        )
    }

    private fun toEntity(domain: VocabularyWord): VocabularyEntity {
        return VocabularyEntity(
            id = domain.id,
            userId = domain.userId,
            word = domain.word,
            translation = domain.translation,
            timestamp = domain.timestamp
        )
    }

    private fun parseJsonArray(json: String): List<String> {
        return if (json.isBlank()) emptyList() else json.split(",").filter { it.isNotEmpty() }
    }

    private fun jsonFromList(list: List<String>): String {
        return list.joinToString(",")
    }
}