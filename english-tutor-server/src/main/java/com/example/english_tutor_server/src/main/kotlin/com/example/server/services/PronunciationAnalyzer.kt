package com.example.english_tutor_server.src.main.kotlin.com.example.server.services

import io.ktor.server.application.*
import kotlinx.serialization.Serializable

@Serializable
data class PronunciationResult(
    val errors: List<PronunciationError> = emptyList(),
    val overallScore: Double = 0.0
)

@Serializable
data class PronunciationError(
    val word: String,
    val expectedPhonemes: String,
    val actualPhonemes: String,
    val confidence: Double
)

class PronunciationAnalyzer {
    // Использует сравнение фонем, полученных из Vosk
    suspend fun analyze(audioData: ByteArray, transcript: String): PronunciationResult {
        // Здесь логика сравнения с эталонным произношением
        // Может использоваться Gentle forced aligner или собственный алгоритм
        return PronunciationResult(overallScore = 85.0)
    }
}