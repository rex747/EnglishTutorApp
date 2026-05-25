package com.example.englishtutorapp.domain.usecase

import com.example.englishtutorapp.data.repository.LessonRepository
import com.example.englishtutorapp.domain.model.Lesson
import com.example.englishtutorapp.domain.model.LessonEvaluation
import com.example.englishtutorapp.presentation.viewmodel.LessonProgressRepository

class EvaluateLessonUseCase(
    private val lessonRepository: LessonRepository,
    private val lessonProgressRepository: LessonProgressRepository
) {
    suspend operator fun invoke(
        lesson: Lesson,
        mistakes: List<String>,
        newWords: List<String>,
        newPhrases: List<String>
    ): LessonEvaluation {
        // Вычисляем оценку на основе количества ошибок
        val score = calculateScore(mistakes)

        // Сохраняем данные для следующего урока
        lessonProgressRepository.saveLastLessonScore(score)
        lessonProgressRepository.addWordsToRemember(newWords)
        lessonProgressRepository.addPhrasesToRemember(newPhrases)

        // Обновляем текущий урок в базе данных (Room)
        val updatedLesson = lesson.copy(
            grade = score,
            errors = mistakes,
            newWords = newWords,
            completed = true
        )
        lessonRepository.saveLesson(updatedLesson)

        return LessonEvaluation(
            score = score,
            mistakes = mistakes,
            newWords = newWords,
            newPhrases = newPhrases
        )
    }

    private fun calculateScore(mistakes: List<String>): Int {
        return when (mistakes.size) {
            0 -> 5
            1, 2 -> 4
            3, 4 -> 3
            5, 6 -> 2
            else -> 1
        }
    }
}