package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY lastMessageTime DESC")
    fun getAllContacts(): Flow<List<Contact>>

    @Query("SELECT * FROM contacts WHERE phone = :phone LIMIT 1")
    suspend fun getContact(phone: String): Contact?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: Contact)

    @Update
    suspend fun updateContact(contact: Contact)

    @Query("UPDATE contacts SET lastMessage = :lastMessage, lastMessageTime = :lastMessageTime WHERE phone = :phone")
    suspend fun updateLastMessage(phone: String, lastMessage: String, lastMessageTime: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatPhone = :chatPhone ORDER BY timestamp ASC")
    fun getMessagesForChat(chatPhone: String): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun getAllCallLogs(): Flow<List<CallLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(callLog: CallLog)

    @Query("DELETE FROM call_logs")
    suspend fun clearAllCallLogs()
}

@Database(entities = [Contact::class, Message::class, CallLog::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun messageDao(): MessageDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "agneis_database"
                )
                .fallbackToDestructiveMigration()
                .addCallback(DatabaseCallback(scope))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateDb(database.contactDao(), database.messageDao(), database.callLogDao())
                }
            }
        }

        suspend fun populateDb(contactDao: ContactDao, messageDao: MessageDao, callLogDao: CallLogDao) {
            // Pre-populate default contacts
            val gemini = Contact(
                phone = "+1 (800) GEMINI",
                name = "Gemini AI Assistant",
                avatarUrl = "https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=150",
                isAi = true,
                statusMessage = "Always online. Ask me anything, or start an audio/video call!",
                lastMessage = "Hey! I am your AI assistant. Start typing below...",
                lastMessageTime = System.currentTimeMillis() - 600000
            )

            val emily = Contact(
                phone = "+1 (555) 0199",
                name = "Emily Rogers",
                avatarUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                isAi = false,
                statusMessage = "Designing beautiful layouts 🎨",
                lastMessage = "Let me know when we can review the Figma design for the call screen!",
                lastMessageTime = System.currentTimeMillis() - 3600000
            )

            val alex = Contact(
                phone = "+1 (555) 0145",
                name = "Alex Vance",
                avatarUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                isAi = false,
                statusMessage = "Building things with Jetpack Compose 🚀",
                lastMessage = "The camera preview integration works perfectly!",
                lastMessageTime = System.currentTimeMillis() - 7200000
            )

            val mom = Contact(
                phone = "+1 (555) mom-love",
                name = "Mom ❤️",
                avatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150",
                isAi = false,
                statusMessage = "At home 🏡",
                lastMessage = "Did you eat your lunch? Call me when you get free.",
                lastMessageTime = System.currentTimeMillis() - 86400000
            )

            val familyGroup = Contact(
                phone = "group_family_reunion",
                name = "Family Reunion 🏖️",
                avatarUrl = "https://images.unsplash.com/photo-1511895426328-dc8714191300?w=150",
                isAi = false,
                statusMessage = "Planning our summer getaway!",
                lastMessage = "Alex Vance: I'll book the cabin close to the lake!",
                lastMessageTime = System.currentTimeMillis() - 120000,
                isGroup = true,
                groupParticipants = "+1 (555) 0199,+1 (555) 0145,+1 (555) mom-love"
            )

            contactDao.insertContact(gemini)
            contactDao.insertContact(emily)
            contactDao.insertContact(alex)
            contactDao.insertContact(mom)
            contactDao.insertContact(familyGroup)

            // Initial messages
            messageDao.insertMessage(Message(chatPhone = gemini.phone, sender = "them", content = "Hey! I am your AI assistant. Start typing below...", timestamp = gemini.lastMessageTime))
            
            messageDao.insertMessage(Message(chatPhone = emily.phone, sender = "them", content = "Hey there!", timestamp = emily.lastMessageTime - 300000))
            messageDao.insertMessage(Message(chatPhone = emily.phone, sender = "me", content = "Hey Emily, what's up?", timestamp = emily.lastMessageTime - 200000))
            messageDao.insertMessage(Message(chatPhone = emily.phone, sender = "them", content = "Let me know when we can review the Figma design for the call screen!", timestamp = emily.lastMessageTime))
            
            messageDao.insertMessage(Message(chatPhone = alex.phone, sender = "them", content = "The camera preview integration works perfectly!", timestamp = alex.lastMessageTime))
            
            messageDao.insertMessage(Message(chatPhone = mom.phone, sender = "them", content = "Did you eat your lunch? Call me when you get free.", timestamp = mom.lastMessageTime))

            // Seeding group comments
            val groupTime = familyGroup.lastMessageTime
            messageDao.insertMessage(Message(chatPhone = "group_family_reunion", sender = "them", content = "Hey everyone! Where should we start planning our getaway this year?", timestamp = groupTime - 1200000, senderName = "Mom ❤️"))
            messageDao.insertMessage(Message(chatPhone = "group_family_reunion", sender = "them", content = "Oh exciting! I'm thinking about the mountains or a lake cabin.", timestamp = groupTime - 600000, senderName = "Emily Rogers"))
            messageDao.insertMessage(Message(chatPhone = "group_family_reunion", sender = "me", content = "A lake cabin sounds amazing!", timestamp = groupTime - 300000, senderName = "me"))
            messageDao.insertMessage(Message(chatPhone = "group_family_reunion", sender = "them", content = "I'll book the cabin close to the lake!", timestamp = groupTime, senderName = "Alex Vance"))

            // Add some initial call logs
            callLogDao.insertCallLog(
                CallLog(
                    contactName = "Emily Rogers",
                    contactPhone = "+1 (555) 0199",
                    contactAvatarUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                    callType = "video",
                    direction = "incoming",
                    timestamp = System.currentTimeMillis() - 17200000,
                    durationSeconds = 142
                )
            )

            callLogDao.insertCallLog(
                CallLog(
                    contactName = "Alex Vance",
                    contactPhone = "+1 (555) 0145",
                    contactAvatarUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                    callType = "audio",
                    direction = "outgoing",
                    timestamp = System.currentTimeMillis() - 34000000,
                    durationSeconds = 485
                )
            )

            callLogDao.insertCallLog(
                CallLog(
                    contactName = "Mom ❤️",
                    contactPhone = "+1 (555) mom-love",
                    contactAvatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150",
                    callType = "audio",
                    direction = "missed",
                    timestamp = System.currentTimeMillis() - 86450000,
                    durationSeconds = 0
                )
            )
        }
    }
}
