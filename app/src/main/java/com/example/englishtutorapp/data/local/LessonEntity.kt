package com.example.englishtutorapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey val id: String,
    val date: Long,
    val topic: String,
    val errors: String, // JSON
    val newWords: String, // JSON
    val grade: Int?,
    val completed: Boolean
)