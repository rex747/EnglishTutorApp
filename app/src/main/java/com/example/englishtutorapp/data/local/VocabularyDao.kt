package com.example.englishtutorapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface VocabularyDao {
    @Insert
    suspend fun insertWord(word: VocabularyEntity)

    @Query("SELECT * FROM vocabulary WHERE userId = :userId")
    suspend fun getWordsByUser(userId: String): List<VocabularyEntity>
}