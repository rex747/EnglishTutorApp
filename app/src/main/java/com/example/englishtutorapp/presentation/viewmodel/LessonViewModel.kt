package com.example.englishtutorapp.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.englishtutorapp.domain.model.*
import com.example.englishtutorapp.domain.service.SpeechRecognitionService
import com.example.englishtutorapp.domain.service.SpeechSynthesisService
import com.example.englishtutorapp.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LessonViewModel(
    private val startLessonUseCase: StartLessonUseCase,
    private val analyzePronunciationUseCase: AnalyzePronunciationUseCase,
    private val generateConversationUseCase: GenerateConversationUseCase,
    private val checkGrammarUseCase: CheckGrammarUseCase,
    private val evaluateLessonUseCase: EvaluateLessonUseCase,
    private val speechRecognitionService: SpeechRecognitionService,
    private val speechSynthesisService: SpeechSynthesisService
) : ViewModel() {

    private val _lessonState = MutableStateFlow<LessonState>(LessonState.Idle)
    val lessonState: StateFlow<LessonState> = _lessonState

    private var currentLesson: Lesson? = null
    private var conversationHistory = mutableListOf<ConversationTurn>()
    private var currentUserJob: Job? = null

    fun startLesson() {
        if (currentLesson != null) return
        viewModelScope.launch {
            _lessonState.value = LessonState.Loading
            val lesson = startLessonUseCase()
            currentLesson = lesson
            _lessonState.value = LessonState.GreetingCheck("Good morning! Please introduce yourself in English.")
            speechSynthesisService.speak("Good morning! Please introduce yourself in English.")
            startListeningForUserResponse()
        }
    }

    private fun startListeningForUserResponse() {
        currentUserJob?.cancel()
        currentUserJob = viewModelScope.launch {
            speechRecognitionService.startListening(
                onResult = { recognizedText ->
                    if (recognizedText.isNotBlank()) {
                        processUserResponse(recognizedText)
                    }
                    // После обработки ответа снова запускаем прослушивание
                    // (если урок ещё активен)
                    if (_lessonState.value !is LessonState.Completed && currentLesson != null) {
                        startListeningForUserResponse()
                    }
                },
                onPartialResult = null
            )
        }
    }

    fun processUserResponse(recognizedText: String) {
        viewModelScope.launch {
            // Здесь должен быть реальный audioData, но для демонстрации используем фиктивный
            val fakeAudioData = ByteArray(0)

            val pronunciation = analyzePronunciationUseCase(fakeAudioData, recognizedText)
            val grammar = checkGrammarUseCase(recognizedText)

            val currentState = _lessonState.value
            if (currentState is LessonState.GreetingCheck) {
                // Переходим к основному диалогу
                val turn = generateConversationUseCase(currentLesson!!, recognizedText, pronunciation, grammar)
                conversationHistory.add(turn)
                _lessonState.value = LessonState.ConversationTurn(turn, pronunciation, grammar)
                speechSynthesisService.speak(turn.text)
                startListeningForUserResponse()
            } else if (currentState is LessonState.ConversationTurn) {
                // Продолжаем диалог
                val nextTurn = generateConversationUseCase(currentLesson!!, recognizedText, pronunciation, grammar)
                conversationHistory.add(nextTurn)
                _lessonState.value = LessonState.ConversationTurn(nextTurn, pronunciation, grammar)
                speechSynthesisService.speak(nextTurn.text)
                startListeningForUserResponse()
            } else {
                // Завершаем, если нужно
                finishLesson()
            }
        }
    }

    fun finishLesson() {
        currentUserJob?.cancel()
        viewModelScope.launch {
            val evaluation = evaluateLessonUseCase(
                lesson = currentLesson!!,
                mistakes = emptyList(),     // или передайте реальные данные
                newWords = emptyList(),
                newPhrases = emptyList()
            )
            _lessonState.value = LessonState.Completed(evaluation)
            speechSynthesisService.speak("Lesson completed. Your score: ${evaluation.score}")
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognitionService.stopListening()
        speechSynthesisService.stop()
    }
}

sealed class LessonState {
    object Idle : LessonState()
    object Loading : LessonState()
    data class GreetingCheck(val prompt: String) : LessonState()
    data class ConversationTurn(
        val turn: com.example.englishtutorapp.domain.model.ConversationTurn,
        val pronunciationResult: PronunciationResult,
        val grammarResult: GrammarResult
    ) : LessonState()
    data class Completed(val evaluation: LessonEvaluation) : LessonState()
}