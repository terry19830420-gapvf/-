package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ConversationMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ConversationMessageEntity): Long

    @Query("UPDATE conversation_messages SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: Long, starred: Boolean)

    @Query("DELETE FROM conversation_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM conversation_messages")
    suspend fun clearAll()
}

@Dao
interface PhrasebookDao {
    @Query("SELECT * FROM phrasebook_items ORDER BY isCustom DESC, isStarred DESC, id ASC")
    fun observeAll(): Flow<List<PhrasebookEntity>>

    @Query("SELECT COUNT(*) FROM phrasebook_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(phrase: PhrasebookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(phrases: List<PhrasebookEntity>)

    @Query("UPDATE phrasebook_items SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: Long, starred: Boolean)

    @Query("DELETE FROM phrasebook_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM phrasebook_items WHERE zhTwText = :zh AND viText = :vi LIMIT 1")
    suspend fun findExact(zh: String, vi: String): PhrasebookEntity?
}
