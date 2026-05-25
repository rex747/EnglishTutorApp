package com.example.englishtutorapp.domain.service

import android.content.Context
import kotlinx.coroutines.*
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.IOException

class SpeechRecognitionService(private val context: Context) {
    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var recognizer: Recognizer? = null

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            StorageService.unpack(context, "vosk-model-small-en-us-0.15", "models",
                { model ->
                    this@SpeechRecognitionService.model = model
                    recognizer = Recognizer(model, 16000f)
                },
                { e -> e.printStackTrace() })
            true
        } catch (e: IOException) {
            e.printStackTrace()
            false
        }
    }

    suspend fun startListening(
        onResult: (String) -> Unit,
        onPartialResult: ((String) -> Unit)?
    ): Boolean = withContext(Dispatchers.Main) {
        if (recognizer == null) {
            recognizer = Recognizer(model, 16000f)
        }
        speechService = SpeechService(recognizer, 16000f)
        speechService?.startListening(object : RecognitionListener {
            override fun onResult(hypothesis: String?) {
                val text = hypothesis?.let {
                    JSONObject(it).optString("text")
                } ?: ""
                onResult(text)
            }

            override fun onPartialResult(hypothesis: String?) {
                val text = hypothesis?.let {
                    JSONObject(it).optString("partial")
                } ?: ""
                onPartialResult?.invoke(text)
            }

            override fun onFinalResult(hypothesis: String?) {
                onResult(hypothesis ?: "")
            }

            override fun onError(exception: Exception?) {
                exception?.printStackTrace()
            }

            override fun onTimeout() {}
        })
        true
    }

    fun stopListening() {
        speechService?.stop()     // Останавливаем распознавание, если оно активно
        speechService?.shutdown() // Освобождаем ресурсы сервиса
    }

    fun release() {
        speechService?.stop()
        speechService?.shutdown() // Вместо .release()
        speechService = null
        recognizer?.close()
        model?.close()
    }
}