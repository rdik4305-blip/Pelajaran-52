package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "solved_questions")
data class SolvedQuestion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val subject: String,
    val imagePath: String?,
    val questionText: String?,
    val explanation: String,
    val finalAnswer: String
)
