package com.example.englishtutorapp.data.local.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AnalyzeRequest(
    val audioData: ByteArray,
    val transcript: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as AnalyzeRequest

        if (!audioData.contentEquals(other.audioData)) return false
        if (transcript != other.transcript) return false

        return true
    }

    override fun hashCode(): Int {
        var result = audioData.contentHashCode()
        result = 31 * result + transcript.hashCode()
        return result
    }
}

@Serializable
data class PronunciationResult(
    val score: Double,
    val feedback: String,
    val mispronouncedWords: List<String>
)

@Serializable
data class GrammarResult(
    val score: Double,
    val errors: List<String>,
    val suggestions: List<String>
)

@Serializable
data class AnalyzeResponse(
    val pronunciation: PronunciationResult,
    val grammar: GrammarResult
)

class ServerApi(private val baseUrl: String = "http://10.0.2.2:8080") {
    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
            })
        }
    }

    suspend fun analyzeAudio(audioData: ByteArray, transcript: String): AnalyzeResponse {
        val request = AnalyzeRequest(audioData, transcript)
        return try {
            client.post("$baseUrl/api/lesson/analyze") {
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(request))
            }.body()
        } catch (e: Exception) {
            // В реальном приложении обработайте ошибку
            AnalyzeResponse(
                pronunciation = PronunciationResult(0.0, "Server error: ${e.message}", emptyList()),
                grammar = GrammarResult(0.0, listOf("Server error"), emptyList())
            )
        }
    }

    fun close() {
        client.close()
    }
}