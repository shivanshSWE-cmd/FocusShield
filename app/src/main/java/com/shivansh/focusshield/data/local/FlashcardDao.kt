package com.shivansh.focusshield.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FlashcardDao {

    @Query("SELECT * FROM flashcards ORDER BY dueEpochMillis ASC, id ASC")
    fun observeAllFlashcards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards ORDER BY dueEpochMillis ASC, id ASC")
    suspend fun getAllFlashcards(): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE dueEpochMillis <= :nowMillis ORDER BY dueEpochMillis ASC LIMIT :limit")
    suspend fun getDueFlashcards(nowMillis: Long, limit: Int = 10): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomFlashcards(limit: Int): List<FlashcardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcard(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcards(cards: List<FlashcardEntity>)

    @Update
    suspend fun updateFlashcard(card: FlashcardEntity)

    @Delete
    suspend fun deleteFlashcard(card: FlashcardEntity)
}
