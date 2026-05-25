package com.example.englishtutorapp.domain.usecase

import com.example.englishtutorapp.data.local.remote.ServerApi
import com.example.englishtutorapp.domain.model.GrammarResult

class CheckGrammarUseCase(
    private val serverApi: ServerApi
) {
    suspend operator fun invoke(text: String): GrammarResult {
        // Для проверки грамматики можно использовать тот же endpoint,
        // передавая пустой аудио и текст. Или сделать отдельный endpoint.
        // Здесь упрощённо:
        val response = serverApi.analyzeAudio(ByteArray(0), text)
        return GrammarResult(
            score = response.grammar.score,
            errors = response.grammar.errors,
            suggestions = response.grammar.suggestions
        )
    }
}