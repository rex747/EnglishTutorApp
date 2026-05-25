package com.example.englishtutorapp.presentation.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.*
import kotlinx.coroutines.flow.update
import androidx.core.content.edit
import android.content.Intent
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.englishtutorapp.data.local.remote.ServerApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import com.example.englishtutorapp.data.local.remote.PronunciationResult
import com.example.englishtutorapp.data.local.remote.GrammarResult
import com.example.englishtutorapp.domain.usecase.EvaluateLessonUseCase
import com.example.englishtutorapp.domain.usecase.StartLessonUseCase
import com.example.englishtutorapp.domain.model.Lesson

// Состояние экрана
data class LessonUiState(
    val isLessonActive: Boolean = false,
    val currentTopic: LessonTopic? = null,
    val conversationMessages: List<ConversationMessage> = emptyList(),
    val currentExpectedPhrase: String = "",
    val lastUserAnswer: String = "",
    val lastPronunciationFeedback: String = "",
    val lastGrammarFeedback: String = "",
    val timeRemainingSec: Int = 30 * 60, // 30 минут в секундах
    val lessonStage: LessonStage = LessonStage.WELCOME,
    val previousLessonScore: Int? = null, // оценка за прошлый урок (1-5)
    val wordsToRemember: List<String> = emptyList(),
    val phrasesToRemember: List<String> = emptyList(),
    val errorsSummary: String = "",
    val isRecording: Boolean = false,
    val ttsReady: Boolean = false
)

enum class LessonStage {
    WELCOME,           // приветствие, проверка предыдущего материала
    CHECK_PREVIOUS,    // проверка пройденного (приветственный ответ)
    LESSON_ACTIVE,     // основной диалог
    FINISHED           // окончание урока, отчёт
}

enum class LessonTopic(val displayName: String) {
    AIRPORT("Заказ билетов в аэропорту"),
    CUSTOMS("Прохождение таможенного контроля"),
    HOTEL_BOOKING("Бронирование гостиницы"),
    HOTEL_PAYMENT("Оплата гостиницы"),
    LOCAL_COMMUNICATION("Общение с местными жителями (Великобритания)")
}

data class ConversationMessage(
    val text: String,
    val isFromUser: Boolean,
    val pronunciationFeedback: String = "",
    val grammarFeedback: String = ""
)

class MainViewModel(
    private val application: Application,
    private val speechRecognitionHelper: SpeechRecognitionHelper,
    private val lessonProgressRepository: LessonProgressRepository,
    private val startLessonUseCase: StartLessonUseCase,
    private val evaluateLessonUseCase: EvaluateLessonUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LessonUiState())
    val uiState: StateFlow<LessonUiState> = _uiState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var lessonTimer: CountDownTimer? = null
    private var currentTopicDialogue: List<DialogueTurn> = emptyList()
    private var currentDialogueIndex = 0
    private var userMistakes = mutableListOf<Mistake>()
    private var newWords = mutableSetOf<String>()
    private var newPhrases = mutableSetOf<String>()

    private var currentLesson: Lesson? = null

    init {
        initTTS()
        // Загружаем оценку за прошлый урок, если есть
        viewModelScope.launch {
            val lastScore = lessonProgressRepository.getLastLessonScore()
            _uiState.update { it.copy(previousLessonScore = lastScore) }
        }
    }

    private fun initTTS() {
        tts = TextToSpeech(application.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.US)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // fallback
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {}
                    @Deprecated("Deprecated in Java", ReplaceWith(""), DeprecationLevel.WARNING)
                    override fun onError(utteranceId: String?) {}
                })
                _uiState.update { it.copy(ttsReady = true) }
            }
        }
    }

    fun startLesson() {
        if (_uiState.value.isLessonActive) return
        resetLessonState()
        viewModelScope.launch {
            currentLesson = startLessonUseCase()
            val topic = LessonTopic.valueOf(currentLesson?.topic?.replace(" ", "_")?.uppercase() ?: "AIRPORT")
            startTopic(topic)
        }
    }

    private suspend fun startTopic(topic: LessonTopic) {
        _uiState.update {
            it.copy(
                isLessonActive = true,
                currentTopic = topic,
                lessonStage = LessonStage.WELCOME,
                timeRemainingSec = 30 * 60,
                conversationMessages = emptyList(),
                lastUserAnswer = "",
                lastPronunciationFeedback = "",
                lastGrammarFeedback = ""
            )
        }
        loadDialogueForTopic(topic)
        startTimer()
        // Приветственное сообщение программы
        val welcomeMessage = if (_uiState.value.previousLessonScore != null) {
            "Welcome back! Your last lesson score was ${_uiState.value.previousLessonScore} out of 5. Let's review what you learned."
        } else {
            "Welcome to your English lesson! Let's start with a short review."
        }
        speakAndShow(welcomeMessage)
        // Переходим к этапу проверки предыдущего материала
        _uiState.update { it.copy(lessonStage = LessonStage.CHECK_PREVIOUS) }
        // Задаём вопрос для проверки запомненных слов/фраз
        askReviewQuestion()
    }

    private suspend fun askReviewQuestion() {
        val previousWords = lessonProgressRepository.getWordsToRemember()
        val previousPhrases = lessonProgressRepository.getPhrasesToRemember()
        if (previousWords.isNotEmpty() || previousPhrases.isNotEmpty()) {
            val randomWord = previousWords.randomOrNull()
            val question = if (randomWord != null) {
                "Can you use the word '$randomWord' in a sentence?"
            } else {
                "Tell me something you remember from our last lesson."
            }
            speakAndShow(question)
            // Устанавливаем ожидаемый ответ (в свободной форме, но для оценки будем искать ключевые слова)
            _uiState.update { it.copy(currentExpectedPhrase = randomWord ?: "") }
        } else {
            // Нет предыдущих данных – переходим к основному уроку
            proceedToMainLesson()
        }
    }

    private suspend fun proceedToMainLesson() {
        _uiState.update { it.copy(lessonStage = LessonStage.LESSON_ACTIVE) }
        currentDialogueIndex = 0
        speakNextDialogueTurn()
    }

    private suspend fun speakNextDialogueTurn() {
        if (currentDialogueIndex >= currentTopicDialogue.size) {
            finishLesson()
            return
        }
        val turn = currentTopicDialogue[currentDialogueIndex]
        speakAndShow(turn.question)
        _uiState.update { it.copy(currentExpectedPhrase = turn.expectedAnswer) }
    }

    private fun loadDialogueForTopic(topic: LessonTopic) {
        currentTopicDialogue = when (topic) {
            LessonTopic.AIRPORT -> listOf(
                DialogueTurn("Hello, I'd like to book a flight to London.", "I would like to book a flight to London."),
                DialogueTurn("What time does the next flight depart?", "What time does the next flight leave?"),
                DialogueTurn("I prefer a window seat, please.", "I would prefer a window seat.")
            )
            LessonTopic.CUSTOMS -> listOf(
                DialogueTurn("What is the purpose of your visit?", "I am here for tourism."),
                DialogueTurn("Do you have anything to declare?", "No, I have nothing to declare."),
                DialogueTurn("How long will you stay?", "I will stay for one week.")
            )
            LessonTopic.HOTEL_BOOKING -> listOf(
                DialogueTurn("I would like to reserve a double room.", "I need a double room for two nights."),
                DialogueTurn("Does the room have a sea view?", "Is there a sea view from the room?"),
                DialogueTurn("What is the check-in time?", "When can I check in?")
            )
            LessonTopic.HOTEL_PAYMENT -> listOf(
                DialogueTurn("Can I pay by credit card?", "Is it possible to pay with a credit card?"),
                DialogueTurn("Is breakfast included in the price?", "Does the price include breakfast?"),
                DialogueTurn("Could you print the receipt for me?", "Please give me the receipt.")
            )
            LessonTopic.LOCAL_COMMUNICATION -> listOf(
                DialogueTurn("Excuse me, where is the nearest tube station?", "Could you tell me where the underground is?"),
                DialogueTurn("How do I get to Buckingham Palace?", "Which bus goes to Buckingham Palace?"),
                DialogueTurn("Thank you very much, you are so kind.", "Thanks a lot, you are very helpful.")
            )
        }
    }

    fun recordUserAnswer() {
        if (!_uiState.value.isLessonActive) return
        _uiState.update { it.copy(isRecording = true) }
        speechRecognitionHelper.startListening { pronunciation, grammar, recognizedText ->
            _uiState.update { it.copy(isRecording = false) }
            if (recognizedText.isNotBlank()) {
                viewModelScope.launch {   // <-- добавлен запуск корутины
                    processServerResult(recognizedText, pronunciation, grammar)
                }
            } else {
                speakAndShow("I didn't catch that. Please try again.")
            }
        }
    }

    private suspend fun processServerResult(answer: String, pronunciation: PronunciationResult, grammar: GrammarResult) {
        val currentStage = _uiState.value.lessonStage
        _uiState.update { it.copy(lastUserAnswer = answer) }

        val pronunciationFeedback = if (pronunciation.score > 0.7) "Good pronunciation!"
        else "Pronunciation errors: ${pronunciation.mispronouncedWords.joinToString()}"
        val grammarFeedback = if (grammar.score > 0.7) "Grammar looks good."
        else "Grammar errors: ${grammar.errors.joinToString()}"

        val newMessage = ConversationMessage(
            text = answer,
            isFromUser = true,
            pronunciationFeedback = pronunciationFeedback,
            grammarFeedback = grammarFeedback
        )
        _uiState.update { state ->
            state.copy(
                conversationMessages = state.conversationMessages + newMessage,
                lastPronunciationFeedback = pronunciationFeedback,
                lastGrammarFeedback = grammarFeedback
            )
        }

        if (pronunciation.score <= 0.7 || grammar.score <= 0.7) {
            val mistake = Mistake(
                userAnswer = answer,
                expected = _uiState.value.currentExpectedPhrase,
                pronunciationIssue = pronunciationFeedback,
                grammarIssue = grammarFeedback
            )
            userMistakes.add(mistake)
        }

        val words = answer.lowercase().split(Regex("\\W+"))
        words.forEach { word ->
            if (word.length > 3 && !commonWords.contains(word)) {
                newWords.add(word)
            }
        }

        when (currentStage) {
            LessonStage.CHECK_PREVIOUS -> {
                val score = evaluateReviewAnswer(answer)
                _uiState.update { it.copy(previousLessonScore = score) }
                lessonProgressRepository.saveLastLessonScore(score)
                speakAndShow("Thank you. Your review score is $score out of 5. Now let's continue with today's topic.")
                proceedToMainLesson()
            }
            LessonStage.LESSON_ACTIVE -> {
                val expected = _uiState.value.currentExpectedPhrase
                val isCorrect = expected.isBlank() || answer.contains(expected, ignoreCase = true)
                val feedback = if (isCorrect) "Good job!" else "Try to say: $expected"
                speakAndShow(feedback)
                currentDialogueIndex++
                if (currentDialogueIndex < currentTopicDialogue.size) speakNextDialogueTurn()
                else finishLesson()
            }
            else -> { /* Неактивный этап */ }
        }
    }

    private fun evaluateReviewAnswer(answer: String): Int {
        // Простейшая эвристика: ищем слова из списка запомненных
        val wordsToRemember = lessonProgressRepository.getWordsToRemember()
        var matches = 0
        wordsToRemember.forEach { word ->
            if (answer.lowercase().contains(word.lowercase())) matches++
        }
        val score = when {
            matches >= 3 -> 5
            matches == 2 -> 4
            matches == 1 -> 3
            answer.length > 10 -> 2
            else -> 1
        }
        return score
    }

    private suspend fun finishLesson() {
        stopTimer()

        // Исправлено: mistakesList - List<String>
        val mistakesList = userMistakes.map { it.userAnswer }
        val newWordsList = newWords.toList()
        val newPhrasesList = newPhrases.toList()

        // Вызов use case (он suspend, вызываем напрямую)
        val evaluation = evaluateLessonUseCase(
            lesson = currentLesson!!,
            mistakes = mistakesList,
            newWords = newWordsList,
            newPhrases = newPhrasesList
        )

        // Формируем строку для отчёта
        val mistakesSummary = if (mistakesList.isEmpty()) {
            "No major mistakes! Great job."
        } else {
            "You made ${mistakesList.size} mistakes. Here are some: ${mistakesList.take(3)}"
        }

        val report = """
        Lesson finished. Time is up.
        $mistakesSummary
        New words: ${evaluation.newWords.joinToString()}
        New phrases: ${evaluation.newPhrases.joinToString()}
        Score: ${evaluation.score}/5
    """.trimIndent()
        speakAndShow(report)

        // Сохраняем данные для следующего урока (эти функции suspend)
        lessonProgressRepository.addWordsToRemember(newWordsList)
        lessonProgressRepository.addPhrasesToRemember(newPhrasesList)

        _uiState.update {
            it.copy(
                isLessonActive = false,
                lessonStage = LessonStage.FINISHED,
                errorsSummary = mistakesSummary,   // <-- исправлено: передаём String
                wordsToRemember = newWordsList,
                phrasesToRemember = newPhrasesList
            )
        }
    }

    private fun speakAndShow(text: String) {
        // Добавляем сообщение в историю (для отображения на экране)
        val message = ConversationMessage(text = text, isFromUser = false)
        _uiState.update { state ->
            state.copy(conversationMessages = state.conversationMessages + message)
        }
        // Озвучивание
        if (tts?.isSpeaking == true) tts?.stop()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    private fun startTimer() {
        lessonTimer?.cancel()
        lessonTimer = object : CountDownTimer(_uiState.value.timeRemainingSec * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = (millisUntilFinished / 1000).toInt()
                _uiState.update { it.copy(timeRemainingSec = seconds) }
                if (seconds <= 0) {
                    viewModelScope.launch { finishLesson() }   // <-- запуск корутины
                }
            }
            override fun onFinish() {
                viewModelScope.launch { finishLesson() }       // <-- запуск корутины
            }
        }.start()
    }

    private fun stopTimer() {
        lessonTimer?.cancel()
        lessonTimer = null
    }

    private fun resetLessonState() {
        stopTimer()
        userMistakes.clear()
        newWords.clear()
        newPhrases.clear()
        currentDialogueIndex = 0
        currentTopicDialogue = emptyList()
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        lessonTimer?.cancel()
    }

    // Вспомогательные внутренние классы
    data class DialogueTurn(val question: String, val expectedAnswer: String)
    data class Mistake(val userAnswer: String, val expected: String, val pronunciationIssue: String, val grammarIssue: String)

    companion object {
        private val commonWords = setOf("the", "and", "to", "of", "a", "in", "is", "it", "you", "that", "he", "was", "for", "on", "are", "with", "as", "i", "his", "they", "be", "at", "one", "have", "this", "from", "or", "had", "by", "hot", "word", "but", "what", "some", "we", "can", "out", "other", "were", "all", "your", "when", "up", "use", "how", "said", "an", "each", "she", "which", "do", "their", "time", "if", "will", "way", "about", "many", "then", "them", "would", "write", "like", "so", "these", "her", "long", "make", "thing", "see", "him", "two", "has", "look", "more", "day", "could", "go", "come", "did", "my", "sound", "no", "most", "number", "who", "over", "know", "water", "than", "call", "first", "people", "down", "side", "been", "now", "find", "any", "new", "work", "part", "take", "get", "place", "made", "live", "where", "after", "back", "little", "only", "round", "man", "year", "came", "show", "every", "good", "me", "give", "our", "under", "name", "very", "through", "just", "form", "much", "great", "think", "say", "help", "low", "line", "before", "turn", "cause", "same", "mean", "differ", "move", "right", "boy", "old", "too", "does", "tell", "sentence", "set", "three", "want", "air", "well", "also", "play", "small", "end", "put", "home", "read", "hand", "port", "large", "spell", "add", "even", "land", "here", "must", "big", "high", "such", "follow", "act", "why", "ask", "men", "change", "went", "light", "kind", "off", "need", "house", "picture", "try", "us", "again", "animal", "point", "mother", "world", "near", "build", "self", "earth", "father", "head", "stand", "own", "page", "should", "country", "found", "answer", "school", "grow", "study", "still", "learn", "plant", "cover", "food", "sun", "four", "thought", "let", "keep", "eye", "never", "last", "door", "between", "city", "tree", "cross", "since", "hard", "start", "might", "story", "saw", "far", "sea", "draw", "left", "late", "run", "don't", "while", "press", "close", "night", "real", "life", "few", "stop", "open", "seem", "together", "next", "white", "children", "begin", "got", "walk", "example", "ease", "paper", "often", "always", "music", "those", "both", "mark", "book", "letter", "until", "mile", "river", "car", "feet", "care", "second", "group", "carry", "took", "rain", "eat", "room", "friend", "began", "idea", "fish", "mountain", "north", "once", "base", "hear", "horse", "cut", "sure", "watch", "color", "face", "wood", "main", "enough", "plain", "girl", "usual", "young", "ready", "above", "ever", "red", "list", "though", "feel", "talk", "bird", "soon", "body", "dog", "family", "direct", "pose", "leave", "song", "measure", "state", "product", "black", "short", "numeral", "class", "wind", "question", "happen", "complete", "ship", "area", "half", "rock", "order", "fire", "south", "problem", "piece", "told", "knew", "pass", "since", "top", "whole", "king", "space", "heard", "best", "hour", "better", "true", "during", "hundred", "five", "remember", "step", "early", "hold", "west", "ground", "interest", "reach", "fast", "verb", "sing", "listen", "six", "table", "travel", "less", "morning", "ten", "simple", "several", "vowel", "toward", "war", "lay", "against", "pattern", "slow", "center", "love", "person", "money", "serve", "appear", "road", "map", "science", "rule", "govern", "pull", "cold", "notice", "voice", "fall", "power", "town", "fine", "certain", "fly", "unit", "lead", "cry", "dark", "machine", "note", "wait", "plan", "figure", "star", "box", "noun", "field", "rest", "correct", "able", "pound", "done", "beauty", "drive", "stood", "contain", "front", "teach", "week", "final", "gave", "green", "oh", "quick", "develop", "sleep", "warm", "free", "minute", "strong", "special", "mind", "behind", "clear", "tail", "produce", "fact", "street", "inch", "lot", "nothing", "course", "stay", "wheel", "full", "force", "blue", "object", "decide", "surface", "deep", "moon", "island", "foot", "yet", "busy", "test", "record", "boat", "common", "gold", "possible", "plane", "age", "dry", "wonder", "laugh", "thousand", "ago", "ran", "check", "game", "shape", "yes", "hot", "miss", "brought", "heat", "snow", "bed", "bring", "sit", "perhaps", "fill", "east", "weight", "language", "among", "grand", "ball", "yet", "wave", "drop", "heart", "am", "present", "heavy", "dance", "engine", "position", "arm", "wide", "sail", "material", "fraction", "forest", "sit", "race", "window", "store", "summer", "train", "sleep", "prove", "lone", "leg", "exercise", "wall", "catch", "mount", "wish", "sky", "board", "joy", "winter", "sat", "written", "wild", "instrument", "kept", "glass", "grass", "cow", "job", "edge", "sign", "visit", "past", "soft", "fun", "bright", "gas", "weather", "month", "million", "bear", "finish", "happy", "hope", "flower", "clothe", "strange", "gone", "trade", "melody", "trip", "office", "receive", "row", "mouth", "exact", "symbol", "die", "least", "trouble", "shout", "except", "wrote", "seed", "tone", "join", "suggest", "clean", "break", "lady", "yard", "rise", "bad", "blow", "oil", "blood", "touch", "grew", "cent", "mix", "team", "wire", "cost", "lost", "brown", "wear", "garden", "equal", "sent", "choose", "fell", "fit", "flow", "fair", "bank", "collect", "save", "control", "decimal", "hear", "else", "quite", "broke", "case", "middle", "kill", "son", "lake", "moment", "scale", "loud", "spring", "observe", "child", "straight", "consonant", "nation", "dictionary", "milk", "speed", "method", "organ", "pay", "age", "section", "dress", "cloud", "surprise", "quiet", "stone", "tiny", "climb", "cool", "design", "poor", "lot", "experiment", "bottom", "key", "iron", "single", "stick", "flat", "twenty", "skin", "smile", "crease", "hole", "trade", "plant", "steady", "calm", "fire", "south", "north", "hunger", "dance", "engine", "mere", "unit", "anyone", "button", "spoke", "mile", "river", "star", "sleep", "wall", "catch", "mount", "wish", "sky", "board", "joy", "winter", "sat", "written", "wild", "instrument", "kept", "glass", "grass", "cow", "job", "edge", "sign", "visit", "past", "soft", "fun", "bright", "gas", "weather", "month", "million", "bear", "finish", "happy", "hope", "flower", "clothe", "strange", "gone", "trade", "melody", "trip", "office", "receive", "row", "mouth", "exact", "symbol", "die", "least", "trouble", "shout", "except", "wrote", "seed", "tone", "join", "suggest", "clean", "break", "lady", "yard", "rise", "bad", "blow", "oil", "blood", "touch", "grew", "cent", "mix", "team", "wire", "cost", "lost", "brown", "wear", "garden", "equal", "sent", "choose", "fell", "fit", "flow", "fair", "bank", "collect", "save", "control", "decimal", "hear", "else", "quite", "broke", "case", "middle", "kill", "son", "lake", "moment", "scale", "loud", "spring", "observe", "child", "straight", "consonant", "nation", "dictionary", "milk", "speed", "method", "organ", "pay", "age", "section", "dress", "cloud", "surprise", "quiet", "stone", "tiny", "climb", "cool", "design", "poor", "lot", "experiment", "bottom", "key", "iron", "single", "stick", "flat", "twenty", "skin", "smile", "crease", "hole", "trade", "plant", "steady", "calm")
    }
}

// Вспомогательные классы-заглушки (в реальном приложении их реализуют полноценно)
class SpeechRecognitionHelper(
    private val context: Context,
    private val serverApi: ServerApi
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var isListening = false

    fun startListening(onResult: (PronunciationResult, GrammarResult, String) -> Unit) {
        if (isListening) return
        isListening = true

        // Инициализируем MediaRecorder для записи аудио
        startAudioRecording()

        // Инициализируем SpeechRecognizer
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                stopAudioRecording()
            }
            override fun onError(error: Int) {
                isListening = false
                val errorMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                    else -> "Recognition error: $error"
                }
                onResult(
                    PronunciationResult(0.0, errorMessage, emptyList()),
                    GrammarResult(0.0, listOf(errorMessage), emptyList()),
                    ""
                )
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val recognizedText = matches?.firstOrNull() ?: ""

                val audioData = getRecordedAudioBytes()

                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        val response = serverApi.analyzeAudio(audioData, recognizedText)
                        onResult(response.pronunciation, response.grammar, recognizedText)
                    } catch (e: Exception) {
                        onResult(
                            PronunciationResult(0.0, "Server error: ${e.message}", emptyList()),
                            GrammarResult(0.0, listOf("Server error"), emptyList()),
                            recognizedText
                        )
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    @SuppressLint("Deprecation")
    private fun startAudioRecording() {
        try {
            audioFile = File(context.cacheDir, "temp_audio_${System.currentTimeMillis()}.3gp")
            mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopAudioRecording() {
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getRecordedAudioBytes(): ByteArray {
        val file = audioFile ?: return ByteArray(0)
        return try {
            FileInputStream(file).use { inputStream ->
                ByteArrayOutputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                    outputStream.toByteArray()
                }
            }
        } catch (e: Exception) {
            ByteArray(0)
        } finally {
            file.delete()
        }
    }

    fun stopListening() {
        if (isListening) {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
            stopAudioRecording()
            isListening = false
        }
    }
}

class LessonProgressRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("lesson_progress", Context.MODE_PRIVATE)
    fun getLastLessonScore(): Int = prefs.getInt("last_score", 0)
    fun saveLastLessonScore(score: Int) = prefs.edit { putInt("last_score", score) }
    fun getWordsToRemember(): List<String> = prefs.getStringSet("words", emptySet())?.toList() ?: emptyList()
    fun getPhrasesToRemember(): List<String> = prefs.getStringSet("phrases", emptySet())?.toList() ?: emptyList()
    suspend fun addWordsToRemember(words: List<String>) {
        val current = getWordsToRemember().toMutableSet()
        current.addAll(words)
        prefs.edit { putStringSet("words", current) }
    }
    suspend fun addPhrasesToRemember(phrases: List<String>) {
        val current = getPhrasesToRemember().toMutableSet()
        current.addAll(phrases)
        prefs.edit { putStringSet("phrases", current) }
    }

}