package com.example.englishtutorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface UserProgressDao {
    @Query("SELECT * FROM user_progress WHERE userId = :userId")
    suspend fun getUserProgress(userId: String): UserProgressEntity?

    @Insert
    suspend fun insertUserProgress(progress: UserProgressEntity)

    @Update
    suspend fun updateUserProgress(progress: UserProgressEntity)

    @Query("UPDATE user_progress SET lastLessonScore = :newScore WHERE userId = :userId")
    suspend fun updateScore(userId: String, newScore: Int)
}