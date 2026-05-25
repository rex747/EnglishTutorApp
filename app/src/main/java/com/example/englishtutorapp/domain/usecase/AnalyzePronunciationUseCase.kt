package com.example.englishtutorapp.domain.usecase

import com.example.englishtutorapp.data.local.remote.ServerApi
import com.example.englishtutorapp.domain.model.PronunciationResult

class AnalyzePronunciationUseCase(
    private val serverApi: ServerApi
) {
    suspend operator fun invoke(audioData: ByteArray, transcript: String): PronunciationResult {
        val response = serverApi.analyzeAudio(audioData, transcript)
        return PronunciationResult(
            score = response.pronunciation.score,
            feedback = response.pronunciation.feedback,
            mispronouncedWords = response.pronunciation.mispronouncedWords
        )
    }
}