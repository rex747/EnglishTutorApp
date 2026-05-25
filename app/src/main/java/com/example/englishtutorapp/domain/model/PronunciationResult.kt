package com.example.englishtutorapp.domain.model

data class PronunciationResult(
    val score: Double,
    val feedback: String,
    val mispronouncedWords: List<String>
)