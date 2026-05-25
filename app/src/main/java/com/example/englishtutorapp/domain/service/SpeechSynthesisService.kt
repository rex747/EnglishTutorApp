package com.example.englishtutorapp.domain.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import kotlinx.coroutines.*
import java.io.File

class SpeechSynthesisService {
    private var currentAudioTrack: AudioTrack? = null
    private var currentMediaPlayer: MediaPlayer? = null
    private var isPlaying = false

    suspend fun synthesizeToFile(text: String, outputFile: File): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder(
                    "espeak-ng",
                    "-v", "en-us",
                    "-w", outputFile.absolutePath,
                    text
                ).start()
                process.waitFor()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

    suspend fun playFile(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            // Используем MediaPlayer для воспроизведения
            currentMediaPlayer?.release()
            currentMediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
                setOnCompletionListener {
                    this@SpeechSynthesisService.isPlaying = false
                    currentMediaPlayer = null
                }
            }
            isPlaying = true
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun speak(text: String): Boolean {
        stop() // Останавливаем предыдущее воспроизведение
        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("tts", ".wav")
        }
        val success = synthesizeToFile(text, tempFile)
        if (success) {
            playFile(tempFile)
            tempFile.deleteOnExit()
        }
        return success
    }

    fun stop() {
        // Останавливаем воспроизведение через MediaPlayer или AudioTrack
        currentMediaPlayer?.apply {
            if (isPlaying) {
                stop()
            }
            release()
        }
        currentMediaPlayer = null
        currentAudioTrack?.apply {
            if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                stop()
            }
            release()
        }
        currentAudioTrack = null
        isPlaying = false
    }
}