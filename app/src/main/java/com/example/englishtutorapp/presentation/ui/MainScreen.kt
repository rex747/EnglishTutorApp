package com.example.englishtutorapp.presentation.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.englishtutorapp.presentation.viewmodel.LessonUiState
import com.example.englishtutorapp.presentation.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Запрос разрешений на микрофон, если ещё не даны
    val hasRecordPermission = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    Scaffold(
        modifier = Modifier.background(Color(0xFFF5F5F5)), // например, светло-серый
        topBar = {
            TopAppBar(
                title = { Text("English Tutor") },
                colors = TopAppBarDefaults.mediumTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        floatingActionButton = {
            if (uiState.isLessonActive && !uiState.isRecording) {
                FloatingActionButton(
                    onClick = {
                        if (hasRecordPermission) {
                            viewModel.recordUserAnswer()
                        } else {
                            // Запросить разрешение через ActivityResult (упрощённо)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Record answer")
                }
            } else if (uiState.isRecording) {
                FloatingActionButton(
                    onClick = { /* Отмена записи – можно добавить */ },
                    containerColor = MaterialTheme.colorScheme.error
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop recording")
                }
            } else if (!uiState.isLessonActive) {
                FloatingActionButton(
                    onClick = { viewModel.startLesson() },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Start lesson")
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Информационная панель
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (uiState.currentTopic != null) {
                        Text(
                            text = "Topic: ${uiState.currentTopic!!.displayName}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(text = "Time remaining: ${uiState.timeRemainingSec / 60}:${uiState.timeRemainingSec % 60}")
                    if (uiState.previousLessonScore != null) {
                        Text(text = "Last lesson score: ${uiState.previousLessonScore}/5")
                    }
                    if (uiState.lastPronunciationFeedback.isNotEmpty()) {
                        Text(text = "Pronunciation: ${uiState.lastPronunciationFeedback}", color = Color(0xFF2E7D32))
                    }
                    if (uiState.lastGrammarFeedback.isNotEmpty()) {
                        Text(text = "Grammar: ${uiState.lastGrammarFeedback}", color = Color(0xFFB71C1C))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Лента диалога
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState
            ) {
                items(uiState.conversationMessages) { message ->
                    MessageBubble(message.text, message.isFromUser)
                    if (message.pronunciationFeedback.isNotEmpty() || message.grammarFeedback.isNotEmpty()) {
                        Row(modifier = Modifier.padding(start = if (message.isFromUser) 0.dp else 48.dp, top = 4.dp, bottom = 8.dp)) {
                            if (message.pronunciationFeedback.isNotEmpty())
                                Text(text = message.pronunciationFeedback, fontSize = MaterialTheme.typography.bodySmall.fontSize, color = Color.Gray)
                            if (message.grammarFeedback.isNotEmpty())
                                Text(text = message.grammarFeedback, fontSize = MaterialTheme.typography.bodySmall.fontSize, color = Color.Gray, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }

            // Выносим LaunchedEffect за пределы LazyColumn
            LaunchedEffect(uiState.conversationMessages.size) {
                listState.animateScrollToItem(uiState.conversationMessages.size - 1)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Отображение текущего ожидаемого ответа (для подсказки)
            if (uiState.currentExpectedPhrase.isNotBlank() && uiState.lessonStage.name != "WELCOME") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Text(
                        text = "Hint: ${uiState.currentExpectedPhrase}",
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Если урок окончен, показываем резюме
            if (!uiState.isLessonActive && uiState.errorsSummary.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Lesson completed! Summary:", fontWeight = FontWeight.Bold)
                        Text(uiState.errorsSummary)
                        if (uiState.wordsToRemember.isNotEmpty()) {
                            Text("New words: ${uiState.wordsToRemember.joinToString()}")
                        }
                        if (uiState.phrasesToRemember.isNotEmpty()) {
                            Text("New phrases: ${uiState.phrasesToRemember.joinToString()}")
                        }
                        Button(
                            onClick = { viewModel.startLesson() },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Start new lesson")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageBubble(text: String, isUser: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            tonalElevation = 2.dp,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}