package com.example.englishtutorapp.domain.model

data class UserProgress(
    val userId: String,
    val lastLessonScore: Int,
    val wordsLearned: List<String>,
    val phrasesLearned: List<String>
)