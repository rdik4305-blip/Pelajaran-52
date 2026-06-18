package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.api.GeminiContent
import com.example.data.api.GeminiPart
import com.example.data.api.GeminiRequest
import com.example.data.api.InlineData
import com.example.data.api.RetrofitClient
import com.example.data.database.SolvedQuestion
import com.example.data.database.SolvedQuestionDao
import com.example.data.model.Account
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class QuestionSolverRepository(
    private val context: Context,
    private val solvedQuestionDao: SolvedQuestionDao
) {
    companion object {
        private const val PREFS_NAME = "solver_sub_prefs"
        private const val KEY_PLAN = "active_plan"
        private const val KEY_LIMIT = "free_limit_remaining"
        private const val KEY_LAST_RESET = "last_limit_reset_day"
        private const val KEY_ACTIVE_ACCOUNT_ID = "active_account_id"
        private const val KEY_CUSTOM_ACCOUNTS = "custom_accounts_json"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (!prefs.contains("seeded_defaults_v1")) {
            prefs.edit().apply {
                putString("${KEY_PLAN}_acc_1", "Premium Bulanan")
                putInt("free_limit_remaining_acc_1", 9999)
                putInt("study_streak_count_acc_1", 12)
                putInt("solved_questions_count_acc_1", 148)
                
                putString("${KEY_PLAN}_acc_2", "Gratis")
                putInt("free_limit_remaining_acc_2", 2)
                putInt("study_streak_count_acc_2", 5)
                putInt("solved_questions_count_acc_2", 42)
                
                putString("${KEY_PLAN}_acc_3", "Premium Tahunan")
                putInt("free_limit_remaining_acc_3", 9999)
                putInt("study_streak_count_acc_3", 8)
                putInt("solved_questions_count_acc_3", 105)
                
                putString("${KEY_PLAN}_acc_4", "Gratis")
                putInt("free_limit_remaining_acc_4", 3)
                putInt("study_streak_count_acc_4", 2)
                putInt("solved_questions_count_acc_4", 15)
                
                putBoolean("seeded_defaults_v1", true)
                apply()
            }
        }
    }

    fun getActiveAccountId(): String? {
        return prefs.getString(KEY_ACTIVE_ACCOUNT_ID, null)
    }

    fun setActiveAccountId(id: String?) {
        if (id == null) {
            prefs.edit().remove(KEY_ACTIVE_ACCOUNT_ID).apply()
        } else {
            prefs.edit().putString(KEY_ACTIVE_ACCOUNT_ID, id).apply()
        }
    }

    fun getAccounts(): List<Account> {
        val defaultList = listOf(
            Account("acc_1", "Nabila Azzahra", "nabila@smaprestasi.sch.id", "SMA 3 Yogyakarta", "#3B82F6"),
            Account("acc_2", "Doni Setiawan", "doni.setiawan@smpcerdas.sch.id", "SMP 5 Surabaya", "#10B981"),
            Account("acc_3", "Clara Melati", "clara.melati@sdmaju.sch.id", "SD Utama Jakarta", "#EC4899"),
            Account("acc_4", "Rian Hidayat", "rian.h@unpar.ac.id", "Universitas Katolik Parahyangan", "#8B5CF6")
        ).filter { !prefs.getBoolean("is_deleted_${it.id}", false) }

        val customJson = prefs.getString(KEY_CUSTOM_ACCOUNTS, null) ?: return defaultList
        return try {
            val list = defaultList.toMutableList()
            val array = JSONArray(customJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                if (prefs.getBoolean("is_deleted_$id", false)) continue

                val name = obj.getString("name")
                val email = obj.getString("email")
                val school = obj.getString("school")
                val avatarColorHex = obj.getString("avatarColorHex")
                
                val existingIndex = list.indexOfFirst { it.id == id }
                val newAcc = Account(id, name, email, school, avatarColorHex)
                if (existingIndex != -1) {
                    list[existingIndex] = newAcc
                } else {
                    list.add(newAcc)
                }
            }
            list
        } catch (e: Exception) {
            defaultList
        }
    }

    fun addAccount(account: Account) {
        val customJson = prefs.getString(KEY_CUSTOM_ACCOUNTS, null)
        val array = if (customJson != null) {
            try {
                JSONArray(customJson)
            } catch (e: Exception) {
                JSONArray()
            }
        } else {
            JSONArray()
        }

        val obj = JSONObject().apply {
            put("id", account.id)
            put("name", account.name)
            put("email", account.email)
            put("school", account.school)
            put("avatarColorHex", account.avatarColorHex)
        }
        array.put(obj)
        prefs.edit().putString(KEY_CUSTOM_ACCOUNTS, array.toString()).apply()
    }

    fun updateAccount(updated: Account) {
        // If it's a default account, we save it as custom override to preserve editing
        val customJson = prefs.getString(KEY_CUSTOM_ACCOUNTS, null)
        val array = if (customJson != null) {
            try {
                JSONArray(customJson)
            } catch (e: Exception) {
                JSONArray()
            }
        } else {
            JSONArray()
        }

        val newArray = JSONArray()
        var foundInCustom = false
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            if (obj.getString("id") == updated.id) {
                val newObj = JSONObject().apply {
                    put("id", updated.id)
                    put("name", updated.name)
                    put("email", updated.email)
                    put("school", updated.school)
                    put("avatarColorHex", updated.avatarColorHex)
                }
                newArray.put(newObj)
                foundInCustom = true
            } else {
                newArray.put(obj)
            }
        }
        
        if (!foundInCustom) {
            val newObj = JSONObject().apply {
                put("id", updated.id)
                put("name", updated.name)
                put("email", updated.email)
                put("school", updated.school)
                put("avatarColorHex", updated.avatarColorHex)
            }
            newArray.put(newObj)
        }
        prefs.edit().putString(KEY_CUSTOM_ACCOUNTS, newArray.toString()).apply()
    }

    fun deleteAccount(accountId: String) {
        prefs.edit().putBoolean("is_deleted_$accountId", true).apply()
        
        val customJson = prefs.getString(KEY_CUSTOM_ACCOUNTS, null)
        if (customJson != null) {
            try {
                val array = JSONArray(customJson)
                val newArray = JSONArray()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    if (obj.getString("id") != accountId) {
                        newArray.put(obj)
                    }
                }
                prefs.edit().putString(KEY_CUSTOM_ACCOUNTS, newArray.toString()).apply()
            } catch (e: Exception) {
                // ignore
            }
        }
        
        if (getActiveAccountId() == accountId) {
            setActiveAccountId(null)
        }
    }

    fun getPlanForAccount(accountId: String): String {
        return prefs.getString("${KEY_PLAN}_$accountId", "Gratis") ?: "Gratis"
    }

    fun getStreakForAccount(accountId: String): Int {
        return prefs.getInt("study_streak_count_$accountId", 1)
    }

    fun getSolvedCountForAccount(accountId: String): Int {
        return prefs.getInt("solved_questions_count_$accountId", 0)
    }

    fun incrementSolvedCountForActiveAccount() {
        val activeId = getActiveAccountId() ?: return
        val current = prefs.getInt("solved_questions_count_$activeId", 0)
        prefs.edit().putInt("solved_questions_count_$activeId", current + 1).apply()
    }

    fun getActivePlan(): String {
        val activeId = getActiveAccountId() ?: "acc_global"
        return prefs.getString("${KEY_PLAN}_$activeId", "Gratis") ?: "Gratis"
    }

    fun setActivePlan(plan: String) {
        val activeId = getActiveAccountId() ?: "acc_global"
        prefs.edit().putString("${KEY_PLAN}_$activeId", plan).apply()
    }

    fun getRemainingLimit(): Int {
        val activeId = getActiveAccountId() ?: "acc_global"
        if (getActivePlan() != "Gratis") {
            return 9999
        }
        val lastResetKey = "last_limit_reset_day_$activeId"
        val limitKey = "${KEY_LIMIT}_$activeId"
        
        val lastReset = prefs.getLong(lastResetKey, 0)
        val today = System.currentTimeMillis() / (1000 * 60 * 60 * 24)
        val lastResetDay = lastReset / (1000 * 60 * 60 * 24)
        if (today > lastResetDay) {
            prefs.edit()
                .putInt(limitKey, 3)
                .putLong(lastResetKey, System.currentTimeMillis())
                .apply()
            return 3
        }
        return prefs.getInt(limitKey, 3)
    }

    fun decrementRemainingLimit() {
        val activeId = getActiveAccountId() ?: "acc_global"
        val limitKey = "${KEY_LIMIT}_$activeId"
        val current = getRemainingLimit()
        if (current > 0 && current < 9999) {
            prefs.edit().putInt(limitKey, current - 1).apply()
        }
    }

    fun resetFreeLimit() {
        val activeId = getActiveAccountId() ?: "acc_global"
        val limitKey = "${KEY_LIMIT}_$activeId"
        prefs.edit().putInt(limitKey, 3).apply()
    }

    fun getStudyStreak(): Int {
        val activeId = getActiveAccountId() ?: "acc_global"
        return prefs.getInt("study_streak_count_$activeId", 1)
    }

    fun checkAndIncrementStreak() {
        val activeId = getActiveAccountId() ?: "acc_global"
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val todayStr = sdf.format(Date())
        val lastActiveKey = "study_last_active_date_$activeId"
        val streakKey = "study_streak_count_$activeId"
        val lastActiveStr = prefs.getString(lastActiveKey, "") ?: ""
        
        if (lastActiveStr.isEmpty()) {
            val defaultCount = prefs.getInt(streakKey, 1)
            prefs.edit()
                .putInt(streakKey, defaultCount)
                .putString(lastActiveKey, todayStr)
                .apply()
        } else if (lastActiveStr != todayStr) {
            try {
                val todayDate = sdf.parse(todayStr)
                val lastDate = sdf.parse(lastActiveStr)
                val diffMs = todayDate?.time?.minus(lastDate?.time ?: 0) ?: 0L
                val diffDays = diffMs / (1000 * 60 * 60 * 24)
                if (diffDays == 1L) {
                    val cur = getStudyStreak()
                    prefs.edit()
                        .putInt(streakKey, cur + 1)
                        .putString(lastActiveKey, todayStr)
                        .apply()
                } else if (diffDays > 1L) {
                    prefs.edit()
                        .putInt(streakKey, 1)
                        .putString(lastActiveKey, todayStr)
                        .apply()
                }
            } catch (e: Exception) {
                prefs.edit().putString(lastActiveKey, todayStr).apply()
            }
        }
    }

    fun manualIncrementStreak() {
        val activeId = getActiveAccountId() ?: "acc_global"
        val streakKey = "study_streak_count_$activeId"
        val lastActiveKey = "study_last_active_date_$activeId"
        val cur = getStudyStreak()
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        prefs.edit()
            .putInt(streakKey, cur + 1)
            .putString(lastActiveKey, sdf.format(Date()))
            .apply()
    }

    val allQuestions: Flow<List<SolvedQuestion>> = solvedQuestionDao.getAllQuestions()

    fun getQuestionsBySubject(subject: String): Flow<List<SolvedQuestion>> {
        return if (subject == "Semua" || subject == "All") {
            solvedQuestionDao.getAllQuestions()
        } else {
            solvedQuestionDao.getQuestionsBySubject(subject)
        }
    }

    fun searchQuestions(query: String): Flow<List<SolvedQuestion>> {
        return solvedQuestionDao.searchQuestions(query)
    }

    suspend fun deleteQuestion(question: SolvedQuestion) = withContext(Dispatchers.IO) {
        // Delete local image file if exists
        question.imagePath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                Log.e("QuestionRepository", "Gagal menghapus file gambar lokal", e)
            }
        }
        solvedQuestionDao.deleteQuestion(question)
    }

    suspend fun solveAndSaveQuestion(
        imageUri: Uri?,
        subject: String,
        additionalNotes: String
    ): Result<SolvedQuestion> = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                return@withContext Result.failure(Exception("Kunci API Gemini tidak dikonfigurasi. Silakan isi GEMINI_API_KEY di panel Secrets AI Studio."))
            }

            // 1. Save chosen image locally to internal file storage for persistence
            var localImagePath: String? = null
            var base64Image: String? = null
            
            imageUri?.let { uri ->
                localImagePath = saveUriToInternalStorage(uri)
                if (localImagePath != null) {
                    base64Image = getBase64Image(localImagePath!!)
                }
            }

            // 2. Formulate system guidelines and prompts
            val systemText = """
                Anda adalah guru pakar bimbingan belajar sekolah di Indonesia yang sangat cerdas, ramah, dan profesional. 
                Tugas Anda adalah memecahkan soal pelajaran yang dimasukkan pengguna (baik lewat gambar, teks, atau kombinasi keduanya) dengan akurat, tepat, dan mudah dipahami.
                
                Berikan respon yang rapi menggunakan format terstruktur sebagai berikut:
                - **MATA PELAJARAN**: Sebutkan kategori mata pelajaran secara singkat (misal: Matematika, Fisika, Kimia, Biologi, Bahasa Inggris, Bahasa Indonesia, Sejarah, Geografi, dll).
                - **PERTANYAAN**: Tuliskan kembali teks pertanyaan yang terdeteksi dari gambar atau catatan pengguna secara lengkap dan rapi.
                - **PEMBAHASAN LANGKAH-DEMI-LANGKAH**: Jelaskan solusi pengerjaan soal secara bertahap, mendalam, namun mudah dicerna. Gunakan rumus-rumus jika diperlukan.
                - **JAWABAN AKHIR**: Berikan kesimpulan jawaban akhir secara super jelas, tegas, dan tebal. Pastikan baris terakhir mencantumkan label [JAWABAN AKHIR: <Jawaban Singkat>] untuk mempermudah ekstraksi otomatis.
                
                Harap gunakan bahasa Indonesia yang santun dan ramah. Jika gambar tidak menampilkan soal pelajaran atau buram, jelaskan dengan sopan dan minta pengguna mengambil gambar ulang.
            """.trimIndent()

            val promptText = StringBuilder().apply {
                append("Tolong selesaikan soal pelajaran ini.")
                if (subject != "Semua" && subject.isNotEmpty()) {
                    append(" Kategori pelajaran yang dipilih pengguna: $subject.")
                }
                if (additionalNotes.isNotEmpty()) {
                    append(" Catatan tambahan/Pertanyaan tertulis pengguna: $additionalNotes")
                }
            }.toString()

            val parts = mutableListOf<GeminiPart>()
            parts.add(GeminiPart(text = promptText))

            // Add image content if present
            base64Image?.let { base64 ->
                parts.add(GeminiPart(inlineData = InlineData(mimeType = "image/jpeg", data = base64)))
            }

            val request = GeminiRequest(
                contents = listOf(GeminiContent(parts = parts)),
                systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemText)))
            )

            // 3. Request logic using Retrofit client
            val apiResponse = RetrofitClient.service.generateContent(apiKey, request)
            val explanationText = apiResponse.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: return@withContext Result.failure(Exception("Tidak mendapat tanggapan dari AI. Coba lagi."))

            // 4. Extract final answer from output response
            var extractedFinalAnswer = "Selesai dianalisis"
            val patternLong = "\\[JAWABAN AKHIR: (.*?)\\]".toRegex()
            val matchResult = patternLong.find(explanationText)
            if (matchResult != null) {
                extractedFinalAnswer = matchResult.groupValues[1]
            } else {
                // Heuristic backup search
                val lines = explanationText.lines().reversed()
                for (line in lines) {
                    if (line.contains("Jawaban Akhir", ignoreCase = true) || line.contains("Kesimpulan", ignoreCase = true)) {
                        extractedFinalAnswer = line.replace("**", "").replace("*", "").trim()
                        if (extractedFinalAnswer.length > 80) {
                            extractedFinalAnswer = extractedFinalAnswer.take(80) + "..."
                        }
                        break
                    }
                }
            }

            // 5. Save record into database
            val detectedSubject = if (explanationText.contains("MATA PELAJARAN: Matematika", ignoreCase = true)) {
                "Matematika"
            } else if (explanationText.contains("MATA PELAJARAN: Fisika", ignoreCase = true)) {
                "Fisika"
            } else if (explanationText.contains("MATA PELAJARAN: Kimia", ignoreCase = true)) {
                "Kimia"
            } else if (explanationText.contains("MATA PELAJARAN: Biologi", ignoreCase = true)) {
                "Biologi"
            } else if (explanationText.contains("MATA PELAJARAN: Bahasa Inggris", ignoreCase = true)) {
                "Bahasa Inggris"
            } else if (explanationText.contains("MATA PELAJARAN: Sejarah", ignoreCase = true)) {
                "Sejarah"
            } else {
                if (subject != "Semua") subject else "Lainnya"
            }

            val questionTextToSave = additionalNotes.ifEmpty { "Pertanyaan dari gambar" }

            val newRecord = SolvedQuestion(
                subject = detectedSubject,
                imagePath = localImagePath,
                questionText = questionTextToSave,
                explanation = explanationText,
                finalAnswer = extractedFinalAnswer
            )

            val newId = solvedQuestionDao.insertQuestion(newRecord)
            checkAndIncrementStreak()
            Result.success(newRecord.copy(id = newId))

        } catch (e: Exception) {
            Log.e("QuestionRepository", "Error solving question", e)
            Result.failure(e)
        }
    }

    private fun saveUriToInternalStorage(uri: Uri): String? {
        return try {
            val contentResolver = context.contentResolver
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            val file = File(context.filesDir, "lesson_question_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            
            // Decimate or compress bitmap to avoid huge payloads and speed up upload, while keeping legibility
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            // Decode with bounds first to check sizing
            val tempStream = contentResolver.openInputStream(uri)
            BitmapFactory.decodeStream(tempStream, null, options)
            tempStream?.close()

            // Target size to roughly 1024-1200 wide to keep it completely readable, but lightweight!
            var scale = 1
            val maxWidth = 1200
            val maxHeight = 1200
            if (options.outWidth > maxWidth || options.outHeight > maxHeight) {
                val halfWidth = options.outWidth / 2
                val halfHeight = options.outHeight / 2
                while ((halfWidth / scale) >= maxWidth && (halfHeight / scale) >= maxHeight) {
                    scale *= 2
                }
            }

            val targetOptions = BitmapFactory.Options().apply {
                inSampleSize = scale
            }
            
            val bitmapStream = contentResolver.openInputStream(uri)
            val loadedBitmap = BitmapFactory.decodeStream(bitmapStream, null, targetOptions)
            bitmapStream?.close()

            if (loadedBitmap != null) {
                loadedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
                outputStream.close()
                file.absolutePath
            } else {
                // Fallback copy
                inputStream?.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }
                file.absolutePath
            }
        } catch (e: Exception) {
            Log.e("QuestionRepository", "Error saving file locally", e)
            null
        }
    }

    private fun getBase64Image(filePath: String): String? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("QuestionRepository", "Error base64 encoding", e)
            null
        }
    }
}
