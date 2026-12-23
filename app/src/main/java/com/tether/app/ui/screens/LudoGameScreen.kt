package com.tether.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LudoGameScreen(
    vm: TetherViewModel,
    chatId: String,
    peerName: String,
    onBack: () -> Unit
) {
    LaunchedEffect(chatId) {
        vm.observeLudoGame(chatId)
        vm.observeChat(chatId)
    }

    val ludoState by vm.ludoState.collectAsState()
    val currentChat by vm.currentChat.collectAsState()
    val myUid = vm.currentUid ?: ""
    val isMyTurn = ludoState?.turnUid == myUid
    val myTokens = ludoState?.tokenPositions?.get(myUid) ?: listOf(-1, -1)

    Scaffold(
        containerColor = TetherBg,
        topBar = {
            TopAppBar(
                title = { Text("Quick Ludo vs $peerName", color = TetherTextPrimary, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TetherTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TetherSurface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (ludoState == null) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Casino, contentDescription = null, tint = TetherTeal, modifier = Modifier.size(80.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Quick Ludo (2-Token Sprint)", color = TetherTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("A fast 1-on-1 sprint to the finish!", color = TetherTextSecondary, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = {
                            val parts = chatId.split("_")
                            val peerUid = parts.firstOrNull { it != myUid }
                                ?: currentChat?.participants?.firstOrNull { it != myUid }
                                ?: ""
                            if (peerUid.isNotBlank()) {
                                vm.startLudoGame(chatId, peerUid)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TetherTeal),
                        modifier = Modifier.height(52.dp).fillMaxWidth()
                    ) {
                        Text("Start New Game", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            } else {
                val state = ludoState!!
                val isWinner = state.winnerUid != null
                val winnerName = if (state.winnerUid == myUid) "You" else peerName

                Card(
                    colors = CardDefaults.cardColors(containerColor = TetherSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isWinner) "🏆 $winnerName won the game!" else if (isMyTurn) "👉 Your Turn!" else "⏳ Waiting for $peerName...",
                            color = if (isWinner) TetherTeal else TetherTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(state.lastActionText, color = TetherTextSecondary, fontSize = 13.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(300.dp)
                        .clip(CircleShape)
                        .background(TetherSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("28-Tile Sprint Loop", color = TetherTextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("🎲 Roll: ${if (state.diceRoll > 0) state.diceRoll.toString() else "-"}", color = TetherTeal, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            myTokens.forEachIndexed { idx, pos ->
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isMyTurn && state.hasRolled) TetherTeal else TetherBubbleIncoming)
                                        .clickable(enabled = isMyTurn && state.hasRolled && !isWinner) {
                                            vm.moveLudoToken(chatId, idx)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("T${idx + 1}\n$pos", color = if (isMyTurn && state.hasRolled) Color.Black else TetherTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (!isWinner) {
                        Button(
                            onClick = { vm.rollLudoDice(chatId) },
                            enabled = isMyTurn && !state.hasRolled,
                            colors = ButtonDefaults.buttonColors(containerColor = TetherTeal),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Roll Dice", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Tap your token T1 or T2 above after rolling to move!", color = TetherTextSecondary, fontSize = 12.sp)
                    } else {
                        Button(
                            onClick = {
                                val peerUid = if (state.player1Uid == myUid) state.player2Uid else state.player1Uid
                                vm.startLudoGame(chatId, peerUid)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TetherTeal),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Play Again", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
