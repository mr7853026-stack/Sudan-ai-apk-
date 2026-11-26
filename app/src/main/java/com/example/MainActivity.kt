package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.i18n.LocalSudanStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.example.ui.account.AdminDashboardScreen
import com.example.ui.account.ProfileScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.components.SudanLogoAvatar
import com.example.ui.studios.ImageStudioScreen
import com.example.ui.studios.StudiosHubScreen
import com.example.ui.theme.SudanAiTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.CreativeStudiosViewModel
import com.example.ui.viewmodel.ImageStudioViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.VoiceAssistantViewModel
import com.example.ui.voice.VoiceAssistantScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SudanAiRoot()
        }
    }
}

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun SudanAiRoot() {
    val context = LocalContext.current
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var unauthLanguage by rememberSaveable { mutableStateOf(AppLanguage.AR) }

    val credentialManager = remember { CredentialManager.create(context) }
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = this
        )
    }

    val user = currentUser
    if (user == null) {
        val strings = stringsFor(unauthLanguage)
        val layoutDirection = if (unauthLanguage == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(
            LocalLayoutDirection provides layoutDirection,
            LocalSudanStrings provides strings
        ) {
            SudanAiTheme(darkTheme = true) {
                AuthScreen(
                    currentLanguage = unauthLanguage,
                    onLanguageChange = { unauthLanguage = it },
                    onAuthSuccess = {}
                )
            }
        }
    } else {
        key(user.uid) {
            AuthenticatedSudanAiApp(
                currentUserId = user.uid,
                firebaseUser = user
            )
        }
    }
}

@Composable
private fun AuthenticatedSudanAiApp(
    currentUserId: String,
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val firestoreDb = remember(appContext) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val firestoreRepo = remember(firestoreDb) { FirestoreRepository(firestoreDb) }
    val aiRepo = remember { AiRepository() }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_$currentUserId",
        factory = MainViewModel.provideFactory(firestoreRepo, currentUserId, firebaseUser)
    )
    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$currentUserId",
        factory = ChatViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )
    val imageViewModel: ImageStudioViewModel = viewModel(
        key = "image_$currentUserId",
        factory = ImageStudioViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )
    val studiosViewModel: CreativeStudiosViewModel = viewModel(
        key = "studios_$currentUserId",
        factory = CreativeStudiosViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )
    val voiceViewModel: VoiceAssistantViewModel = viewModel(
        key = "voice_$currentUserId",
        factory = VoiceAssistantViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )

    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val integrations by mainViewModel.integrationsState.collectAsStateWithLifecycle()

    val userProfile = (profileState as? UiState.Success)?.data
    val language = AppLanguage.fromCode(userProfile?.language)
    val themeMode = AppThemeMode.fromValue(userProfile?.themeMode)
    val strings = stringsFor(language)
    val layoutDirection = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAdminDashboard by rememberSaveable { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalSudanStrings provides strings
    ) {
        SudanAiTheme(darkTheme = themeMode == AppThemeMode.DARK) {
            if (userProfile?.isSuspended() == true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.accountSuspendedMessage,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                return@SudanAiTheme
            }

            if (showAdminDashboard && userProfile?.isAdminUser() == true) {
                val adminViewModel: AdminViewModel = viewModel(
                    key = "admin_$currentUserId",
                    factory = AdminViewModel.provideFactory(firestoreRepo)
                )
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    AdminDashboardScreen(
                        adminViewModel = adminViewModel,
                        currentLanguage = language,
                        onBack = { showAdminDashboard = false },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                return@SudanAiTheme
            }

            val tabs = listOf(
                NavTabItem(strings.navChat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
                NavTabItem(strings.navImage, Icons.Rounded.Image, Icons.Outlined.Image),
                NavTabItem(strings.navStudios, Icons.Rounded.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic),
                NavTabItem(strings.navVoice, Icons.Rounded.Mic, Icons.Outlined.MicNone),
                NavTabItem(strings.navAccount, Icons.Rounded.Person, Icons.Outlined.PersonOutline)
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 640.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                tabs.forEachIndexed { index, item ->
                                    NavigationBarItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == index) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    SudanLogoAvatar(
                                        size = 40.dp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                tabs.forEachIndexed { index, item ->
                                    NavigationRailItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == index) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> ChatScreen(
                                    viewModel = chatViewModel,
                                    userProfile = userProfile
                                )
                                1 -> ImageStudioScreen(
                                    viewModel = imageViewModel,
                                    userProfile = userProfile,
                                    currentLanguage = language
                                )
                                2 -> StudiosHubScreen(
                                    viewModel = studiosViewModel,
                                    integrations = integrations,
                                    currentLanguage = language
                                )
                                3 -> VoiceAssistantScreen(
                                    viewModel = voiceViewModel
                                )
                                4 -> ProfileScreen(
                                    userProfile = userProfile,
                                    currentLanguage = language,
                                    currentThemeMode = themeMode,
                                    onLanguageChange = { mainViewModel.setLanguage(it) },
                                    onThemeChange = { mainViewModel.setThemeMode(it) },
                                    onOpenAdmin = { showAdminDashboard = true }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
