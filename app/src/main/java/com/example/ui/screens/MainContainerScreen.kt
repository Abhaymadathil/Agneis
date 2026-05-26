package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CallLog
import com.example.data.Contact
import com.example.ui.ChatViewModel
import com.example.ui.theme.DarkPrimary
import com.example.ui.theme.WhatsappAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppMainContainer(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    // Collect Core States from ViewModel
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val activeChatPhone by viewModel.activeChatPhone.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val callDuration by viewModel.callDurationSeconds.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
    val isCameraEnabled by viewModel.isCameraEnabled.collectAsStateWithLifecycle()
    val micWaveformValue by viewModel.micWaveformValue.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

    // Screen State Coordinators
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }
    var showIncomingCallDialog by remember { mutableStateOf(false) }

    // Intercept Incoming Ringing simulation to display answering card helper
    LaunchedEffect(callState) {
        if (callState == "Ringing" && activeCall?.direction == "incoming") {
            showIncomingCallDialog = true
        } else {
            showIncomingCallDialog = false
        }
    }

    // Filter contacts based on query
    val filteredContacts = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
            it.phone.contains(searchQuery)
        }
    }

    // Resolve Active Contact Model safely
    val activeContact = remember(contacts, activeChatPhone) {
        contacts.find { it.phone == activeChatPhone }
    }

    // Overarching Navigation Switcher
    Box(modifier = modifier.fillMaxSize()) {
        when {
            // Screen A: Fullscreen Video Call
            activeCall != null && activeCall!!.callType == "video" && callState != "Ended" -> {
                CallPermissionsWrapper(
                    onPermissionsGranted = {
                        VideoCallScreen(
                            callLog = activeCall!!,
                            callState = callState,
                            callDurationSeconds = callDuration,
                            isMuted = isMuted,
                            isCameraEnabled = isCameraEnabled,
                            isSpeakerOn = isSpeakerOn,
                            onMuteToggle = { viewModel.toggleMute() },
                            onCameraToggle = { viewModel.toggleCamera() },
                            onSpeakerToggle = { viewModel.toggleSpeaker() },
                            onDisconnect = { viewModel.endCall() }
                        )
                    },
                    onPermissionsDenied = { onRequest ->
                        FullscreenPermissionRequest(
                            title = "Camera Permission Required",
                            description = "Agneis needs access to your camera to initiate this video call. Please grant camera access inside settings.",
                            onDismiss = { viewModel.endCall() },
                            onRequest = onRequest
                        )
                    }
                )
            }

            // Screen B: Fullscreen Audio Call
            activeCall != null && activeCall!!.callType == "audio" && callState != "Ended" -> {
                CallPermissionsWrapper(
                    onPermissionsGranted = {
                        AudioCallScreen(
                            callLog = activeCall!!,
                            callState = callState,
                            callDurationSeconds = callDuration,
                            isMuted = isMuted,
                            isSpeakerOn = isSpeakerOn,
                            micWaveformValue = micWaveformValue,
                            onMuteToggle = { viewModel.toggleMute() },
                            onSpeakerToggle = { viewModel.toggleSpeaker() },
                            onDisconnect = { viewModel.endCall() }
                        )
                    },
                    onPermissionsDenied = { onRequest ->
                        FullscreenPermissionRequest(
                            title = "Audio Permission Required",
                            description = "Agneis needs access to your microphone to start audio calls. Please trigger permissions access.",
                            onDismiss = { viewModel.endCall() },
                            onRequest = onRequest
                        )
                    }
                )
            }

            // Screen C: Chat Conversation Screen
            activeChatPhone != null && activeContact != null -> {
                ChatDetailScreen(
                    contact = activeContact!!,
                    messages = activeChatMessages,
                    onBackClick = { viewModel.setActiveChat(null) },
                    onSendMessage = { viewModel.sendMessage(it) },
                    onCallClick = { contact, type -> viewModel.startCall(contact, type) },
                    allContacts = contacts,
                    onAddParticipant = { phone -> viewModel.addGroupParticipant(activeChatPhone!!, phone) },
                    onRemoveParticipant = { phone -> viewModel.removeGroupParticipant(activeChatPhone!!, phone) }
                )
            }

            // Screen D: Main Tab Dashboard (Chats, Calls, Status Updates)
            else -> {
                Scaffold(
                    topBar = {
                        Column(modifier = Modifier.background(MaterialTheme.colorScheme.secondary)) {
                            TopAppBar(
                                title = {
                                    if (isSearchActive) {
                                        TextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            placeholder = { Text("Search...", color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.5f)) },
                                            singleLine = true,
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = Color.Transparent,
                                                unfocusedContainerColor = Color.Transparent,
                                                disabledContainerColor = Color.Transparent,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent,
                                                focusedTextColor = MaterialTheme.colorScheme.onSecondary,
                                                unfocusedTextColor = MaterialTheme.colorScheme.onSecondary
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSecondary)
                                        )
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Agneis",
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 22.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "GEMINI",
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    if (isSearchActive) {
                                        IconButton(onClick = {
                                            isSearchActive = false
                                            searchQuery = ""
                                        }) {
                                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close search", tint = MaterialTheme.colorScheme.onSecondary)
                                        }
                                    } else {
                                        IconButton(onClick = { isSearchActive = true }) {
                                            Icon(imageVector = Icons.Outlined.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSecondary)
                                        }
                                        IconButton(onClick = {
                                            // Trigger simulated inbound ring for Emily to show Call screen and dialogs!
                                            val emily = contacts.find { it.phone.contains("0199") }
                                            if (emily != null) {
                                                viewModel.triggerIncomingCall(emily, "video")
                                            }
                                        }) {
                                            Icon(imageVector = Icons.Default.PhoneCallback, contentDescription = "Simulate Call", tint = MaterialTheme.colorScheme.onSecondary)
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    titleContentColor = MaterialTheme.colorScheme.onSecondary,
                                    actionIconContentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            )

                            // Tabs view matching Clean Minimalism look
                            TabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                divider = {
                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                                    )
                                },
                                indicator = { tabPositions ->
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        color = MaterialTheme.colorScheme.primary,
                                        height = 3.dp
                                    )
                                }
                            ) {
                                Tab(
                                    selected = selectedTab == 0,
                                    onClick = { viewModel.selectTab(0) },
                                    text = {
                                        Text(
                                            text = "Chats",
                                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = if (selectedTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.6f)
                                        )
                                    }
                                )
                                Tab(
                                    selected = selectedTab == 1,
                                    onClick = { viewModel.selectTab(1) },
                                    text = {
                                        Text(
                                            text = "Calls",
                                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = if (selectedTab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.6f)
                                        )
                                    }
                                )
                                Tab(
                                    selected = selectedTab == 2,
                                    onClick = { viewModel.selectTab(2) },
                                    text = {
                                        Text(
                                            text = "Status",
                                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = if (selectedTab == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.6f)
                                        )
                                    }
                                )
                            }
                        }
                    },
                    floatingActionButton = {
                        AnimatedVisibility(
                            visible = selectedTab < 2, // No FAB on Status update viewer
                            enter = scaleIn(),
                            exit = scaleOut()
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    if (selectedTab == 0) {
                                        showContactPicker = true
                                    } else {
                                        // Trigger Call popup sheet directly
                                        showContactPicker = true
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(16.dp) // Beautiful rounded-2xl modern corner shape
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Default.Message else Icons.Default.Call,
                                    contentDescription = "New chat/call"
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.secondary)
                    ) {
                        // Main nested white list wrapper matching "main class bg-white rounded-t-[32px]"
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp) // mt-2 margin
                                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            when (selectedTab) {
                                0 -> ChatListScreen(
                                    contacts = filteredContacts,
                                    onContactClick = { viewModel.setActiveChat(it.phone) }
                                )
                                1 -> CallHistoryScreen(
                                    callLogs = callLogs,
                                    onCallClick = { log ->
                                        val logContact = contacts.find { it.phone == log.contactPhone }
                                        if (logContact != null) {
                                            viewModel.startCall(logContact, log.callType)
                                        }
                                    },
                                    onClearHistory = { viewModel.deleteCallHistory() }
                                )
                                2 -> StatusScreen(
                                    contacts = contacts
                                )
                            }
                        }
                    }
                }
            }
        }

        // Contact Picker Sheet overlay
        if (showContactPicker) {
            ContactPickerOverlay(
                contacts = contacts,
                onDismiss = { showContactPicker = false },
                onContactSelected = { selected ->
                    showContactPicker = false
                    if (selectedTab == 1) {
                        viewModel.startCall(selected, "audio")
                    } else {
                        viewModel.setActiveChat(selected.phone)
                    }
                },
                onCreateGroup = { name, selectedPhones ->
                    showContactPicker = false
                    viewModel.createGroup(name, selectedPhones) { newGroupId ->
                        viewModel.setActiveChat(newGroupId)
                    }
                }
            )
        }

        // Simulated Incoming Calling alert
        if (showIncomingCallDialog && activeCall != null) {
            IncomingCallOverlay(
                callLog = activeCall!!,
                onAccept = {
                    showIncomingCallDialog = false
                    viewModel.acceptIncomingCall()
                },
                onDecline = {
                    showIncomingCallDialog = false
                    viewModel.endCall()
                }
            )
        }
    }
}

// --- Dynamic Modal/Sheets overlays for Contact Pickers ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerOverlay(
    contacts: List<Contact>,
    onDismiss: () -> Unit,
    onContactSelected: (Contact) -> Unit,
    onCreateGroup: (String, List<String>) -> Unit
) {
    var isCreatingGroup by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    val selectedParticipants = remember { mutableStateListOf<String>() }

    // Only allow selecting individual, non-AI contacts for newly created groups
    val eligibleContacts = remember(contacts) {
        contacts.filter { !it.isGroup && !it.isAi && it.phone != "me" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss)
    ) {
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.75f) // Comfortable height for checklists
                .clickable(enabled = false) {}, // prevent click-through dismissal
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header segment
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isCreatingGroup) {
                            IconButton(onClick = { isCreatingGroup = false }) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Back to contacts"
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (isCreatingGroup) "Create New Group" else "Select Contact",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close sheet")
                    }
                }

                if (!isCreatingGroup) {
                    // Contact list selection standard view
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // "New Group" option at the very top
                        item {
                            Surface(
                                onClick = { isCreatingGroup = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GroupAdd,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text(
                                            text = "New Group",
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                        Text(
                                            text = "Create a new group conversation",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Existing Contacts
                        items(contacts) { contact ->
                            // Format status text cleanly for group vs individual
                            val subtitle = if (contact.isGroup) {
                                val currentCount = contact.groupParticipants.split(",").filter { it.isNotBlank() }.size + 1
                                "$currentCount participants"
                            } else {
                                contact.statusMessage
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onContactSelected(contact) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContactAvatar(name = contact.name, avatarUrl = contact.avatarUrl, size = 44.dp)
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Group Creation interactive checklist view
                    Column(modifier = Modifier.weight(1f)) {
                        // Group Name input
                        TextField(
                            value = groupName,
                            onValueChange = { groupName = it },
                            placeholder = { Text("Enter group name...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Add participants (${selectedParticipants.size} selected)",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        // Checklist lazy column
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(eligibleContacts) { contact ->
                                val isChecked = selectedParticipants.contains(contact.phone)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isChecked) {
                                                selectedParticipants.remove(contact.phone)
                                            } else {
                                                selectedParticipants.add(contact.phone)
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ContactAvatar(name = contact.name, avatarUrl = contact.avatarUrl, size = 40.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = contact.statusMessage,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                            ),
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked == true) {
                                                selectedParticipants.add(contact.phone)
                                            } else {
                                                selectedParticipants.remove(contact.phone)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Trigger button
                        Button(
                            onClick = {
                                if (groupName.isNotBlank() && selectedParticipants.isNotEmpty()) {
                                    onCreateGroup(groupName, selectedParticipants.toList())
                                }
                            },
                            enabled = groupName.isNotBlank() && selectedParticipants.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Create Group (${selectedParticipants.size})",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Custom Incoming Call Alert Sheet ---
@Composable
fun IncomingCallOverlay(
    callLog: CallLog,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
    ) {
        Card(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .align(Alignment.Center),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = DarkPrimary),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Ring header title
                Text(
                    text = "INCOMING VIDEO CALL",
                    color = WhatsappAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                ContactAvatar(name = callLog.contactName, avatarUrl = callLog.contactAvatarUrl, size = 96.dp)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = callLog.contactName,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Agneis Calling",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                // Accepting / declining layouts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // DECLINE button
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onDecline,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Red),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(imageVector = Icons.Default.CallEnd, contentDescription = "Decline Call", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Decline", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }

                    // ACCEPT button
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onAccept,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = WhatsappAccent),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Videocam, contentDescription = "Accept Call", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Accept", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// --- Fullscreen Permission Assistance overlay ---
@Composable
fun FullscreenPermissionRequest(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onRequest: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1C24))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(WhatsappAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Permission Security",
                    tint = WhatsappAccent,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = description,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(40.dp))

            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(containerColor = WhatsappAccent, contentColor = Color.White),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Grant Permissions", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onDismiss) {
                Text("Cancel Call", color = Color.White.copy(alpha = 0.5f))
            }
        }
    }
}
