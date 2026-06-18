package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.SolvedQuestion
import com.example.data.model.Account
import com.example.data.repository.QuestionSolverRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SolverUiState {
    object Idle : SolverUiState
    object Loading : SolverUiState
    data class Success(val solvedQuestion: SolvedQuestion) : SolverUiState
    data class Error(val message: String) : SolverUiState
}

class SolvedQuestionViewModel(
    private val repository: QuestionSolverRepository
) : ViewModel() {

    // Accounts & Login States
    private val _accountsList = MutableStateFlow<List<Account>>(repository.getAccounts())
    val accountsList: StateFlow<List<Account>> = _accountsList.asStateFlow()

    private val _activeAccount = MutableStateFlow<Account?>(
        repository.getActiveAccountId()?.let { id ->
            repository.getAccounts().find { it.id == id }
        }
    )
    val activeAccount: StateFlow<Account?> = _activeAccount.asStateFlow()

    fun login(accountId: String) {
        val found = repository.getAccounts().find { it.id == accountId }
        if (found != null) {
            repository.setActiveAccountId(accountId)
            _activeAccount.value = found
            refreshAllStates()
        }
    }

    fun logout() {
        repository.setActiveAccountId(null)
        _activeAccount.value = null
        refreshAllStates()
    }

    fun createAndLoginAccount(name: String, email: String, school: String, colorHex: String) {
        val newId = "acc_${System.currentTimeMillis()}"
        val newAcc = Account(newId, name, email, school, colorHex)
        repository.addAccount(newAcc)
        
        // Refresh account list and log in
        val updatedList = repository.getAccounts()
        _accountsList.value = updatedList
        repository.setActiveAccountId(newId)
        _activeAccount.value = newAcc
        refreshAllStates()
    }

    fun editAccount(updated: Account) {
        repository.updateAccount(updated)
        
        // Refresh accounts list
        val updatedList = repository.getAccounts()
        _accountsList.value = updatedList
        
        if (_activeAccount.value?.id == updated.id) {
            _activeAccount.value = updated
            refreshAllStates()
        }
    }

    fun deleteAccount(accountId: String) {
        repository.deleteAccount(accountId)
        
        // Refresh accounts list
        val updatedList = repository.getAccounts()
        _accountsList.value = updatedList
        
        if (_activeAccount.value?.id == accountId) {
            _activeAccount.value = null
        }
        refreshAllStates()
    }

    private fun refreshAllStates() {
        _activePlan.value = repository.getActivePlan()
        _remainingLimit.value = repository.getRemainingLimit()
        _studyStreak.value = repository.getStudyStreak()
    }

    fun getPlanForAccount(accountId: String): String {
        return repository.getPlanForAccount(accountId)
    }

    fun getStreakForAccount(accountId: String): Int {
        return repository.getStreakForAccount(accountId)
    }

    fun getSolvedCountForAccount(accountId: String): Int {
        return repository.getSolvedCountForAccount(accountId)
    }

    private val _solverState = MutableStateFlow<SolverUiState>(SolverUiState.Idle)
    val solverState: StateFlow<SolverUiState> = _solverState.asStateFlow()

    private val _selectedSubject = MutableStateFlow("Semua")
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Transient chosen image before calling "Selesaikan Soal"
    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    // Additional typed prompt or text question
    private val _additionalNotes = MutableStateFlow("")
    val additionalNotes: StateFlow<String> = _additionalNotes.asStateFlow()

    // Subscription status
    private val _activePlan = MutableStateFlow(repository.getActivePlan())
    val activePlan: StateFlow<String> = _activePlan.asStateFlow()

    private val _remainingLimit = MutableStateFlow(repository.getRemainingLimit())
    val remainingLimit: StateFlow<Int> = _remainingLimit.asStateFlow()

    private val _studyStreak = MutableStateFlow(repository.getStudyStreak())
    val studyStreak: StateFlow<Int> = _studyStreak.asStateFlow()

    fun triggerManualCheckIn() {
        repository.manualIncrementStreak()
        _studyStreak.value = repository.getStudyStreak()
    }

    fun refreshStats() {
        _studyStreak.value = repository.getStudyStreak()
        _remainingLimit.value = repository.getRemainingLimit()
    }

    fun selectPlan(plan: String) {
        repository.setActivePlan(plan)
        _activePlan.value = plan
        if (plan == "Gratis") {
            repository.resetFreeLimit()
            _remainingLimit.value = repository.getRemainingLimit()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val historyQuestions: StateFlow<List<SolvedQuestion>> = _searchQuery
        .flatMapLatest { query ->
            if (query.trim().isEmpty()) {
                _selectedSubject.flatMapLatest { subject ->
                    repository.getQuestionsBySubject(subject)
                }
            } else {
                repository.searchQuestions(query)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSelectedImage(uri: Uri?) {
        _selectedImageUri.value = uri
    }

    fun setAdditionalNotes(notes: String) {
        _additionalNotes.value = notes
    }

    fun setSelectedSubject(subject: String) {
        _selectedSubject.value = subject
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearActiveState() {
        _solverState.value = SolverUiState.Idle
        _selectedImageUri.value = null
        _additionalNotes.value = ""
    }

    fun viewSolvedQuestionDetail(question: SolvedQuestion) {
        _solverState.value = SolverUiState.Success(question)
    }

    fun solveQuestion(subject: String) {
        val imageUri = _selectedImageUri.value
        val notes = _additionalNotes.value

        if (imageUri == null && notes.trim().isEmpty()) {
            _solverState.value = SolverUiState.Error("Silakan masukkan gambar soal atau ketik pertanyaan terlebih dahulu.")
            return
        }

        // Validate subscription limit
        val plan = repository.getActivePlan()
        val limit = repository.getRemainingLimit()
        if (plan == "Gratis" && limit <= 0) {
            _solverState.value = SolverUiState.Error("Batas pertanyaan gratis harian Anda telah habis (0 sisa)! Silakan tingkatkan paket Anda ke premium bulanan atau tahunan untuk terus menggunakan Guru AI.")
            return
        }

        _solverState.value = SolverUiState.Loading

        viewModelScope.launch {
            val result = repository.solveAndSaveQuestion(
                imageUri = imageUri,
                subject = subject,
                additionalNotes = notes
            )
            result.onSuccess { solved ->
                repository.incrementSolvedCountForActiveAccount()
                if (repository.getActivePlan() == "Gratis") {
                    repository.decrementRemainingLimit()
                    _remainingLimit.value = repository.getRemainingLimit()
                }
                _studyStreak.value = repository.getStudyStreak()
                _solverState.value = SolverUiState.Success(solved)
            }.onFailure { error ->
                _solverState.value = SolverUiState.Error(error.localizedMessage ?: "Terjadi kesalahan tidak dikenal saat memproses soal.")
            }
        }
    }

    fun deleteHistoryItem(question: SolvedQuestion) {
        viewModelScope.launch {
            repository.deleteQuestion(question)
        }
    }

    class Factory(private val repository: QuestionSolverRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SolvedQuestionViewModel::class.java)) {
                return SolvedQuestionViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
