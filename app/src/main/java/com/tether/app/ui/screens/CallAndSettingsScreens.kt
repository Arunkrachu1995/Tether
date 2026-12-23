package com.tether.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tether.app.ui.theme.*
import com.tether.app.viewmodel.TetherViewModel
import kotlinx.coroutines.delay

// SCREEN 7: AUDIO & VIDEO CALL
@Composable
fun CallScreen(peerName: String, onEndCall: () -> Unit) {
    var seconds by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isVideoOff by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            seconds++
        }
    }

    val timerText = String.format("%02d:%02d", seconds / 60, seconds % 60)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TetherBg)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 48.dp)) {
            Text("End-to-end encrypted", color = TetherTeal, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier.size(110.dp).clip(CircleShape).background(TetherSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(peerName.take(1).uppercase(), color = TetherTeal, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(peerName, color = TetherTextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(timerText, color = TetherTextSecondary, fontSize = 16.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier.size(58.dp).clip(CircleShape)
                    .background(if (isMuted) Color.White else TetherSurface)
            ) {
                Icon(
                    if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Mute",
                    tint = if (isMuted) Color.Black else Color.White
                )
            }
            IconButton(
                onClick = { isVideoOff = !isVideoOff },
                modifier = Modifier.size(58.dp).clip(CircleShape)
                    .background(if (isVideoOff) Color.White else TetherSurface)
            ) {
                Icon(
                    if (isVideoOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                    contentDescription = "Video",
                    tint = if (isVideoOff) Color.Black else Color.White
                )
            }
            IconButton(
                onClick = onEndCall,
                modifier = Modifier.size(58.dp).clip(CircleShape).background(TetherDanger)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
            }
        }
    }
}

// SCREEN 8: SETTINGS & ACCOUNT
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: TetherViewModel,
    onBack: () -> Unit,
    onSignedOut: () -> Unit
) {
    val profile by vm.currentUser.collectAsState()

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = { Text("Settings", color = TetherTextPrimary) },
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
            Card(
                colors = CardDefaults.cardColors(containerColor = TetherSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(54.dp).clip(CircleShape).background(TetherBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            coil.compose.AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "Profile Picture",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Text(
                                (profile?.fullName ?: "T").take(1).uppercase(),
                                color = TetherTeal,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(profile?.fullName ?: "Tether User", color = TetherTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(profile?.email ?: "", color = TetherTextSecondary, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            listOf(
                "Account & Privacy",
                "Email Settings (Verified)",
                "Chat Backup & Storage",
                "Notifications",
                "Help & Support"
            ).forEach { title ->
                ListItem(
                    headlineContent = { Text(title, color = TetherTextPrimary) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
                HorizontalDivider(color = TetherSurface)
            }

            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { vm.signOut(onSignedOut) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TetherDanger)
            ) {
                Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
