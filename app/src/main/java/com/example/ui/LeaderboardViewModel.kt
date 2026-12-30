package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.LeaderboardEntry
import com.example.data.remote.LeaderboardFormatters
import com.example.data.remote.LeaderboardMetric
import com.example.data.remote.LeaderboardRepository
import com.example.data.remote.LocalLeaderboardStats
import com.example.data.remote.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RankedLeaderboardEntry(
    val rank: Int,
    val entry: LeaderboardEntry,
    val isCurrentUser: Boolean,
)

data class LeaderboardSnapshot(
    val rankedEntries: List<RankedLeaderboardEntry>,
    val myEntry: LeaderboardEntry?,
    val myRank: Int?,
    val selectedMetric: LeaderboardMetric,
)

class LeaderboardViewModel(
    private val repository: LeaderboardRepository,
    private val currentUserId: String,
    private val defaultDisplayName: String,
) : ViewModel() {

    private val _selectedMetric = MutableStateFlow(LeaderboardMetric.ALL_TIME)
    val selectedMetric: StateFlow<LeaderboardMetric> = _selectedMetric.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isErrorFeedback = MutableStateFlow(false)
    val isErrorFeedback: StateFlow<Boolean> = _isErrorFeedback.asStateFlow()

    private val myEntryFlow = repository.observeMyEntry(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing own leaderboard entry", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    private val syncMutex = Mutex()
    private var lastSyncedSignature: String? = null

    val leaderboardState: StateFlow<UiState<LeaderboardSnapshot>> = combine(
        repository.observeListedEntries(),
        myEntryFlow,
        _selectedMetric,
    ) { entries, myEntry, metric ->
        val sorted = LeaderboardFormatters.sortEntries(entries, metric)
        val ranked = sorted.mapIndexed { index, entry ->
            RankedLeaderboardEntry(
                rank = index + 1,
                entry = entry,
                isCurrentUser = entry.userId == currentUserId,
            )
        }
        val myRank = ranked.firstOrNull { it.isCurrentUser }?.rank
        LeaderboardSnapshot(
            rankedEntries = ranked,
            myEntry = myEntry ?: ranked.firstOrNull { it.isCurrentUser }?.entry,
            myRank = myRank,
            selectedMetric = metric,
        )
    }
        .map<LeaderboardSnapshot, UiState<LeaderboardSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to load the live leaderboard."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun selectMetric(metric: LeaderboardMetric) {
        _selectedMetric.value = metric
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun statsSignature(stats: LocalLeaderboardStats): String = listOf(
        stats.totalFocusMinutes,
        stats.weekFocusMinutes,
        stats.todayFocusMinutes,
        stats.completedSessions,
        stats.currentStreakDays,
        stats.punctualityScore,
        stats.distractionsBlocked,
        stats.totalFineRs,
    ).joinToString("|")

    fun syncIfChanged(stats: LocalLeaderboardStats) {
        val sig = statsSignature(stats)
        if (sig == lastSyncedSignature) return
        viewModelScope.launch {
            syncMutex.withLock {
                if (sig == lastSyncedSignature) return@withLock
                val existing = myEntryFlow.value
                val listed = existing?.listed ?: true
                val displayName = existing?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName
                _isSyncing.value = true
                val result = repository.syncMyEntry(
                    userId = currentUserId,
                    preferredDisplayName = displayName,
                    stats = stats,
                    listed = listed,
                    existingEntry = existing,
                )
                _isSyncing.value = false
                result.onSuccess {
                    lastSyncedSignature = sig
                }.onFailure { err ->
                    showFeedback(err.localizedMessage ?: "Could not sync your stats right now.", isError = true)
                }
            }
        }
    }

    fun forceSync(stats: LocalLeaderboardStats) {
        val sig = statsSignature(stats)
        viewModelScope.launch {
            syncMutex.withLock {
                val existing = myEntryFlow.value
                val listed = existing?.listed ?: true
                val displayName = existing?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName
                _isSyncing.value = true
                val result = repository.syncMyEntry(
                    userId = currentUserId,
                    preferredDisplayName = displayName,
                    stats = stats,
                    listed = listed,
                    existingEntry = existing,
                )
                _isSyncing.value = false
                result.onSuccess {
                    lastSyncedSignature = sig
                    showFeedback("Stats synced to leaderboard", isError = false)
                }.onFailure { err ->
                    showFeedback(err.localizedMessage ?: "Could not sync your stats right now.", isError = true)
                }
            }
        }
    }

    fun updateDisplayName(newName: String, stats: LocalLeaderboardStats) {
        val trimmed = LeaderboardFormatters.sanitizeDisplayName(newName)
        val existing = myEntryFlow.value
        viewModelScope.launch {
            _isSyncing.value = true
            val result = if (existing != null) {
                repository.updateProfileName(currentUserId, trimmed)
            } else {
                repository.syncMyEntry(
                    userId = currentUserId,
                    preferredDisplayName = trimmed,
                    stats = stats,
                    listed = true,
                    existingEntry = null,
                )
            }
            _isSyncing.value = false
            result.onSuccess {
                showFeedback("Display name updated", isError = false)
            }.onFailure { err ->
                showFeedback(err.localizedMessage ?: "Could not update display name.", isError = true)
            }
        }
    }

    fun setVisibility(listed: Boolean, stats: LocalLeaderboardStats) {
        val existing = myEntryFlow.value
        viewModelScope.launch {
            _isSyncing.value = true
            val result = if (existing != null) {
                repository.setListed(currentUserId, listed)
            } else {
                repository.syncMyEntry(
                    userId = currentUserId,
                    preferredDisplayName = defaultDisplayName,
                    stats = stats,
                    listed = listed,
                    existingEntry = null,
                )
            }
            _isSyncing.value = false
            result.onSuccess {
                showFeedback(
                    if (listed) "You are now visible on the leaderboard"
                    else "Your profile is now hidden from rankings",
                    isError = false,
                )
            }.onFailure { err ->
                showFeedback(err.localizedMessage ?: "Could not update visibility.", isError = true)
            }
        }
    }

    fun removeMyEntry() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.deleteMyEntry(currentUserId)
            _isSyncing.value = false
            result.onSuccess {
                lastSyncedSignature = null
                showFeedback("Removed from leaderboard", isError = false)
            }.onFailure { err ->
                showFeedback(err.localizedMessage ?: "Could not remove your entry.", isError = true)
            }
        }
    }

    private fun showFeedback(message: String, isError: Boolean) {
        _feedbackMessage.value = message
        _isErrorFeedback.value = isError
    }

    private companion object {
        const val TAG = "LeaderboardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
