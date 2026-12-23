package com.tether.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tether.app.ui.theme.*
import com.tether.app.data.ChatMessage
import com.tether.app.viewmodel.TetherViewModel
import java.text.SimpleDateFormat
import java.util.*

// SCREEN 4: CHATS HOME
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHomeScreen(
    vm: TetherViewModel,
    onOpenChat: (chatId: String, title: String) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val chats by vm.chats.collectAsState()
    val myUid = vm.currentUid ?: ""

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = { Text("TETHER", color = TetherTeal, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNewChat) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add via Email", tint = TetherTeal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TetherBg)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = TetherSurface) {
                NavigationBarItem(
                    selected = true,
                    onClick = {},
                    icon = { Icon(Icons.Default.Chat, contentDescription = "Chats") },
                    label = { Text("Chats") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { padding ->
        if (chats.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No conversations yet", color = TetherTextSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onNewChat,
                        colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
                    ) {
                        Text("Start Chat via Email", color = Color.Black)
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(chats) { chat ->
                    val otherUid = chat.participants.firstOrNull { it != myUid } ?: ""
                    val otherName = chat.participantNames[otherUid] ?: "Unknown"
                    val otherPhoto = chat.participantPhotos[otherUid] ?: ""
                    val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault())
                        .format(Date(chat.lastTimestamp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(chat.chatId, otherName) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(TetherSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (otherPhoto.isNotBlank()) {
                                coil.compose.AsyncImage(
                                    model = vm.base64ToByteArray(otherPhoto),
                                    contentDescription = "Peer Profile Picture",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Text(
                                    otherName.take(1).uppercase(),
                                    color = TetherTeal,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(otherName, color = TetherTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(chat.lastMessage, color = TetherTextSecondary, maxLines = 1, fontSize = 14.sp)
                        }
                        Text(timeText, color = TetherTeal, fontSize = 12.sp)
                    }
                    HorizontalDivider(color = TetherSurface)
                }
            }
        }
    }
}

// SCREEN 5: CHAT CONVERSATION
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatConversationScreen(
    vm: TetherViewModel,
    chatId: String,
    peerName: String,
    onBack: () -> Unit,
    onStartCall: (peerName: String) -> Unit
) {
    LaunchedEffect(chatId) { vm.observeMessages(chatId) }

    val messages by vm.messages.collectAsState()
    val myUid = vm.currentUid ?: ""
    var inputText by remember { mutableStateOf("") }
    var selectedMessageForAction by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editText by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

    selectedMessageForAction?.let { msg ->
        val canEdit = System.currentTimeMillis() - msg.timestamp <= 15 * 60 * 1000L
        AlertDialog(
            onDismissRequest = { selectedMessageForAction = null },
            title = { Text("Message Options", color = TetherTextPrimary) },
            containerColor = TetherSurface,
            text = {
                Column {
                    if (canEdit && !msg.isDeletedForEveryone) {
                        TextButton(onClick = {
                            editingMessage = msg
                            editText = msg.text
                            editError = null
                            selectedMessageForAction = null
                        }) {
                            Text("Edit Message", color = TetherTeal, fontSize = 16.sp)
                        }
                    }
                    if (!msg.isDeletedForEveryone) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = {
                            vm.deleteMessageForEveryone(chatId, msg.id)
                            selectedMessageForAction = null
                        }) {
                            Text("Delete for Everyone", color = TetherDanger, fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message", color = TetherTextPrimary) },
            containerColor = TetherSurface,
            text = {
                Column {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it; editError = null },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    editError?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = TetherDanger, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.editMessage(chatId, msg.id, editText, msg.timestamp) { success, error ->
                            if (success) {
                                editingMessage = null
                            } else {
                                editError = error
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
                ) {
                    Text("Update", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel", color = TetherTextSecondary)
                }
            }
        )
    }

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = { Text(peerName, color = TetherTextPrimary, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TetherTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { onStartCall(peerName) }) {
                        Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = TetherTeal)
                    }
                    IconButton(onClick = { onStartCall(peerName) }) {
                        Icon(Icons.Default.Call, contentDescription = "Audio Call", tint = TetherTeal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TetherSurface)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(messages) { msg ->
                    val isMine = msg.senderId == myUid
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isMine) TetherTeal else TetherBubbleIncoming)
                                .clickable(enabled = isMine && !msg.isDeletedForEveryone) {
                                    selectedMessageForAction = msg
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (msg.isDeletedForEveryone) "This message was deleted" else msg.text,
                                    color = if (isMine) Color.Black else TetherTextPrimary,
                                    fontSize = 15.sp,
                                    fontStyle = if (msg.isDeletedForEveryone) FontStyle.Italic else FontStyle.Normal
                                )
                                if (msg.isEdited && !msg.isDeletedForEveryone) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "edited",
                                        color = if (isMine) Color.DarkGray else TetherTextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TetherSurface)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Type a message...") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        vm.sendMessage(chatId, inputText)
                        inputText = ""
                    },
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(TetherTeal)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.Black)
                }
            }
        }
    }
}

// SCREEN 6: ADD VIA EMAIL
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewConversationScreen(
    vm: TetherViewModel,
    onBack: () -> Unit,
    onChatReady: (chatId: String, peerName: String) -> Unit
) {
    var emailQuery by remember { mutableStateOf("") }
    val foundUser by vm.searchResult.collectAsState()
    val status by vm.statusMessage.collectAsState()
    val context = LocalContext.current

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = { Text("New Conversation", color = TetherTextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TetherTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TetherBg)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = emailQuery,
                    onValueChange = { emailQuery = it; vm.clearStatus() },
                    placeholder = { Text("friend@email.com") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { vm.searchUserByEmail(emailQuery) },
                    colors = ButtonDefaults.buttonColors(containerColor = TetherTeal),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.Black)
                }
            }

            status?.let {
                Spacer(modifier = Modifier.height(12.dp))
                Text(it, color = TetherTextSecondary, fontSize = 13.sp)
            }

            foundUser?.let { user ->
                Spacer(modifier = Modifier.height(20.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = TetherSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(TetherBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (user.photoUrl.isNotBlank()) {
                                coil.compose.AsyncImage(
                                    model = vm.base64ToByteArray(user.photoUrl),
                                    contentDescription = "User Profile Picture",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Text(
                                    user.fullName.take(1).uppercase(),
                                    color = TetherTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.fullName, color = TetherTextPrimary, fontWeight = FontWeight.Bold)
                            Text(user.email, color = TetherTextSecondary, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { vm.startOrOpenChat(user, onChatReady) },
                            colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
                        ) {
                            Text("Message", color = Color.Black)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Join me on Tether — chat using just your email!")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Invite to Tether"))
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Email, contentDescription = null, tint = TetherTeal)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Invite by Email", color = TetherTeal)
            }
        }
    }
}
