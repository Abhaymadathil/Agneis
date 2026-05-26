package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val appDatabase = AppDatabase.getDatabase(application, viewModelScope)
    private val repository = ChatRepository(
        appDatabase.contactDao(),
        appDatabase.messageDao(),
        appDatabase.callLogDao()
    )

    // Data Flows
    val contacts: StateFlow<List<Contact>> = repository.allContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLog>> = repository.allCallLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeChatPhone = MutableStateFlow<String?>(null)
    val activeChatPhone: StateFlow<String?> = _activeChatPhone.asStateFlow()

    val activeChatMessages: StateFlow<List<Message>> = _activeChatPhone
        .flatMapLatest { phone ->
            if (phone != null) repository.getMessagesForChat(phone)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Call States
    private val _activeCall = MutableStateFlow<CallLog?>(null)
    val activeCall: StateFlow<CallLog?> = _activeCall.asStateFlow()

    private val _callState = MutableStateFlow("Dialing") // "Dialing", "Ringing", "Connected", "Ended"
    val callState: StateFlow<String> = _callState.asStateFlow()

    private val _callDurationSeconds = MutableStateFlow(0)
    val callDurationSeconds: StateFlow<Int> = _callDurationSeconds.asStateFlow()

    // Calling configuration states
    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _micWaveformValue = MutableStateFlow(0.1f)
    val micWaveformValue: StateFlow<Float> = _micWaveformValue.asStateFlow()

    private var callTimerJob: Job? = null
    private var waveformJob: Job? = null

    // Screen navigation indices
    private val _selectedTab = MutableStateFlow(0) // 0: CHATS, 1: CALLS, 2: STORIES (STATUS)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun setActiveChat(phone: String?) {
        _activeChatPhone.value = phone
    }

    fun sendMessage(content: String) {
        val phone = _activeChatPhone.value ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(phone, content)
        }
    }

    // Call Actions
    fun startCall(contact: Contact, type: String) {
        viewModelScope.launch {
            // End any current call first
            endCall()

            val callLog = CallLog(
                contactName = contact.name,
                contactPhone = contact.phone,
                contactAvatarUrl = contact.avatarUrl,
                callType = type,
                direction = "outgoing",
                durationSeconds = 0,
                timestamp = System.currentTimeMillis()
            )

            _activeCall.value = callLog
            _callState.value = "Dialing"
            _callDurationSeconds.value = 0
            _isMuted.value = false
            _isSpeakerOn.value = type == "video" // Default speaker to true for video calls
            _isCameraEnabled.value = true

            // Simulate Ringing after 1.5s
            delay(1500)
            if (_activeCall.value != null && _callState.value == "Dialing") {
                _callState.value = "Ringing"
            }

            // Simulate answer after 2.5s
            delay(2500)
            if (_activeCall.value != null && _callState.value == "Ringing") {
                _callState.value = "Connected"
                startCallTimers()
            }
        }
    }

    fun triggerIncomingCall(contact: Contact, type: String) {
        viewModelScope.launch {
            endCall()

            val callLog = CallLog(
                contactName = contact.name,
                contactPhone = contact.phone,
                contactAvatarUrl = contact.avatarUrl,
                callType = type,
                direction = "incoming",
                durationSeconds = 0,
                timestamp = System.currentTimeMillis()
            )

            _activeCall.value = callLog
            _callState.value = "Ringing"
            _callDurationSeconds.value = 0
            _isMuted.value = false
            _isSpeakerOn.value = type == "video"
            _isCameraEnabled.value = true
        }
    }

    fun acceptIncomingCall() {
        if (_callState.value == "Ringing") {
            _callState.value = "Connected"
            startCallTimers()
        }
    }

    private fun startCallTimers() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (_callState.value == "Connected") {
                delay(1000)
                _callDurationSeconds.value += 1
            }
        }

        waveformJob?.cancel()
        waveformJob = viewModelScope.launch {
            while (_callState.value == "Connected") {
                delay(150)
                if (!_isMuted.value) {
                    // Send simulated mic levels to drive waveform layout
                    _micWaveformValue.value = 0.1f + Random.nextFloat() * 0.9f
                } else {
                    _micWaveformValue.value = 0f
                }
            }
        }
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun toggleSpeaker() {
        _isSpeakerOn.value = !_isSpeakerOn.value
    }

    fun toggleCamera() {
        _isCameraEnabled.value = !_isCameraEnabled.value
    }

    fun endCall() {
        viewModelScope.launch(Dispatchers.IO) {
            val currentCall = _activeCall.value
            val duration = _callDurationSeconds.value
            val state = _callState.value

            callTimerJob?.cancel()
            callTimerJob = null
            waveformJob?.cancel()
            waveformJob = null

            _activeCall.value = null
            _callState.value = "Ended"
            _callDurationSeconds.value = 0

            if (currentCall != null) {
                // If the user cancelled/declined dialing, the log is outbound missed/ended with duration 0.
                val finalCallLog = currentCall.copy(
                    durationSeconds = if (state == "Connected") duration else 0,
                    direction = if (currentCall.direction == "incoming" && state == "Ringing") "missed" else currentCall.direction
                )
                repository.insertCallLog(finalCallLog)
            }
        }
    }

    fun deleteCallHistory() {
        viewModelScope.launch {
            repository.clearCallLogs()
        }
    }

    fun createGroup(name: String, participantPhones: List<String>, onGroupCreated: (String) -> Unit) {
        viewModelScope.launch {
            val groupId = repository.createGroup(name, "", participantPhones)
            onGroupCreated(groupId)
        }
    }

    fun addGroupParticipant(groupId: String, phone: String) {
        viewModelScope.launch {
            val currentGroup = repository.getContact(groupId) ?: return@launch
            val list = currentGroup.groupParticipants.split(",").filter { it.isNotBlank() }.toMutableList()
            if (!list.contains(phone)) {
                list.add(phone)
                repository.updateGroupParticipants(groupId, list)
                
                val memberName = repository.getContact(phone)?.name ?: phone
                val now = System.currentTimeMillis()
                appDatabase.messageDao().insertMessage(
                    Message(
                        chatPhone = groupId,
                        sender = "them",
                        content = "You added $memberName to the group.",
                        timestamp = now,
                        senderName = "System"
                    )
                )
                appDatabase.contactDao().updateLastMessage(groupId, "System: Added $memberName", now)
            }
        }
    }

    fun removeGroupParticipant(groupId: String, phone: String) {
        viewModelScope.launch {
            val currentGroup = repository.getContact(groupId) ?: return@launch
            val list = currentGroup.groupParticipants.split(",").filter { it.isNotBlank() }.toMutableList()
            if (list.contains(phone)) {
                list.remove(phone)
                repository.updateGroupParticipants(groupId, list)

                val memberName = repository.getContact(phone)?.name ?: phone
                val now = System.currentTimeMillis()
                appDatabase.messageDao().insertMessage(
                    Message(
                        chatPhone = groupId,
                        sender = "them",
                        content = "You removed $memberName from the group.",
                        timestamp = now,
                        senderName = "System"
                    )
                )
                appDatabase.contactDao().updateLastMessage(groupId, "System: Removed $memberName", now)
            }
        }
    }
}
