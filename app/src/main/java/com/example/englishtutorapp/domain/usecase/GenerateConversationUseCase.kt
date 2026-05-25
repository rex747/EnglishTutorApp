package com.example.englishtutorapp.domain.usecase

import com.example.englishtutorapp.domain.model.*

class GenerateConversationUseCase(
    private val conversationTemplate: Map<String, List<Pair<String, String>>> // topic -> (bot, expectedUser)
) {
    suspend operator fun invoke(
        lesson: Lesson,
        userResponse: String,
        pronunciation: PronunciationResult,
        grammar: GrammarResult
    ): ConversationTurn {
        // Упрощённая логика: по теме генерируем следующий ответ бота
        val topic = lesson.topic
        val turns = conversationTemplate[topic] ?: emptyList()
        val nextBotMessage = turns.randomOrNull()?.first ?: "Can you tell me more?"
        return ConversationTurn(Speaker.BOT, nextBotMessage)
    }
}