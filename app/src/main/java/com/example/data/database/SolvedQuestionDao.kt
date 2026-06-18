package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SolvedQuestionDao {
    @Query("SELECT * FROM solved_questions ORDER BY timestamp DESC")
    fun getAllQuestions(): Flow<List<SolvedQuestion>>

    @Query("SELECT * FROM solved_questions WHERE subject = :subject ORDER BY timestamp DESC")
    fun getQuestionsBySubject(subject: String): Flow<List<SolvedQuestion>>

    @Query("SELECT * FROM solved_questions WHERE questionText LIKE '%' || :query || '%' OR explanation LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchQuestions(query: String): Flow<List<SolvedQuestion>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: SolvedQuestion): Long

    @Delete
    suspend fun deleteQuestion(question: SolvedQuestion)

    @Query("DELETE FROM solved_questions WHERE id = :id")
    suspend fun deleteQuestionById(id: Long)
}
