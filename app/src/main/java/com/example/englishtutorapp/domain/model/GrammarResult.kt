package com.example.englishtutorapp.domain.model

data class GrammarResult(
    val score: Double,
    val errors: List<String>,
    val suggestions: List<String>
)