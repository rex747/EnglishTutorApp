package com.example.english_tutor_server.src.main.kotlin.com.example.server.routes

import com.example.english_tutor_server.src.main.kotlin.com.example.server.services.GrammarChecker
import com.example.english_tutor_server.src.main.kotlin.com.example.server.services.GrammarResult
import com.example.english_tutor_server.src.main.kotlin.com.example.server.services.PronunciationAnalyzer
import com.example.english_tutor_server.src.main.kotlin.com.example.server.services.PronunciationResult
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class AnalyzeRequest(val audioData: ByteArray, val transcript: String) {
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
data class AnalyzeResponse(
    val pronunciation: PronunciationResult,
    val grammar: GrammarResult
)

fun Application.configureLessonRoutes() {
    val pronunciationAnalyzer = PronunciationAnalyzer()
    val grammarChecker = GrammarChecker()

    routing {
        route("/api/lesson") {
            post("/analyze") {
                val request = call.receive<AnalyzeRequest>()
                val pronunciation = pronunciationAnalyzer.analyze(request.audioData, request.transcript)
                val grammar = grammarChecker.check(request.transcript)
                call.respond(AnalyzeResponse(pronunciation, grammar))
            }
        }
    }
}