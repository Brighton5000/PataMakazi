package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ChatRepository
import com.example.data.PataMakaziNotificationHelper
import com.example.data.PataMakaziRepository
import com.example.localization.AppLanguage
import com.example.ui.navigation.PataMakaziApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PataMakaziTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.PataMakaziViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch(Dispatchers.IO) {
            PataMakaziNotificationHelper.ensureChannels(applicationContext)
        }
        setContent {
            var isReady by remember { mutableStateOf(false) }
            var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
            var authLanguage by remember { mutableStateOf(AppLanguage.SW) }

            // Let Frame 0 commit immediately before initializing Firebase Auth/Firestore IPC
            LaunchedEffect(Unit) {
                withFrameNanos { }
                currentUser = Firebase.auth.currentUser
                isReady = true
            }

            DisposableEffect(isReady) {
                if (!isReady) return@DisposableEffect onDispose { }
                val auth = Firebase.auth
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            if (!isReady) {
                PataMakaziTheme(themeMode = ThemeMode.SYSTEM) {
                    LaunchSplashFrame()
                }
            } else {
                val user = currentUser
                if (user == null) {
                    PataMakaziTheme(themeMode = ThemeMode.SYSTEM) {
                        AuthScreen(
                            language = authLanguage,
                            onLanguageChange = { authLanguage = it },
                            onAuthSuccess = {
    val user = Firebase.auth.currentUser
    android.util.Log.d("PataMakaziAuth", "LOGIN SUCCESS: ${user?.email}, UID: ${user?.uid}")
    currentUser = user
}
                        )
                    }
                } else {
                    key(user.uid) {
                        val vm: PataMakaziViewModel = viewModel(
                            key = user.uid,
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    val databaseId = app.getString(R.string.firestore_database_id)
                                    val db = FirebaseFirestore.getInstance(databaseId)
                                    PataMakaziViewModel(
                                        repository = PataMakaziRepository(db),
                                        chatRepository = ChatRepository(db),
                                        currentUser = user
                                    )
                                }
                            }
                        )
                        val themeMode by vm.themeMode.collectAsStateWithLifecycle()
                        PataMakaziTheme(themeMode = themeMode) {
                            PataMakaziApp(
                                viewModel = vm,
                                onSignedOut = { currentUser = null }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchSplashFrame() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(72.dp),
                shape = RoundedCornerShape(20.dp),
                color = EmeraldPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.HomeWork,
                        contentDescription = "PataMakazi",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Text(
                text = "PataMakazi",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

