package com.tether.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.tether.app.data.ChatMessage
import com.tether.app.data.ChatPreview
import com.tether.app.data.LudoState
import com.tether.app.data.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class TetherViewModel(application: Application) : AndroidViewModel(application), androidx.lifecycle.DefaultLifecycleObserver {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val prefs = application.getSharedPreferences("tether_stealth", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser

    private val _allChats = MutableStateFlow<List<ChatPreview>>(emptyList())

    private val _hiddenChatIds = MutableStateFlow<Set<String>>(loadHiddenIds())

    private fun loadHiddenIds(): Set<String> {
        return prefs.getStringSet("hidden_chats", emptySet()) ?: emptySet()
    }

    private fun saveHiddenIds(ids: Set<String>) {
        prefs.edit().putStringSet("hidden_chats", ids).apply()
        _hiddenChatIds.value = ids
    }

    val chats: StateFlow<List<ChatPreview>> = combine(_allChats, _hiddenChatIds) { all, hidden ->
        all.filter { !hidden.contains(it.chatId) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hiddenChats: StateFlow<List<ChatPreview>> = combine(_allChats, _hiddenChatIds) { all, hidden ->
        all.filter { hidden.contains(it.chatId) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val isStealthVaultUnlocked = MutableStateFlow(false)

    fun lockStealthVault() {
        isStealthVaultUnlocked.value = false
    }

    fun toggleHideChat(chatId: String) {
        val current = _hiddenChatIds.value.toMutableSet()
        if (current.contains(chatId)) {
            current.remove(chatId)
        } else {
            current.add(chatId)
        }
        saveHiddenIds(current)
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _currentChat = MutableStateFlow<ChatPreview?>(null)
    val currentChat: StateFlow<ChatPreview?> = _currentChat

    private val _ludoState = MutableStateFlow<LudoState?>(null)
    val ludoState: StateFlow<LudoState?> = _ludoState

    private val _searchResult = MutableStateFlow<UserProfile?>(null)
    val searchResult: StateFlow<UserProfile?> = _searchResult

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private var chatsListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null
    private var chatListener: ListenerRegistration? = null
    private var ludoListener: ListenerRegistration? = null

    val currentUid: String? get() = auth.currentUser?.uid
    val isLoggedIn: Boolean get() = auth.currentUser != null

    init {
        isStealthVaultUnlocked.value = false
        if (isLoggedIn) {
            loadCurrentUserProfile()
            observeChats()
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun setStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun authenticate(
        email: String,
        password: String,
        isSignUp: Boolean,
        onSuccess: (isNewUser: Boolean) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isEmpty() || password.length < 6) {
            _statusMessage.value = "Enter a valid email and 6+ character password."
            return
        }
        viewModelScope.launch {
            try {
                if (isSignUp) {
                    auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                    auth.currentUser?.sendEmailVerification()
                    onSuccess(true)
                } else {
                    auth.signInWithEmailAndPassword(cleanEmail, password).await()
                    loadCurrentUserProfile()
                    observeChats()
                    onSuccess(false)
                }
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Authentication failed"
            }
        }
    }

    fun saveProfile(fullName: String, username: String, bio: String, photoBase64: String, onSaved: () -> Unit) {
        val user = auth.currentUser ?: return
        val currentPhoto = _currentUser.value?.photoUrl ?: ""
        val finalPhoto = if (photoBase64.isNotEmpty()) photoBase64 else currentPhoto
        val profile = UserProfile(
            uid = user.uid,
            email = (user.email ?: "").lowercase(),
            fullName = fullName.trim().ifEmpty { "Tether User" },
            username = username.trim().removePrefix("@"),
            bio = bio.trim(),
            photoUrl = finalPhoto,
            isOnline = true
        )
        viewModelScope.launch {
            try {
                db.collection("users").document(user.uid).set(profile).await()
                _currentUser.value = profile
                observeChats()
                onSaved()
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun saveProfile(fullName: String, username: String, bio: String, onSaved: () -> Unit) {
        saveProfile(fullName, username, bio, "", onSaved)
    }

    fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        photoBase64: String,
        removePhoto: Boolean,
        onUpdated: () -> Unit
    ) {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            try {
                var photoUrl = _currentUser.value?.photoUrl ?: ""
                if (removePhoto) {
                    photoUrl = ""
                } else if (photoBase64.isNotEmpty()) {
                    photoUrl = photoBase64
                }
                val profile = UserProfile(
                    uid = user.uid,
                    email = (user.email ?: "").lowercase(),
                    fullName = fullName.trim().ifEmpty { "Tether User" },
                    username = username.trim().removePrefix("@"),
                    bio = bio.trim(),
                    photoUrl = photoUrl,
                    isOnline = true
                )
                db.collection("users").document(user.uid).set(profile).await()
                _currentUser.value = profile
                observeChats()
                onUpdated()
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    fun uriToBase64(context: android.content.Context, uri: android.net.Uri): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, 300, 300, true)
            val outputStream = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, outputStream)
            val bytes = outputStream.toByteArray()
            "data:image/jpeg;base64," + android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT)
        } catch (e: Exception) {
            ""
        }
    }

    fun base64ToByteArray(base64Str: String?): ByteArray? {
        if (base64Str.isNullOrBlank()) return null
        return try {
            val cleanStr = if (base64Str.contains(",")) base64Str.substringAfter(",") else base64Str
            android.util.Base64.decode(cleanStr, android.util.Base64.DEFAULT)
        } catch (e: Exception) {
            null
        }
    }

    fun loadCurrentUserProfile() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            try {
                val doc = db.collection("users").document(uid).get().await()
                _currentUser.value = doc.toObject(UserProfile::class.java)
            } catch (_: Exception) {}
        }
    }

    fun observeChats() {
        val uid = currentUid ?: return
        chatsListener?.remove()
        chatsListener = db.collection("chats")
            .whereArrayContains("participants", uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val list = snapshot.documents
                        .mapNotNull { it.toObject(ChatPreview::class.java) }
                        .sortedByDescending { it.lastTimestamp }
                    _allChats.value = list
                }
            }
    }

    fun searchUserByEmail(email: String) {
        val queryEmail = email.trim().lowercase()
        if (queryEmail.isEmpty()) {
            _searchResult.value = null
            return
        }
        viewModelScope.launch {
            try {
                val snap = db.collection("users")
                    .whereEqualTo("email", queryEmail)
                    .get().await()
                val found = snap.documents.firstOrNull()?.toObject(UserProfile::class.java)
                _searchResult.value = if (found?.uid != currentUid) found else null
                if (_searchResult.value == null) {
                    _statusMessage.value = "No user found with $queryEmail"
                }
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage
            }
        }
    }

    fun startOrOpenChat(otherUser: UserProfile, onReady: (chatId: String, otherName: String) -> Unit) {
        val me = _currentUser.value ?: return
        val chatId = if (me.uid < otherUser.uid) "${me.uid}_${otherUser.uid}" else "${otherUser.uid}_${me.uid}"
        val chatRef = db.collection("chats").document(chatId)

        viewModelScope.launch {
            try {
                val snap = chatRef.get().await()
                if (snap.exists()) {
                    chatRef.update(
                        mapOf(
                            "participantNames" to mapOf(me.uid to me.fullName, otherUser.uid to otherUser.fullName),
                            "participantPhotos" to mapOf(me.uid to me.photoUrl, otherUser.uid to otherUser.photoUrl)
                        )
                    ).await()
                } else {
                    val newChat = ChatPreview(
                        chatId = chatId,
                        participants = listOf(me.uid, otherUser.uid),
                        participantNames = mapOf(me.uid to me.fullName, otherUser.uid to otherUser.fullName),
                        participantEmails = mapOf(me.uid to me.email, otherUser.uid to otherUser.email),
                        participantPhotos = mapOf(me.uid to me.photoUrl, otherUser.uid to otherUser.photoUrl),
                        lastMessage = "Started a conversation",
                        lastTimestamp = System.currentTimeMillis()
                    )
                    chatRef.set(newChat).await()
                }
                onReady(chatId, otherUser.fullName)
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage
            }
        }
    }

    fun observeMessages(chatId: String) {
        messagesListener?.remove()
        messagesListener = db.collection("chats").document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    _messages.value = snapshot.documents.mapNotNull {
                        it.toObject(ChatMessage::class.java)?.copy(id = it.id)
                    }
                }
            }
    }

    fun sendMessage(chatId: String, text: String, isWhisper: Boolean = false) {
        val uid = currentUid ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val now = System.currentTimeMillis()
        val displayMessage = if (isWhisper) "👻 Whisper message" else trimmed
        val msg = ChatMessage(
            senderId = uid,
            text = trimmed,
            timestamp = now,
            isWhisper = isWhisper
        )
        val chatRef = db.collection("chats").document(chatId)

        chatRef.collection("messages").add(msg)
        chatRef.update(mapOf("lastMessage" to displayMessage, "lastTimestamp" to now))
    }

    fun sendVoiceNote(chatId: String, audioUri: android.net.Uri, durationMs: Long, onComplete: () -> Unit) {
        val uid = currentUid ?: return
        val now = System.currentTimeMillis()
        val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
            .child("voice_notes/$chatId/$now.m4a")

        viewModelScope.launch {
            try {
                storageRef.putFile(audioUri).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()

                val msg = ChatMessage(
                    senderId = uid,
                    text = "🎤 Voice note",
                    timestamp = now,
                    audioUrl = downloadUrl,
                    audioDuration = durationMs
                )
                val chatRef = db.collection("chats").document(chatId)
                chatRef.collection("messages").add(msg).await()
                chatRef.update(mapOf("lastMessage" to "🎤 Voice note", "lastTimestamp" to now)).await()
                onComplete()
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to send voice note"
                onComplete()
            }
        }
    }

    fun sendImageMessage(chatId: String, imageBase64: String) {
        val uid = currentUid ?: return
        val now = System.currentTimeMillis()
        val msg = ChatMessage(
            senderId = uid,
            text = "📷 Photo",
            timestamp = now,
            imageUrl = imageBase64
        )
        val chatRef = db.collection("chats").document(chatId)
        chatRef.collection("messages").add(msg)
        chatRef.update(mapOf("lastMessage" to "📷 Photo", "lastTimestamp" to now))
    }

    fun sendDocumentMessage(chatId: String, docName: String, docUriStr: String) {
        val uid = currentUid ?: return
        val now = System.currentTimeMillis()
        val msg = ChatMessage(
            senderId = uid,
            text = "📁 Document: $docName",
            timestamp = now,
            documentUrl = docUriStr,
            documentName = docName
        )
        val chatRef = db.collection("chats").document(chatId)
        chatRef.collection("messages").add(msg)
        chatRef.update(mapOf("lastMessage" to "📁 Document: $docName", "lastTimestamp" to now))
    }

    fun sendLocationMessage(chatId: String, locationText: String) {
        val uid = currentUid ?: return
        val now = System.currentTimeMillis()
        val msg = ChatMessage(
            senderId = uid,
            text = "📍 Location: $locationText",
            timestamp = now,
            locationText = locationText
        )
        val chatRef = db.collection("chats").document(chatId)
        chatRef.collection("messages").add(msg)
        chatRef.update(mapOf("lastMessage" to "📍 Location", "lastTimestamp" to now))
    }

    fun editMessage(chatId: String, messageId: String, newText: String, messageTimestamp: Long, onResult: (Boolean, String?) -> Unit) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) {
            onResult(false, "Message cannot be empty")
            return
        }
        val fifteenMinutesMs = 15 * 60 * 1000L
        if (System.currentTimeMillis() - messageTimestamp > fifteenMinutesMs) {
            onResult(false, "You can only edit messages within 15 minutes.")
            return
        }

        viewModelScope.launch {
            try {
                db.collection("chats").document(chatId)
                    .collection("messages").document(messageId)
                    .update(mapOf("text" to trimmed, "isEdited" to true))
                    .await()
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to edit message")
            }
        }
    }

    fun deleteMessageForEveryone(chatId: String, messageId: String) {
        viewModelScope.launch {
            try {
                db.collection("chats").document(chatId)
                    .collection("messages").document(messageId)
                    .update(mapOf("text" to "This message was deleted", "isDeletedForEveryone" to true))
                    .await()
            } catch (_: Exception) {}
        }
    }

    fun observeChat(chatId: String) {
        chatListener?.remove()
        chatListener = db.collection("chats").document(chatId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    _currentChat.value = snapshot.toObject(ChatPreview::class.java)
                }
            }
    }

    fun updateScratchpad(chatId: String, newText: String) {
        db.collection("chats").document(chatId)
            .update("scratchpadText", newText)
    }

    fun observeLudoGame(chatId: String) {
        ludoListener?.remove()
        ludoListener = db.collection("chats").document(chatId)
            .collection("game").document("state")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    _ludoState.value = snapshot.toObject(LudoState::class.java)
                } else {
                    _ludoState.value = null
                }
            }
    }

    fun startLudoGame(chatId: String, peerUid: String) {
        val uid = currentUid ?: return
        val initialState = LudoState(
            player1Uid = uid,
            player2Uid = peerUid,
            turnUid = uid,
            diceRoll = 0,
            hasRolled = false,
            tokenPositions = mapOf(
                uid to listOf(-1, -1),
                peerUid to listOf(-1, -1)
            ),
            winnerUid = null,
            lastActionText = "Quick Ludo started! Roll the dice."
        )
        db.collection("chats").document(chatId)
            .collection("game").document("state")
            .set(initialState)
    }

    fun rollLudoDice(chatId: String) {
        val uid = currentUid ?: return
        val state = _ludoState.value ?: return
        if (state.turnUid != uid || state.hasRolled || state.winnerUid != null) return

        val roll = (1..6).random()
        val updated = state.copy(diceRoll = roll, hasRolled = true, lastActionText = "Rolled $roll! Tap a token to move.")
        db.collection("chats").document(chatId)
            .collection("game").document("state")
            .set(updated)
    }

    fun moveLudoToken(chatId: String, tokenIndex: Int) {
        val uid = currentUid ?: return
        val state = _ludoState.value ?: return
        if (state.turnUid != uid || !state.hasRolled || state.winnerUid != null) return

        val roll = state.diceRoll
        val positions = state.tokenPositions.toMutableMap()
        val myTokens = positions[uid]?.toMutableList() ?: mutableListOf(-1, -1)
        val currentPos = myTokens[tokenIndex]

        val peerUid = if (state.player1Uid == uid) state.player2Uid else state.player1Uid
        val peerTokens = positions[peerUid]?.toMutableList() ?: mutableListOf(-1, -1)

        val newPos = if (currentPos == -1) 0 else minOf(28, currentPos + roll)
        myTokens[tokenIndex] = newPos
        positions[uid] = myTokens

        var actionText = "Moved token by $roll."
        if (newPos < 28) {
            for (i in peerTokens.indices) {
                if (peerTokens[i] == newPos) {
                    peerTokens[i] = -1
                    actionText = "Captured opponent token!"
                    positions[peerUid] = peerTokens
                }
            }
        }

        val hasWon = myTokens.all { it == 28 }
        val winner = if (hasWon) uid else null
        val nextTurn = if (roll == 6 && !hasWon) uid else peerUid

        val updated = state.copy(
            turnUid = if (winner != null) "" else nextTurn,
            diceRoll = 0,
            hasRolled = false,
            tokenPositions = positions,
            winnerUid = winner,
            lastActionText = if (winner != null) "🎉 You won Quick Ludo!" else actionText
        )

        db.collection("chats").document(chatId)
            .collection("game").document("state")
            .set(updated)
    }

    fun signOut(onSignedOut: () -> Unit) {
        chatsListener?.remove()
        messagesListener?.remove()
        chatListener?.remove()
        ludoListener?.remove()
        auth.signOut()
        _currentUser.value = null
        _allChats.value = emptyList()
        _messages.value = emptyList()
        _currentChat.value = null
        _ludoState.value = null
        isStealthVaultUnlocked.value = false
        onSignedOut()
    }

    override fun onCleared() {
        chatsListener?.remove()
        messagesListener?.remove()
        chatListener?.remove()
        ludoListener?.remove()
        super.onCleared()
    }
}
