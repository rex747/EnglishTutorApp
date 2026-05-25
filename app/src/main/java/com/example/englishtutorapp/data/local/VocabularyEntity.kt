package com.example.englishtutorapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vocabulary")
data class VocabularyEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val word: String,
    val translation: String,
    val timestamp: Long
)