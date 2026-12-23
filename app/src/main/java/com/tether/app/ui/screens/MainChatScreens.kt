package com.tether.app.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tether.app.ui.theme.*
import com.tether.app.data.ChatMessage
import com.tether.app.data.ChatPreview
import com.tether.app.viewmodel.TetherViewModel
import java.text.SimpleDateFormat
import java.util.*

fun getFileName(context: android.content.Context, uri: Uri): String? {
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        try {
            if (cursor != null && cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx != -1) result = cursor.getString(idx)
            }
        } finally {
            cursor?.close()
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/')
        if (cut != null && cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result
}

fun launchBiometricPrompt(
    context: android.content.Context,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context as? androidx.fragment.app.FragmentActivity
    if (activity == null) {
        onSuccess()
        return
    }

    val executor = ContextCompat.getMainExecutor(context)
    val biometricPrompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }
            override fun onAuthenticationFailed() {
                onError("Authentication failed")
            }
        }
    )

    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Stealth Vault")
        .setSubtitle("Authenticate with fingerprint or face unlock to access hidden chats")
        .setNegativeButtonText("Cancel")
        .build()

    biometricPrompt.authenticate(promptInfo)
}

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
    val hiddenChats by vm.hiddenChats.collectAsState()
    val isVaultUnlocked by vm.isStealthVaultUnlocked.collectAsState()
    val displayChats = if (isVaultUnlocked) hiddenChats else chats
    val myUid = vm.currentUid ?: ""
    val context = LocalContext.current
    var selectedChatForHide by remember { mutableStateOf<ChatPreview?>(null) }

    selectedChatForHide?.let { chat ->
        AlertDialog(
            onDismissRequest = { selectedChatForHide = null },
            title = { Text(if (chat.isHidden) "Unhide Chat" else "Hide in Stealth Vault", color = TetherTextPrimary) },
            containerColor = TetherSurface,
            text = {
                Text(
                    if (chat.isHidden) "Move this chat back to the main Chats Home screen?" else "Hide this chat into Stealth Vault (accessible by long-pressing the TETHER logo and passing biometric auth)?",
                    color = TetherTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.toggleHideChat(chat.chatId)
                        selectedChatForHide = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
                ) {
                    Text(if (chat.isHidden) "Unhide" else "Hide", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedChatForHide = null }) {
                    Text("Cancel", color = TetherTextSecondary)
                }
            }
        )
    }

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isVaultUnlocked) "🔒 Stealth Vault" else "TETHER",
                        color = TetherTeal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.pointerInput(isVaultUnlocked) {
                            detectTapGestures(
                                onLongPress = {
                                    if (isVaultUnlocked) {
                                        vm.lockStealthVault()
                                    } else {
                                        launchBiometricPrompt(context, onSuccess = {
                                            vm.isStealthVaultUnlocked.value = true
                                        }, onError = {})
                                    }
                                }
                            )
                        }
                    )
                },
                actions = {
                    if (isVaultUnlocked) {
                        IconButton(onClick = { vm.lockStealthVault() }) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock Vault", tint = TetherTeal)
                        }
                    }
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
        val status by vm.statusMessage.collectAsState()
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            status?.let {
                Box(
                    modifier = Modifier.fillMaxWidth().background(TetherSurface).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(it, color = TetherDanger, fontSize = 12.sp)
                }
            }
            if (displayChats.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isVaultUnlocked) "No hidden chats in Stealth Vault" else "No conversations yet", color = TetherTextSecondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        if (!isVaultUnlocked) {
                            Button(
                                onClick = onNewChat,
                                colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
                            ) {
                                Text("Start Chat via Email", color = Color.Black)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(displayChats) { chat ->
                        val otherUid = chat.participants.firstOrNull { it != myUid } ?: ""
                        val otherName = chat.participantNames[otherUid] ?: "Unknown"
                        val otherPhoto = chat.participantPhotos[otherUid] ?: ""
                        val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault())
                            .format(Date(chat.lastTimestamp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(chat.chatId) {
                                    detectTapGestures(
                                        onTap = { onOpenChat(chat.chatId, otherName) },
                                        onLongPress = { selectedChatForHide = chat }
                                    )
                                }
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(otherName, color = TetherTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                    if (chat.isHidden) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.Lock, contentDescription = "Hidden", tint = TetherTeal, modifier = Modifier.size(14.dp))
                                    }
                                }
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
}

// SCREEN 5: CHAT CONVERSATION
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatConversationScreen(
    vm: TetherViewModel,
    chatId: String,
    peerName: String,
    onBack: () -> Unit,
    onStartCall: (peerName: String) -> Unit,
    onOpenLudo: () -> Unit
) {
    LaunchedEffect(chatId) {
        vm.observeMessages(chatId)
        vm.observeChat(chatId)
    }

    val messages by vm.messages.collectAsState()
    val currentChat by vm.currentChat.collectAsState()
    val myUid = vm.currentUid ?: ""
    var inputText by remember { mutableStateOf("") }
    var isWhisperMode by remember { mutableStateOf(false) }
    var selectedMessageForAction by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editText by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    var isRecording by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFilePath by remember { mutableStateOf<String?>(null) }
    var recordingStartTime by remember { mutableStateOf(0L) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showScratchpad by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val b64 = vm.uriToBase64(context, it)
            if (b64.isNotBlank()) {
                vm.sendImageMessage(chatId, b64)
            }
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val name = getFileName(context, it) ?: "Document.pdf"
            vm.sendDocumentMessage(chatId, name, it.toString())
        }
    }

    fun startRecording() {
        try {
            val outputDir = context.cacheDir
            val outputFile = java.io.File.createTempFile("voice_", ".m4a", outputDir)
            recordingFilePath = outputFile.absolutePath

            mediaRecorder = (if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }).apply {
                reset()
                setAudioSource(MediaRecorder.AudioSource.DEFAULT)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            recordingStartTime = System.currentTimeMillis()
        } catch (e: Exception) {
            isRecording = false
            android.util.Log.e("Tether", "Start recording failed", e)
            vm.setStatusMessage("Recording failed: ${e.localizedMessage}")
        }
    }

    fun stopRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {}
        mediaRecorder = null
        isRecording = false

        recordingFilePath?.let { path ->
            val file = java.io.File(path)
            if (file.exists()) {
                val uri = Uri.fromFile(file)
                val duration = System.currentTimeMillis() - recordingStartTime
                vm.sendVoiceNote(chatId, uri, duration) {}
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startRecording()
        } else {
            vm.setStatusMessage("Microphone permission is required to record voice notes.")
        }
    }

    if (showAttachmentMenu) {
        AlertDialog(
            onDismissRequest = { showAttachmentMenu = false },
            title = { Text("Share Attachment", color = TetherTextPrimary) },
            containerColor = TetherSurface,
            text = {
                Column {
                    TextButton(onClick = {
                        showAttachmentMenu = false
                        imagePickerLauncher.launch("image/*")
                    }) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = TetherTeal)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Gallery (Photo)", color = TetherTextPrimary, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = {
                        showAttachmentMenu = false
                        val locationStr = "Mountain View, CA (Current Location)"
                        vm.sendLocationMessage(chatId, locationStr)
                    }) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = TetherTeal)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Share Current Location", color = TetherTextPrimary, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = {
                        showAttachmentMenu = false
                        docPickerLauncher.launch("*/*")
                    }) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = TetherTeal)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Document (File)", color = TetherTextPrimary, fontSize = 16.sp)
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showScratchpad) {
        ModalBottomSheet(
            onDismissRequest = { showScratchpad = false },
            containerColor = TetherSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shared Scratchpad", color = TetherTextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    IconButton(onClick = { showScratchpad = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TetherTextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Type notes, links, or checklists. Updates live for both of you.", color = TetherTextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(16.dp))

                var noteText by remember(currentChat?.scratchpadText) {
                    mutableStateOf(currentChat?.scratchpadText ?: "")
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        vm.updateScratchpad(chatId, it)
                    },
                    placeholder = { Text("Write quick plans, links, or to-dos here...") },
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    selectedMessageForAction?.let { msg ->
        val canEdit = System.currentTimeMillis() - msg.timestamp <= 15 * 60 * 1000L
        AlertDialog(
            onDismissRequest = { selectedMessageForAction = null },
            title = { Text("Message Options", color = TetherTextPrimary) },
            containerColor = TetherSurface,
            text = {
                Column {
                    if (canEdit && !msg.isDeletedForEveryone && msg.audioUrl.isBlank() && msg.imageUrl.isBlank() && msg.documentUrl.isBlank() && msg.locationText.isBlank() && !msg.isWhisper) {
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
                    IconButton(onClick = onOpenLudo) {
                        Icon(Icons.Default.SportsEsports, contentDescription = "Quick Ludo", tint = TetherTeal)
                    }
                    IconButton(onClick = { showScratchpad = true }) {
                        Icon(Icons.Default.NoteAlt, contentDescription = "Shared Scratchpad", tint = TetherTeal)
                    }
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
        val status by vm.statusMessage.collectAsState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            status?.let {
                Box(
                    modifier = Modifier.fillMaxWidth().background(TetherSurface).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(it, color = TetherDanger, fontSize = 12.sp)
                }
            }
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
                            if (msg.isDeletedForEveryone) {
                                Text(
                                    text = "This message was deleted",
                                    color = if (isMine) Color.Black else TetherTextPrimary,
                                    fontSize = 15.sp,
                                    fontStyle = FontStyle.Italic
                                )
                            } else if (msg.audioUrl.isNotBlank()) {
                                VoiceMessageBubble(audioUrl = msg.audioUrl, durationMs = msg.audioDuration, isMine = isMine)
                            } else if (msg.imageUrl.isNotBlank()) {
                                Column {
                                    coil.compose.AsyncImage(
                                        model = vm.base64ToByteArray(msg.imageUrl),
                                        contentDescription = "Shared Photo",
                                        modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp)),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                    if (msg.isEdited) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(text = "edited", color = if (isMine) Color.DarkGray else TetherTextSecondary, fontSize = 10.sp)
                                    }
                                }
                            } else if (msg.documentUrl.isNotBlank()) {
                                Row(
                                    modifier = Modifier.width(220.dp).clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(msg.documentUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    }.padding(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = if (isMine) Color.Black else TetherTeal, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(msg.documentName.ifBlank { "Document" }, color = if (isMine) Color.Black else TetherTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text("Tap to open file", color = if (isMine) Color.DarkGray else TetherTextSecondary, fontSize = 11.sp)
                                    }
                                }
                            } else if (msg.locationText.isNotBlank()) {
                                Row(
                                    modifier = Modifier.width(220.dp).clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(msg.locationText)}"))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    }.padding(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Place, contentDescription = null, tint = if (isMine) Color.Black else TetherTeal, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Live Location", color = if (isMine) Color.Black else TetherTextPrimary, fontWeight = FontWeight.Bold)
                                        Text(msg.locationText, color = if (isMine) Color.DarkGray else TetherTextSecondary, fontSize = 11.sp, maxLines = 2)
                                    }
                                }
                            } else if (msg.isWhisper) {
                                var isRevealed by remember { mutableStateOf(false) }
                                Box(
                                    modifier = Modifier
                                        .pointerInput(msg.id) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val isPressed = event.changes.any { it.pressed }
                                                    if (isPressed && !isMine) {
                                                        isRevealed = true
                                                    } else if (!isPressed && isRevealed && !isMine) {
                                                        vm.deleteMessageForEveryone(chatId, msg.id)
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.blur(if (isMine || isRevealed) 0.dp else 16.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.VisibilityOff,
                                                contentDescription = null,
                                                tint = if (isMine) Color.Black else TetherTeal,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = msg.text,
                                                color = if (isMine) Color.Black else TetherTextPrimary,
                                                fontSize = 15.sp
                                            )
                                        }
                                    }
                                    if (!isMine && !isRevealed) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            "👻 Hold to reveal & self-destruct",
                                            color = if (isMine) Color.DarkGray else TetherTeal,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                Column {
                                    Text(
                                        text = msg.text,
                                        color = if (isMine) Color.Black else TetherTextPrimary,
                                        fontSize = 15.sp
                                    )
                                    if (msg.isEdited) {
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TetherSurface)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showAttachmentMenu = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = TetherTeal)
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { isWhisperMode = !isWhisperMode },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        if (isWhisperMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Whisper Mode",
                        tint = if (isWhisperMode) TetherTeal else TetherTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                OutlinedTextField(
                    value = if (isRecording) "Recording voice note..." else inputText,
                    onValueChange = { if (!isRecording) inputText = it },
                    placeholder = { Text(if (isWhisperMode) "Type a whisper..." else "Type a message...") },
                    enabled = !isRecording,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (isRecording) {
                            stopRecording()
                        } else {
                            val permissionCheck = ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.RECORD_AUDIO
                            )
                            if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
                                startRecording()
                            } else {
                                permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isRecording) TetherDanger else TetherSurface)
                ) {
                    Icon(
                        if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Record Voice Note",
                        tint = if (isRecording) Color.White else TetherTeal
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (!isRecording && inputText.isNotBlank()) {
                            vm.sendMessage(chatId, inputText, isWhisperMode)
                            inputText = ""
                            isWhisperMode = false
                        }
                    },
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(if (isWhisperMode) Color.Magenta else TetherTeal)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.Black)
                }
            }
        }
    }
}

@Composable
fun VoiceMessageBubble(audioUrl: String, durationMs: Long, isMine: Boolean) {
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(audioUrl) {
        onDispose {
            mediaPlayer?.release()
        }
    }

    Row(
        modifier = Modifier.width(200.dp).padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (isPlaying) {
                    mediaPlayer?.pause()
                    isPlaying = false
                } else {
                    if (mediaPlayer == null) {
                        mediaPlayer = MediaPlayer().apply {
                            setDataSource(audioUrl)
                            prepareAsync()
                            setOnPreparedListener { start(); isPlaying = true }
                            setOnCompletionListener { isPlaying = false }
                        }
                    } else {
                        mediaPlayer?.start()
                        isPlaying = true
                    }
                }
            },
            modifier = Modifier.size(38.dp).clip(CircleShape).background(if (isMine) Color.Black else TetherTeal)
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play/Pause",
                tint = if (isMine) TetherTeal else Color.Black
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val heights = listOf(8, 14, 20, 12, 22, 16, 10, 18, 24, 14, 8)
                heights.forEach { h ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isMine) Color.Black.copy(alpha = 0.7f) else TetherTeal.copy(alpha = 0.8f))
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            val seconds = (durationMs / 1000).toInt()
            Text(
                text = String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60),
                color = if (isMine) Color.DarkGray else TetherTextSecondary,
                fontSize = 11.sp
            )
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
                            Text("Message", color = Color.Black, fontWeight = FontWeight.Bold)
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
                Text("Invite by Field", color = TetherTeal)
            }
        }
    }
}
