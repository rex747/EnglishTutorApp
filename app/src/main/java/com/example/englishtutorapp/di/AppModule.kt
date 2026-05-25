package com.example.englishtutorapp.di

import com.example.englishtutorapp.data.local.AppDatabase
import com.example.englishtutorapp.data.local.remote.ServerApi
import com.example.englishtutorapp.data.repository.LessonRepository
import com.example.englishtutorapp.data.repository.UserRepository
import com.example.englishtutorapp.domain.service.SpeechRecognitionService
import com.example.englishtutorapp.domain.service.SpeechSynthesisService
import com.example.englishtutorapp.domain.usecase.*
import com.example.englishtutorapp.presentation.viewmodel.MainViewModel
import com.example.englishtutorapp.presentation.viewmodel.LessonViewModel
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import com.example.englishtutorapp.presentation.viewmodel.SpeechRecognitionHelper
import com.example.englishtutorapp.presentation.viewmodel.LessonProgressRepository
import org.koin.core.module.dsl.viewModel

val appModule = module {
    single { AppDatabase.getInstance(androidContext()) }
    single { ServerApi() }
    single { SpeechRecognitionHelper(androidContext(), get()) }
    single { LessonRepository(get()) }
    single { AppDatabase.getInstance(androidContext()).userProgressDao() }
    single { AppDatabase.getInstance(androidContext()).vocabularyDao() }
    single { UserRepository(get(), get()) }
    single { LessonProgressRepository(androidContext()) }
    single { SpeechRecognitionService(androidContext()) }
    single { SpeechSynthesisService() }
    single { StartLessonUseCase(get(), get()) }
    single { AnalyzePronunciationUseCase(get()) }
    single { GenerateConversationUseCase(get()) }
    single { CheckGrammarUseCase(get()) }
    single { EvaluateLessonUseCase(get(), get()) }  // lessonRepository, lessonProgressRepository


    viewModel {
        LessonViewModel(get(),
            get(),
            get(),
            get(),
            get(),
            speechSynthesisService = get(),
            speechRecognitionService = get()

        )
    }

}