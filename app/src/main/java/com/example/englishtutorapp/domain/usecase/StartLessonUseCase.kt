package com.example.englishtutorapp.domain.usecase

import com.example.englishtutorapp.data.repository.LessonRepository
import com.example.englishtutorapp.data.repository.UserRepository
import com.example.englishtutorapp.domain.model.Lesson
import java.util.*

class StartLessonUseCase(
    private val lessonRepository: LessonRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(): Lesson {
        // 1. Получаем последний завершённый урок (completed == true)
        val lastLesson = lessonRepository.getLastCompletedLesson()

        // 2. Определяем тему следующего урока
        val newTopic = selectNextTopic(lastLesson?.topic)

        // 3. Создаём новый урок с пустыми данными
        val lesson = Lesson(
            id = UUID.randomUUID().toString(),
            date = System.currentTimeMillis(),
            topic = newTopic,
            errors = emptyList(),       // ошибки появятся после выполнения урока
            newWords = emptyList(),     // новые слова появятся после урока
            grade = null,               // оценка выставляется после завершения
            completed = false           // урок ещё не завершён
        )

        // 4. Сохраняем в БД
        lessonRepository.saveLesson(lesson)
        return lesson
    }

    private fun selectNextTopic(previousTopic: String?): String {
        val topics = listOf(
            "Booking tickets at the airport",
            "Passing customs control",
            "Hotel reservation",
            "Paying at the hotel",
            "Communicating with locals (Thailand)"
        )
        return if (previousTopic == null || previousTopic !in topics) {
            topics.first()
        } else {
            val index = topics.indexOf(previousTopic)
            topics[(index + 1) % topics.size]
        }
    }
}