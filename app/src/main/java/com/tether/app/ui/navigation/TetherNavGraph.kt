package com.tether.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tether.app.ui.screens.*
import com.tether.app.viewmodel.TetherViewModel

@Composable
fun TetherNavGraph() {
    val navController = rememberNavController()
    val vm: TetherViewModel = viewModel()
    val startDest = if (vm.isLoggedIn) "home" else "welcome"

    NavHost(navController = navController, startDestination = startDest) {
        composable("welcome") {
            WelcomeScreen(onGetStarted = { navController.navigate("auth") })
        }
        composable("auth") {
            EmailAuthScreen(
                vm = vm,
                onNewUser = {
                    navController.navigate("profile") { popUpTo("welcome") { inclusive = true } }
                },
                onExistingUser = {
                    navController.navigate("home") { popUpTo("welcome") { inclusive = true } }
                }
            )
        }
        composable("profile") {
            ProfileSetupScreen(vm = vm, onProfileDone = {
                navController.navigate("home") { popUpTo("profile") { inclusive = true } }
            })
        }
        composable("home") {
            ChatsHomeScreen(
                vm = vm,
                onOpenChat = { chatId, name ->
                    navController.navigate("chat/$chatId/${Uri.encode(name)}")
                },
                onNewChat = { navController.navigate("new_chat") },
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable("new_chat") {
            NewConversationScreen(
                vm = vm,
                onBack = { navController.popBackStack() },
                onChatReady = { chatId, name ->
                    navController.navigate("chat/$chatId/${Uri.encode(name)}") {
                        popUpTo("new_chat") { inclusive = true }
                    }
                }
            )
        }
        composable("chat/{chatId}/{name}") { backStack ->
            val chatId = backStack.arguments?.getString("chatId") ?: ""
            val name = Uri.decode(backStack.arguments?.getString("name") ?: "Chat")
            ChatConversationScreen(
                vm = vm,
                chatId = chatId,
                peerName = name,
                onBack = { navController.popBackStack() },
                onStartCall = { peer -> navController.navigate("call/${Uri.encode(peer)}") },
                onOpenLudo = { navController.navigate("ludo/$chatId/${Uri.encode(name)}") }
            )
        }
        composable("ludo/{chatId}/{name}") { backStack ->
            val chatId = backStack.arguments?.getString("chatId") ?: ""
            val name = Uri.decode(backStack.arguments?.getString("name") ?: "Game")
            LudoGameScreen(
                vm = vm,
                chatId = chatId,
                peerName = name,
                onBack = { navController.popBackStack() }
            )
        }
        composable("call/{name}") { backStack ->
            val name = Uri.decode(backStack.arguments?.getString("name") ?: "Caller")
            CallScreen(peerName = name, onEndCall = { navController.popBackStack() })
        }
        composable("settings") {
            SettingsScreen(
                vm = vm,
                onBack = { navController.popBackStack() },
                onEditProfile = { navController.navigate("edit_profile") },
                onSignedOut = {
                    navController.navigate("welcome") { popUpTo(0) { inclusive = true } }
                }
            )
        }
        composable("edit_profile") {
            EditProfileScreen(
                vm = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
