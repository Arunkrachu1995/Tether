package com.tether.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tether.app.ui.theme.*
import com.tether.app.viewmodel.TetherViewModel

// SCREEN 1: WELCOME & ONBOARDING
@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TetherBg)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(TetherSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ChatBubble,
                    contentDescription = "Tether Logo",
                    tint = TetherTeal,
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text("TETHER", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TetherTextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Simple. Secure.\nChat with just an email.",
                color = TetherTextSecondary,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = onGetStarted,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
            ) {
                Text("Get Started", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("No phone number required", color = TetherTextSecondary, fontSize = 12.sp)
        }
    }
}

// SCREEN 2: EMAIL AUTH & VERIFICATION
@Composable
fun EmailAuthScreen(
    vm: TetherViewModel,
    onNewUser: () -> Unit,
    onExistingUser: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(true) }
    val status by vm.statusMessage.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TetherBg)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isSignUp) "Enter your email" else "Welcome back",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = TetherTextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isSignUp) "We'll send a verification link to your email." else "Sign in with your Tether email.",
            color = TetherTextSecondary,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(28.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; vm.clearStatus() },
            label = { Text("Email address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; vm.clearStatus() },
            label = { Text("Password (min 6 chars)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        status?.let {
            Spacer(modifier = Modifier.height(12.dp))
            Text(it, color = TetherDanger, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = {
                vm.authenticate(email, password, isSignUp) { createdNew ->
                    if (createdNew) onNewUser() else onExistingUser()
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
        ) {
            Text(
                text = if (isSignUp) "Verify & Continue" else "Sign In",
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(
            onClick = { isSignUp = !isSignUp; vm.clearStatus() },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = if (isSignUp) "Already have an account? Sign In" else "New to Tether? Create Account",
                color = TetherTeal
            )
        }
    }
}

// SCREEN 3: PROFILE SETUP
@Composable
fun ProfileSetupScreen(vm: TetherViewModel, onProfileDone: () -> Unit) {
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("Hey there! Tethering from my email.") }
    var selectedImageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        selectedImageUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TetherBg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text("Create Your Profile", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TetherTextPrimary)
        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(TetherSurface)
                .clickable { launcher.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            if (selectedImageUri != null) {
                coil.compose.AsyncImage(
                    model = selectedImageUri,
                    contentDescription = "Profile Picture",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            } else {
                Icon(Icons.Default.Person, contentDescription = null, tint = TetherTeal, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tap to add photo", color = TetherTeal, fontSize = 12.sp)

        Spacer(modifier = Modifier.height(20.dp))
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username (@handle)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Bio / Status") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = {
                val base64 = selectedImageUri?.let { vm.uriToBase64(context, it) } ?: ""
                vm.saveProfile(fullName, username, bio, base64, onProfileDone)
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TetherTeal)
        ) {
            Text("Continue to Chats", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}
