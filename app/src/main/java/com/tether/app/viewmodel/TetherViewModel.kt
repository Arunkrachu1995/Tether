package com.tether.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.tether.app.data.ChatMessage
import com.tether.app.data.ChatPreview
import com.tether.app.data.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class TetherViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser

    private val _chats = MutableStateFlow<List<ChatPreview>>(emptyList())
    val chats: StateFlow<List<ChatPreview>> = _chats

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _searchResult = MutableStateFlow<UserProfile?>(null)
    val searchResult: StateFlow<UserProfile?> = _searchResult

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private var chatsListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null

    val currentUid: String? get() = auth.currentUser?.uid
    val isLoggedIn: Boolean get() = auth.currentUser != null

    init {
        if (isLoggedIn) {
            loadCurrentUserProfile()
            observeChats()
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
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

    fun saveProfile(fullName: String, username: String, bio: String, photoUri: android.net.Uri?, onSaved: () -> Unit) {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            try {
                var photoUrl = _currentUser.value?.photoUrl ?: ""
                if (photoUri != null) {
                    val ref = com.google.firebase.storage.FirebaseStorage.getInstance().reference.child("profile_pics/${user.uid}.jpg")
                    ref.putFile(photoUri).await()
                    photoUrl = ref.downloadUrl.await().toString()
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
                onSaved()
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun saveProfile(fullName: String, username: String, bio: String, onSaved: () -> Unit) {
        saveProfile(fullName, username, bio, null, onSaved)
    }

    fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        photoUri: android.net.Uri?,
        removePhoto: Boolean,
        onUpdated: () -> Unit
    ) {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            try {
                var photoUrl = _currentUser.value?.photoUrl ?: ""
                if (removePhoto) {
                    photoUrl = ""
                    try {
                        val ref = com.google.firebase.storage.FirebaseStorage.getInstance()
                            .reference.child("profile_pics/${user.uid}.jpg")
                        ref.delete().await()
                    } catch (e: Exception) {
                        android.util.Log.d("Tether", "Delete photo ignored: ${e.localizedMessage}")
                    }
                } else if (photoUri != null) {
                    val ref = com.google.firebase.storage.FirebaseStorage.getInstance()
                        .reference.child("profile_pics/${user.uid}.jpg")
                    ref.putFile(photoUri).await()
                    photoUrl = ref.downloadUrl.await().toString()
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
                    _chats.value = list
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

    fun sendMessage(chatId: String, text: String) {
        val uid = currentUid ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val now = System.currentTimeMillis()
        val msg = ChatMessage(senderId = uid, text = trimmed, timestamp = now)
        val chatRef = db.collection("chats").document(chatId)

        chatRef.collection("messages").add(msg)
        chatRef.update(mapOf("lastMessage" to trimmed, "lastTimestamp" to now))
    }

    fun signOut(onSignedOut: () -> Unit) {
        chatsListener?.remove()
        messagesListener?.remove()
        auth.signOut()
        _currentUser.value = null
        _chats.value = emptyList()
        _messages.value = emptyList()
        onSignedOut()
    }

    override fun onCleared() {
        chatsListener?.remove()
        messagesListener?.remove()
        super.onCleared()
    }
}
