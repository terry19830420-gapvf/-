package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceLangCode: String,
    val targetLangCode: String,
    val sourceText: String,
    val translatedText: String,
    val translationSource: String = "offline",
    val isStarred: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "phrasebook_items")
data class PhrasebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryKey: String,
    val zhTwText: String,
    val viText: String,
    val note: String = "",
    val isStarred: Boolean = false,
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
