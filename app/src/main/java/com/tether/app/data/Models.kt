package com.tether.app.data

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val username: String = "",
    val bio: String = "Hey there! Tethering from my email.",
    val photoUrl: String = "",
    val isOnline: Boolean = true
)

data class ChatPreview(
    val chatId: String = "",
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantEmails: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val scratchpadText: String = "",
    val isHidden: Boolean = false,
    val lastMessage: String = "",
    val lastTimestamp: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isEdited: Boolean = false,
    val isDeletedForEveryone: Boolean = false,
    val audioUrl: String = "",
    val audioDuration: Long = 0L,
    val imageUrl: String = "",
    val documentUrl: String = "",
    val documentName: String = "",
    val locationText: String = "",
    val isWhisper: Boolean = false
)

data class LudoState(
    val player1Uid: String = "",
    val player2Uid: String = "",
    val turnUid: String = "",
    val diceRoll: Int = 0,
    val hasRolled: Boolean = false,
    val tokenPositions: Map<String, List<Int>> = emptyMap(),
    val winnerUid: String? = null,
    val lastActionText: String = "Quick Ludo started! Roll the dice."
)
