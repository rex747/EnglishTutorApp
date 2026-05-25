package com.example.englishtutorapp.data.repository

import com.example.englishtutorapp.data.local.AppDatabase
import com.example.englishtutorapp.data.local.LessonEntity
import com.example.englishtutorapp.domain.model.Lesson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LessonRepository(
    private val database: AppDatabase
) {
    fun getAllLessons(): Flow<List<Lesson>> =
        database.lessonDao().getAllLessons().map { entities ->
            entities.map { toDomain(it) }
        }

    suspend fun getLessonById(lessonId: String): Lesson? =
        database.lessonDao().getLessonById(lessonId)?.let { toDomain(it) }

    suspend fun saveLesson(lesson: Lesson) =
        database.lessonDao().insertLesson(toEntity(lesson))

    suspend fun deleteLesson(lessonId: String) =
        database.lessonDao().deleteLessonById(lessonId)

    suspend fun getLastCompletedLesson(): Lesson? =
        database.lessonDao().getLastCompletedLesson()?.let { toDomain(it) }

    // Маппинг Entity -> Domain
    private fun toDomain(entity: LessonEntity): Lesson {
        return Lesson(
            id = entity.id,
            date = entity.date,
            topic = entity.topic,
            errors = parseJsonArray(entity.errors),   // JSON → List<String>
            newWords = parseJsonArray(entity.newWords),
            grade = entity.grade,
            completed = entity.completed
        )
    }

    // Маппинг Domain -> Entity
    private fun toEntity(domain: Lesson): LessonEntity {
        return LessonEntity(
            id = domain.id,
            date = domain.date,
            topic = domain.topic,
            errors = jsonFromList(domain.errors),
            newWords = jsonFromList(domain.newWords),
            grade = domain.grade,
            completed = domain.completed
        )
    }

    private fun parseJsonArray(json: String): List<String> {
        return if (json.isBlank()) emptyList()
        else json.split(",").filter { it.isNotEmpty() }
    }

    private fun jsonFromList(list: List<String>): String {
        return list.joinToString(",")
    }
}