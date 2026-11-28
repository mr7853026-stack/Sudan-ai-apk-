package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.core.ads.AdMobBannerBar
import com.example.core.ads.AdMobManager
import com.example.core.ads.RewardedAdController
import com.example.core.ads.findActivity
import com.example.core.config.ApiKeyStore
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.i18n.LocalSudanStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.UiState
import com.example.core.notifications.SudanNotificationHelper
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.example.ui.account.AdminDashboardScreen
import com.example.ui.account.ProfileScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.components.SudanLogoAvatar
import com.example.ui.components.SudanSplashScreen
import com.example.ui.components.VipUpgradeDialog
import com.example.ui.notifications.NotificationCenterScreen
import com.example.ui.studios.ImageStudioScreen
import com.example.ui.studios.StudiosHubScreen
import com.example.ui.theme.BrandMatteBlack
import com.example.ui.theme.SudanAiTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.CreativeStudiosViewModel
import com.example.ui.viewmodel.ImageStudioViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.VoiceAssistantViewModel
import com.example.ui.voice.VoiceAssistantScreen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val launchNotificationRouteState = mutableStateOf<Pair<Boolean, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)
        AdMobManager.initialize(this)
        SudanNotificationHelper.ensureNotificationChannels(this)
        handleLaunchIntent(intent)

        enableEdgeToEdge()
        setContent {
            val pendingRoute by launchNotificationRouteState
            SudanAiRoot(
                pendingNotificationRoute = pendingRoute,
                onConsumeNotificationRoute = { launchNotificationRouteState.value = null },
                showSplashInitially = true
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val hasRoute = intent.hasExtra(SudanNotificationHelper.EXTRA_OPEN_NOTIFICATIONS) ||
            intent.hasExtra(SudanNotificationHelper.EXTRA_TARGET_TAB)
        if (hasRoute) {
            val openNotifs = intent.getBooleanExtra(SudanNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)
            val targetTab = intent.getIntExtra(SudanNotificationHelper.EXTRA_TARGET_TAB, 0)
            launchNotificationRouteState.value = openNotifs to targetTab
        }
    }
}

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun SudanAiRoot(
    pendingNotificationRoute: Pair<Boolean, Int>? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    showSplashInitially: Boolean = false
) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var unauthLanguage by rememberSaveable { mutableStateOf(AppLanguage.AR) }
    var showingSplash by rememberSaveable { mutableStateOf(showSplashInitially) }

    LaunchedEffect(showSplashInitially) {
        if (showSplashInitially) {
            delay(1300L)
            showingSplash = false
        }
    }

    val credentialManager = remember { CredentialManager.create(context) }
    LaunchedEffect(Unit) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = this
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    firebaseUser = user,
                    pendingNotificationRoute = pendingNotificationRoute,
                    onConsumeNotificationRoute = onConsumeNotificationRoute
                )
            }
        }

        AnimatedVisibility(
            visible = showingSplash,
            exit = fadeOut()
        ) {
            val splashStrings = stringsFor(unauthLanguage)
            val splashDirection = if (unauthLanguage == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalLayoutDirection provides splashDirection,
                LocalSudanStrings provides splashStrings
            ) {
                SudanAiTheme(darkTheme = true) {
                    SudanSplashScreen(
                        onSkip = { showingSplash = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSudanAiApp(
    currentUserId: String,
    firebaseUser: FirebaseUser,
    pendingNotificationRoute: Pair<Boolean, Int>?,
    onConsumeNotificationRoute: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val firestoreDb = remember(appContext) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val firestoreRepo = remember(firestoreDb) { FirestoreRepository(firestoreDb) }
    val apiKeyStore = remember(appContext) { ApiKeyStore(appContext) }
    val aiRepo = remember(apiKeyStore) { AiRepository(apiKeyStore) }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_$currentUserId",
        factory = MainViewModel.provideFactory(appContext, firestoreRepo, currentUserId, firebaseUser)
    )
    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$currentUserId",
        factory = ChatViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )
    val imageViewModel: ImageStudioViewModel = viewModel(
        key = "image_$currentUserId",
        factory = ImageStudioViewModel.provideFactory(
            aiRepo = aiRepo,
            firestoreRepo = firestoreRepo,
            currentUserId = currentUserId,
            onImageGenerated = { prompt -> mainViewModel.notifyAiAssistantImageReady(prompt) }
        )
    )
    val studiosViewModel: CreativeStudiosViewModel = viewModel(
        key = "studios_$currentUserId",
        factory = CreativeStudiosViewModel.provideFactory(
            aiRepo = aiRepo,
            firestoreRepo = firestoreRepo,
            currentUserId = currentUserId,
            cacheDir = appContext.cacheDir
        )
    )
    val voiceViewModel: VoiceAssistantViewModel = viewModel(
        key = "voice_$currentUserId",
        factory = VoiceAssistantViewModel.provideFactory(aiRepo, firestoreRepo, currentUserId)
    )

    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val integrations by mainViewModel.integrationsState.collectAsStateWithLifecycle()
    val notifications by mainViewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifCount by mainViewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notificationPrefs by mainViewModel.notificationPrefs.collectAsStateWithLifecycle()
    val customGeminiApiKey by apiKeyStore.customGeminiApiKey.collectAsStateWithLifecycle()
    val huggingFaceToken by apiKeyStore.huggingFaceToken.collectAsStateWithLifecycle()

    val userProfile = (profileState as? UiState.Success)?.data
    val isVip = userProfile?.isVip() == true
    val language = AppLanguage.fromCode(userProfile?.language)
    val themeMode = AppThemeMode.fromValue(userProfile?.themeMode)
    val strings = stringsFor(language)
    val layoutDirection = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    val rewardedAdController = remember(appContext) { RewardedAdController(appContext) }
    val isRewardedAdLoading by rewardedAdController.isLoading.collectAsStateWithLifecycle()
    val showVipFromChat by chatViewModel.showVipUpgradeDialog.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAdminDashboard by rememberSaveable { mutableStateOf(false) }
    var showNotificationCenter by rememberSaveable { mutableStateOf(false) }
    var showVipDialogManual by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isVip) {
        if (!isVip) {
            rewardedAdController.preload()
        }
    }

    LaunchedEffect(pendingNotificationRoute) {
        val route = pendingNotificationRoute ?: return@LaunchedEffect
        if (route.first) {
            showNotificationCenter = true
        } else {
            showNotificationCenter = false
            selectedTab = route.second.coerceIn(0, 4)
        }
        onConsumeNotificationRoute()
    }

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

            if (showNotificationCenter) {
                Scaffold(
                    containerColor = BrandMatteBlack,
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    NotificationCenterScreen(
                        notifications = notifications,
                        preferences = notificationPrefs,
                        userProfile = userProfile,
                        onBack = { showNotificationCenter = false },
                        onMarkRead = { mainViewModel.markNotificationRead(it) },
                        onMarkAllRead = { mainViewModel.markAllNotificationsRead() },
                        onDeleteNotification = { mainViewModel.deleteNotification(it) },
                        onNavigateToTab = { tab ->
                            showNotificationCenter = false
                            selectedTab = tab.coerceIn(0, 4)
                        },
                        onToggleCategory = { cat, enabled ->
                            mainViewModel.setNotificationCategoryEnabled(cat, enabled)
                        },
                        onToggleBatterySchedule = { enabled ->
                            mainViewModel.setBatteryScheduleEnabled(enabled)
                        },
                        onTriggerSampleNotification = { cat ->
                            mainViewModel.triggerSampleNotification(cat)
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AdMobBannerBar(isVip = isVip)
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

                        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (selectedTab) {
                                    0 -> ChatScreen(
                                        viewModel = chatViewModel,
                                        userProfile = userProfile,
                                        unreadNotificationCount = unreadNotifCount,
                                        onOpenNotifications = { showNotificationCenter = true },
                                        onOpenVipDialog = { showVipDialogManual = true }
                                    )
                                    1 -> ImageStudioScreen(
                                        viewModel = imageViewModel,
                                        userProfile = userProfile,
                                        currentLanguage = language,
                                        unreadNotificationCount = unreadNotifCount,
                                        onOpenNotifications = { showNotificationCenter = true }
                                    )
                                    2 -> StudiosHubScreen(
                                        viewModel = studiosViewModel,
                                        integrations = integrations,
                                        currentLanguage = language,
                                        hasHuggingFaceToken = huggingFaceToken.isNotBlank(),
                                        unreadNotificationCount = unreadNotifCount,
                                        onOpenNotifications = { showNotificationCenter = true }
                                    )
                                    3 -> VoiceAssistantScreen(
                                        viewModel = voiceViewModel
                                    )
                                    4 -> ProfileScreen(
                                        userProfile = userProfile,
                                        firebaseUserEmail = firebaseUser.email.orEmpty(),
                                        firebaseUserName = firebaseUser.displayName.orEmpty(),
                                        currentLanguage = language,
                                        currentThemeMode = themeMode,
                                        unreadNotificationCount = unreadNotifCount,
                                        customGeminiApiKey = customGeminiApiKey,
                                        onSaveGeminiApiKey = { apiKeyStore.saveGeminiApiKey(it) },
                                        onClearGeminiApiKey = { apiKeyStore.clearGeminiApiKey() },
                                        huggingFaceToken = huggingFaceToken,
                                        onSaveHuggingFaceToken = { apiKeyStore.saveHuggingFaceToken(it) },
                                        onClearHuggingFaceToken = { apiKeyStore.clearHuggingFaceToken() },
                                        onLanguageChange = { mainViewModel.setLanguage(it) },
                                        onThemeChange = { mainViewModel.setThemeMode(it) },
                                        onOpenNotifications = { showNotificationCenter = true },
                                        onOpenVipUpgrade = { showVipDialogManual = true },
                                        onOpenAdmin = { showAdminDashboard = true }
                                    )
                                }
                            }
                            if (useNavigationRail) {
                                AdMobBannerBar(isVip = isVip)
                            }
                        }
                    }
                }
            }

            if ((showVipFromChat || showVipDialogManual) && !isVip) {
                val isOutOfMsgs = userProfile != null &&
                    userProfile.dailyChatCount >= userProfile.effectiveDailyChatLimit()
                VipUpgradeDialog(
                    isOutOfMessages = isOutOfMsgs || showVipFromChat,
                    isRewardedAdLoading = isRewardedAdLoading,
                    onDismiss = {
                        chatViewModel.dismissVipUpgradeDialog()
                        showVipDialogManual = false
                    },
                    onActivateCode = { code, onSuccess, onError ->
                        mainViewModel.redeemVipCode(
                            rawCode = code,
                            onSuccess = {
                                chatViewModel.clearError()
                                chatViewModel.dismissVipUpgradeDialog()
                                showVipDialogManual = false
                                onSuccess()
                            },
                            onError = onError
                        )
                    },
                    onWatchRewardedAd = {
                        rewardedAdController.showRewardedAd(
                            activity = context.findActivity(),
                            onRewardEarned = {
                                mainViewModel.grantRewardedBonusMessages(
                                    onSuccess = {
                                        chatViewModel.clearError()
                                        chatViewModel.dismissVipUpgradeDialog()
                                        showVipDialogManual = false
                                        Toast.makeText(
                                            context,
                                            strings.rewardedAdEarnedToast,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            },
                            onError = {
                                Toast.makeText(
                                    context,
                                    strings.rewardedAdUnavailable,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
                )
            }
        }
    }
}
