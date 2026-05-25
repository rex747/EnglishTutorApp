package com.example.englishtutorapp.domain.model

data class Lesson(
    val id: String,
    val date: Long,
    val topic: String,
    val errors: List<String>,
    val newWords: List<String>,
    val grade: Int?,
    val completed: Boolean
)