package com.example.english_tutor_server.src.main.kotlin.com.example.server.services

import kotlinx.serialization.Serializable
import org.languagetool.JLanguageTool
import org.languagetool.language.AmericanEnglish
import org.languagetool.rules.RuleMatch

@Serializable
data class GrammarResult(
    val errors: List<GrammarError> = emptyList(),
    val suggestions: List<String> = emptyList()
)

@Serializable
data class GrammarError(
    val message: String,
    val shortMessage: String,
    val replacements: List<String>,
    val offsetInContext: Int,
    val context: String
)

class GrammarChecker {
    private val langTool = JLanguageTool(AmericanEnglish())

    suspend fun check(text: String): GrammarResult {
        val matches: List<RuleMatch> = langTool.check(text)
        val errors = matches.map { match ->
            GrammarError(
                message = match.message,
                shortMessage = match.shortMessage,
                replacements = match.suggestedReplacements,
                offsetInContext = match.offsetInContext,
                context = text
            )
        }
        return GrammarResult(errors = errors)
    }
}