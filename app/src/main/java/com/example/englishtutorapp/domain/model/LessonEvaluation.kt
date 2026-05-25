package com.example.englishtutorapp.domain.model

data class LessonEvaluation(
    val score: Int,                   // 1-5
    val mistakes: List<String>,
    val newWords: List<String>,
    val newPhrases: List<String>
)