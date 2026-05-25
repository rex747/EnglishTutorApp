package com.example.englishtutorapp.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "userId")
    val userId: String,
    val lastLessonScore: Int,
    val wordsLearned: String,   // JSON строка
    val phrasesLearned: String  // JSON строка
)