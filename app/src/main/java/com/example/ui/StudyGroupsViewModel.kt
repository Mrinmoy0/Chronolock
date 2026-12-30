package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.GroupChallengeMetric
import com.example.data.remote.LocalLeaderboardStats
import com.example.data.remote.StudyGroup
import com.example.data.remote.StudyGroupMember
import com.example.data.remote.StudyGroupsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StudyGroupsViewModel(
    private val repository: StudyGroupsRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _selectedGroupCode = MutableStateFlow<String?>(null)
    val selectedGroupCode: StateFlow<String?> = _selectedGroupCode.asStateFlow()

    private val _selectedMetric = MutableStateFlow(GroupChallengeMetric.THIS_WEEK)
    val selectedMetric: StateFlow<GroupChallengeMetric> = _selectedMetric.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isErrorFeedback = MutableStateFlow(false)
    val isErrorFeedback: StateFlow<Boolean> = _isErrorFeedback.asStateFlow()

    val myGroups: StateFlow<List<StudyGroup>> = repository.observeMyGroups(currentUserId)
        .catch { err ->
            if (err is CancellationException) throw err
            _isErrorFeedback.value = true
            _feedback.value = err.message ?: "Could not load study groups."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedGroupMembers: StateFlow<List<StudyGroupMember>> = _selectedGroupCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) flowOf(emptyList())
            else repository.observeGroupMembers(code)
                .catch { err ->
                    if (err is CancellationException) throw err
                    _isErrorFeedback.value = true
                    _feedback.value = err.message ?: "Could not load group standings."
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastSyncSignature: String? = null

    fun selectGroup(groupCode: String?) {
        _selectedGroupCode.value = groupCode
    }

    fun selectMetric(metric: GroupChallengeMetric) {
        _selectedMetric.value = metric
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun createGroup(name: String, displayName: String, stats: LocalLeaderboardStats) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createGroup(name, displayName, stats)
            _isBusy.value = false
            result.onSuccess { code ->
                _selectedGroupCode.value = code
                _isErrorFeedback.value = false
                _feedback.value = "Group created! Share code $code with friends."
            }.onFailure { err ->
                _isErrorFeedback.value = true
                _feedback.value = err.message ?: "Could not create group."
            }
        }
    }

    fun joinGroup(rawCode: String, displayName: String, stats: LocalLeaderboardStats) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinGroup(rawCode, displayName, stats)
            _isBusy.value = false
            result.onSuccess { code ->
                _selectedGroupCode.value = code
                _isErrorFeedback.value = false
                _feedback.value = "Joined group $code!"
            }.onFailure { err ->
                _isErrorFeedback.value = true
                _feedback.value = err.message ?: "Could not join group."
            }
        }
    }

    fun syncIfChanged(displayName: String, stats: LocalLeaderboardStats) {
        val groups = myGroups.value
        if (groups.isEmpty()) return
        val sig = "${groups.joinToString(",") { it.id }}|$displayName|${stats.weekFocusMinutes}|${stats.todayFocusMinutes}|${stats.currentStreakDays}|${stats.totalFineRs}"
        if (sig == lastSyncSignature) return
        lastSyncSignature = sig
        viewModelScope.launch {
            repository.syncMyStatsToGroups(groups, displayName, stats)
        }
    }

    fun leaveOrDeleteGroup(group: StudyGroup) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val isOwner = group.ownerUid == currentUserId
            val result = if (isOwner) repository.deleteGroup(group) else repository.leaveGroup(group)
            _isBusy.value = false
            result.onSuccess {
                if (_selectedGroupCode.value == group.joinCode || _selectedGroupCode.value == group.id) {
                    _selectedGroupCode.value = null
                }
                _isErrorFeedback.value = false
                _feedback.value = if (isOwner) "Group deleted." else "Left ${group.name}."
            }.onFailure { err ->
                _isErrorFeedback.value = true
                _feedback.value = err.message ?: "Could not update group."
            }
        }
    }
}
