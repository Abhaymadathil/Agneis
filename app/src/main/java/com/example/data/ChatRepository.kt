package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- Gemini REST API Request & Response Models ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

class ChatRepository(
    private val contactDao: ContactDao,
    private val messageDao: MessageDao,
    private val callLogDao: CallLogDao
) {
    val allContacts: Flow<List<Contact>> = contactDao.getAllContacts()
    val allCallLogs: Flow<List<CallLog>> = callLogDao.getAllCallLogs()

    fun getMessagesForChat(phone: String): Flow<List<Message>> {
        return messageDao.getMessagesForChat(phone)
    }

    suspend fun getContact(phone: String): Contact? {
        return contactDao.getContact(phone)
    }

    suspend fun insertCallLog(callLog: CallLog) {
        withContext(Dispatchers.IO) {
            callLogDao.insertCallLog(callLog)
        }
    }

    suspend fun clearCallLogs() {
        withContext(Dispatchers.IO) {
            callLogDao.clearAllCallLogs()
        }
    }

    suspend fun createGroup(name: String, avatarUrl: String, participantPhones: List<String>): String {
        return withContext(Dispatchers.IO) {
            val groupId = "group_${System.currentTimeMillis()}"
            val groupContact = Contact(
                phone = groupId,
                name = name,
                avatarUrl = avatarUrl.ifBlank { "https://images.unsplash.com/photo-1582213782179-e0d53f98f2ca?w=150" },
                isAi = false,
                statusMessage = "Active group chat",
                lastMessage = "Group created",
                lastMessageTime = System.currentTimeMillis(),
                isGroup = true,
                groupParticipants = participantPhones.joinToString(",")
            )
            contactDao.insertContact(groupContact)
            
            // Send initial system message
            val now = System.currentTimeMillis()
            val systemMessage = Message(
                chatPhone = groupId,
                sender = "them",
                content = "Group was created with ${participantPhones.size} participants.",
                timestamp = now,
                senderName = "System"
            )
            messageDao.insertMessage(systemMessage)
            groupId
        }
    }

    suspend fun updateGroupParticipants(groupPhone: String, participantPhones: List<String>) {
        withContext(Dispatchers.IO) {
            val group = contactDao.getContact(groupPhone) ?: return@withContext
            if (!group.isGroup) return@withContext
            
            val updatedGroup = group.copy(
                groupParticipants = participantPhones.joinToString(",")
            )
            contactDao.updateContact(updatedGroup)
        }
    }

    suspend fun sendMessage(chatPhone: String, content: String) {
        withContext(Dispatchers.IO) {
            // Save the outgoing message
            val now = System.currentTimeMillis()
            val myMessage = Message(
                chatPhone = chatPhone,
                sender = "me",
                content = content,
                timestamp = now,
                senderName = "me"
            )
            messageDao.insertMessage(myMessage)
            // Save last message preview
            contactDao.updateLastMessage(chatPhone, content, now)

            // Trigger recipient response
            val contact = contactDao.getContact(chatPhone) ?: return@withContext

            if (contact.isGroup) {
                val phones = contact.groupParticipants.split(",").filter { it.isNotBlank() }
                if (phones.isNotEmpty()) {
                    delay(1500) // typing simulation delay
                    val randomPhone = phones.random()
                    val memberContact = contactDao.getContact(randomPhone)
                    val replyName = memberContact?.name ?: "Group Member"
                    val replyText = getSimulatedGroupReply(replyName, content)
                    val replyTime = System.currentTimeMillis()

                    val simulatedMessage = Message(
                        chatPhone = chatPhone,
                        sender = "them",
                        content = replyText,
                        timestamp = replyTime,
                        senderName = replyName
                    )
                    messageDao.insertMessage(simulatedMessage)
                    contactDao.updateLastMessage(chatPhone, "$replyName: $replyText", replyTime)
                }
            } else if (contact.isAi) {
                // Call Gemini for response
                try {
                    val geminiReply = getGeminiResponse(content)
                    val replyTime = System.currentTimeMillis()
                    val aiMessage = Message(
                        chatPhone = chatPhone,
                        sender = "them",
                        content = geminiReply,
                        timestamp = replyTime
                    )
                    messageDao.insertMessage(aiMessage)
                    contactDao.updateLastMessage(chatPhone, geminiReply, replyTime)
                } catch (e: Exception) {
                    Log.e("ChatRepository", "Gemini error", e)
                    val replyTime = System.currentTimeMillis()
                    val errorMessage = Message(
                        chatPhone = chatPhone,
                        sender = "them",
                        content = "Sorry, I had trouble connecting: ${e.localizedMessage ?: "Unknown connection issue"}. Note: Make sure the GEMINI_API_KEY is configured in AI Studio Secrets.",
                        timestamp = replyTime
                    )
                    messageDao.insertMessage(errorMessage)
                    contactDao.updateLastMessage(chatPhone, "[Connection issue details]", replyTime)
                }
            } else {
                // Return a friendly simulated status reply
                delay(1500) // typing simulation delay
                val replyText = getSimulatedReply(contact.name, content)
                val replyTime = System.currentTimeMillis()
                val simulatedMessage = Message(
                    chatPhone = chatPhone,
                    sender = "them",
                    content = replyText,
                    timestamp = replyTime
                )
                messageDao.insertMessage(simulatedMessage)
                contactDao.updateLastMessage(chatPhone, replyText, replyTime)
            }
        }
    }

    private fun getSimulatedGroupReply(senderName: String, userMessage: String): String {
        val clean = userMessage.lowercase().trim()
        val firstName = senderName.split(" ").firstOrNull() ?: senderName
        return when {
            clean.contains("hello") || clean.contains("hi") || clean.contains("hey") -> {
                "Hey! Quick question, are we still on for the group plan?"
            }
            clean.contains("cabin") || clean.contains("mountains") || clean.contains("lake") -> {
                "Oh definitely! Count me in. Let's make it happen! ⛺"
            }
            clean.contains("yes") || clean.contains("yep") || clean.contains("sure") || clean.contains("agree") -> {
                "Awesome! Let me know if you need help organizing anything."
            }
            clean.contains("no") || clean.contains("nope") -> {
                "Ah too bad, let's discuss alternative options then."
            }
            else -> {
                listOf(
                    "That sounds perfect! Let's do it.",
                    "Wait, what was the plan again? I missed a few texts.",
                    "Haha nice, count me in!",
                    "Agreed! I'll check my schedule tonight.",
                    "Sounds like a great idea, $firstName approves! 👍"
                ).random()
            }
        }
    }

    private fun getSimulatedReply(name: String, userMessage: String): String {
        val clean = userMessage.lowercase().trim()
        return when {
            clean.contains("hello") || clean.contains("hi") || clean.contains("hey") -> {
                "Hey there! Great to hear from you. How's your day going?"
            }
            clean.contains("call") -> {
                "I'm a bit busy at the moment, but feel free to start an audio or video call right now from the top bar! The preview works."
            }
            clean.contains("developer") || clean.contains("code") -> {
                "Awesome! Kotlin and Compose are fantastic to build with."
            }
            clean.contains("design") || clean.contains("figma") -> {
                "Yes, I'm working on polishing up the Material 3 design spec. Let's do a voice call soon!"
            }
            else -> {
                listOf(
                    "Got it! Let's catch up on call later if possible.",
                    "Sounds good to me! Let's talk more soon.",
                    "Oh nice! Keep me posted on that.",
                    "Haha love that! Chat later!",
                    "Good stuff! Talk soon."
                ).random()
            }
        }
    }

    private suspend fun getGeminiResponse(userPrompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "Hi! I am Gemini. It looks like you need to enter your actual GEMINI_API_KEY in the Secrets Panel in AI Studio to get dynamic answers. However, my calling and chat shell are completely functional!"
        }

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = userPrompt)))
            ),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(
                text = "You are a helpful companion contact inside a secure Agneis mock messaging application with a beautiful fluid ocean theme. " +
                       "Reply in a short, conversational, messaging-style format, typically 1 to 3 sentences. " +
                       "Keep your answers friendly and casual, matching a standard text messaging dialogue."
            )))
        )

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        val service = retrofit.create(GeminiApiService::class.java)
        val response = service.generateContent(apiKey, request)
        response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "No reply text obtained."
    }
}
