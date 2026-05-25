package com.example.englishtutorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons")
    fun getAllLessons(): Flow<List<LessonEntity>>   // или suspend fun

    @Query("SELECT * FROM lessons WHERE id = :lessonId")
    suspend fun getLessonById(lessonId: String): LessonEntity?   // id тип String

    @Insert
    suspend fun insertLesson(lesson: LessonEntity)

    @Query("DELETE FROM lessons WHERE id = :lessonId")
    suspend fun deleteLessonById(lessonId: String)

    @Query("SELECT * FROM lessons WHERE completed = 1 ORDER BY date DESC LIMIT 1")
    suspend fun getLastCompletedLesson(): LessonEntity?
}