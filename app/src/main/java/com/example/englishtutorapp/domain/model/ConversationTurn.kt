package com.example.englishtutorapp.domain.model

data class ConversationTurn(
    val speaker: Speaker,      // USER or BOT
    val text: String,
    val audioUrl: String? = null
)

enum class Speaker {
    USER, BOT
}