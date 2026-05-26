package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "contacts")
data class Contact(
    @PrimaryKey val phone: String,
    val name: String,
    val avatarUrl: String,
    val isAi: Boolean,
    val statusMessage: String = "Hey there! I am using Agneis.",
    val lastMessage: String = "",
    val lastMessageTime: Long = System.currentTimeMillis(),
    val isGroup: Boolean = false,
    val groupParticipants: String = "" // Comma-separated list of participant phone numbers
) : Serializable

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val chatPhone: String,
    val sender: String, // "me" or "them"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "read", // "sent", "delivered", "read"
    val senderName: String = "" // Display name of the sender, especially for group messages
) : Serializable

@Entity(tableName = "call_logs")
data class CallLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val contactName: String,
    val contactPhone: String,
    val contactAvatarUrl: String,
    val callType: String, // "audio" or "video"
    val direction: String, // "incoming", "outgoing", "missed"
    val timestamp: Long = System.currentTimeMillis(),
    val durationSeconds: Int = 0
) : Serializable
