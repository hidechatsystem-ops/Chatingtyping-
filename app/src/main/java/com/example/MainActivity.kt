package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.ChatingTypingWordmark
import com.example.ui.components.NeonCosmicBackground
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.ChatingTypingRepository
import com.example.data.firebase.configureAppCheck
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AudioCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.FutureFeaturesScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StarredMessagesScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.ChatingTypingTheme
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import com.example.webrtc.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val context = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(Unit) {
                NotificationHelper.ensureChannels(context)
            }
            ChatingTypingRootApp()
        }
    }
}

@Composable
fun ChatingTypingRootApp() {
    val auth = remember { Firebase.auth }
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        ChatingTypingTheme {
            SplashScreen(onFinished = { showSplash = false })
        }
    } else if (currentUser == null) {
        ChatingTypingTheme {
            AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
        }
    } else {
        val user = currentUser!!
        key(user.uid) {
            AuthenticatedChatingTypingApp(
                firebaseUser = user,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedChatingTypingApp(
    firebaseUser: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val currentUserId = firebaseUser.uid
    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = ChatingTypingRepository(db),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val activePalette = remember(profile?.chatTheme) {
        ChatThemePalette.fromKey(profile?.chatTheme)
    }
    val isDarkMode = profile?.darkMode ?: true
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    ChatingTypingTheme(palette = activePalette, isDark = isDarkMode) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { _ ->
            AnimatedContent(
                targetState = currentRoute,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "route_transition",
                modifier = Modifier.fillMaxSize()
            ) { route ->
                when (route) {
                    is AppRoute.Home -> HomeHubScreen(viewModel = viewModel, onSignedOut = onSignedOut)
                    is AppRoute.Chat -> ChatScreen(conversationId = route.conversationId, viewModel = viewModel)
                    is AppRoute.AiChat -> AiChatScreen(viewModel = viewModel)
                    is AppRoute.AudioCall -> AudioCallScreen(
                        peerName = route.peerName,
                        isGroup = route.isGroup,
                        viewModel = viewModel
                    )
                    is AppRoute.VideoCall -> VideoCallScreen(
                        peerName = route.peerName,
                        isGroup = route.isGroup,
                        viewModel = viewModel
                    )
                    is AppRoute.FutureFeatures -> {
                        BackHandler { viewModel.navigateBack() }
                        NeonCosmicBackground(showHearts = true) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { viewModel.navigateBack() }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = Color.White
                                        )
                                    }
                                    ChatingTypingLogo(size = 34.dp)
                                    Spacer(Modifier.width(8.dp))
                                    ChatingTypingWordmark(fontSize = 18.sp)
                                }
                                FutureFeaturesScreen(
                                    viewModel = viewModel,
                                    onOpenCreateGroup = {
                                        viewModel.selectHomeTab(2)
                                        viewModel.navigateBack()
                                    },
                                    onOpenAddStory = {
                                        viewModel.selectHomeTab(0)
                                        viewModel.navigateBack()
                                    }
                                )
                            }
                        }
                    }
                    is AppRoute.Profile -> ProfileScreen(
                        viewModel = viewModel,
                        onSignedOut = onSignedOut
                    )
                    is AppRoute.StarredMessages -> StarredMessagesScreen(viewModel = viewModel)
                }
            }
        }
    }
}
