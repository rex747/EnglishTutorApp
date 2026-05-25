package com.example.englishtutorapp.domain.model

data class VocabularyWord(
    val id: String,
    val userId: String,
    val word: String,
    val translation: String,
    val timestamp: Long
)