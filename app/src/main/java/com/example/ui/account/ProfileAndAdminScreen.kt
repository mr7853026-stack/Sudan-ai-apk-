package com.example.ui.account

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.core.config.ApiKeyStore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.firebase.signOut
import com.example.core.i18n.LocalSudanStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.NotificationCategory
import com.example.core.model.ServiceIntegration
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.ui.components.DeveloperCreditBadge
import com.example.ui.components.GlowingEmeraldBadge
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.SudanLogoAvatar
import com.example.ui.theme.BrandEmeraldGlow
import com.example.ui.theme.BrandEmeraldGreen
import com.example.ui.theme.BrandMatteBlack
import com.example.ui.theme.SudanGold
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    firebaseUserEmail: String = "",
    firebaseUserName: String = "",
    currentLanguage: AppLanguage,
    currentThemeMode: AppThemeMode,
    unreadNotificationCount: Int = 0,
    customGeminiApiKey: String = "",
    onSaveGeminiApiKey: (String) -> Unit = {},
    onClearGeminiApiKey: () -> Unit = {},
    huggingFaceToken: String = "",
    onSaveHuggingFaceToken: (String) -> Unit = {},
    onClearHuggingFaceToken: () -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenVipUpgrade: () -> Unit = {},
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val strings = LocalSudanStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(strings.profileTitle, style = MaterialTheme.typography.headlineSmall)
            NotificationBellButton(
                unreadCount = unreadNotificationCount,
                contentDescription = strings.notificationsTitle,
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("profile_notifications_bell")
            )
        }

        // User Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!userProfile?.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userProfile?.photoUrl,
                        contentDescription = "User Avatar",
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    SudanLogoAvatar(size = 58.dp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val effectiveEmail = userProfile?.email?.ifBlank { firebaseUserEmail } ?: firebaseUserEmail
                        val effectiveName = userProfile?.displayName?.ifBlank {
                            firebaseUserName.ifBlank { effectiveEmail.substringBefore("@") }
                        } ?: firebaseUserName.ifBlank {
                            effectiveEmail.substringBefore("@").ifBlank { "Sudan AI User" }
                        }
                        Text(
                            text = effectiveName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (userProfile?.isAdminUser() == true) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Admin",
                                tint = SudanGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = userProfile?.email?.ifBlank { firebaseUserEmail } ?: firebaseUserEmail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = (userProfile?.plan ?: "free").uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // Daily Usage Limits
        if (userProfile != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.dailyQuotaTitle, style = MaterialTheme.typography.titleMedium)

                    val isVip = userProfile.isVip()
                    val effectiveChatLimit = userProfile.effectiveDailyChatLimit()
                    val chatRatio = if (isVip) {
                        1f
                    } else if (effectiveChatLimit > 0L) {
                        (userProfile.dailyChatCount.toFloat() / effectiveChatLimit.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.chatsUsedLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (isVip) {
                                    "${userProfile.dailyChatCount} / ${strings.unlimitedLabel}"
                                } else {
                                    "${userProfile.dailyChatCount} / $effectiveChatLimit"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { chatRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    val imageRatio = if (userProfile.dailyImageLimit > 0) {
                        (userProfile.dailyImageCount.toFloat() / userProfile.dailyImageLimit.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.imagesUsedLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${userProfile.dailyImageCount} / ${userProfile.dailyImageLimit}",
                                style = MaterialTheme.typography.labelLarge,
                                color = SudanGold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { imageRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = SudanGold
                        )
                    }

                    Text(
                        text = "${strings.totalRequestsLabel}: ${userProfile.totalRequests}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Notifications & Branded Alerts Entry Card (Matte Black + Emerald Green)
        Surface(
            onClick = onOpenNotifications,
            shape = RoundedCornerShape(20.dp),
            color = BrandMatteBlack,
            border = BorderStroke(1.2.dp, BrandEmeraldGreen.copy(alpha = 0.75f)),
            modifier = Modifier.testTag("open_notifications_center_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = BrandEmeraldGlow,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = strings.openNotificationsCenter,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (userProfile?.isVip() == true) {
                                strings.vipAdFreeBadge
                            } else {
                                strings.notificationsSubtitle
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandEmeraldGreen
                        )
                    }
                }
                GlowingEmeraldBadge(
                    text = if (unreadNotificationCount > 0) {
                        "$unreadNotificationCount"
                    } else {
                        "S • AI"
                    },
                    pulse = unreadNotificationCount > 0
                )
            }
        }

        // Language & Theme Settings
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentLanguage == AppLanguage.AR,
                            onClick = { onLanguageChange(AppLanguage.AR) },
                            label = { Text("العربية") }
                        )
                        FilterChip(
                            selected = currentLanguage == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (currentThemeMode == AppThemeMode.DARK) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = SudanGold
                        )
                        Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentThemeMode == AppThemeMode.DARK,
                            onClick = { onThemeChange(AppThemeMode.DARK) },
                            label = { Text(strings.darkThemeLabel) }
                        )
                        FilterChip(
                            selected = currentThemeMode == AppThemeMode.LIGHT,
                            onClick = { onThemeChange(AppThemeMode.LIGHT) },
                            label = { Text(strings.lightThemeLabel) }
                        )
                    }
                }
            }
        }

        // Gemini API Key Settings (SharedPreferences)
        var apiKeyDraft by rememberSaveable(customGeminiApiKey) { mutableStateOf(customGeminiApiKey) }
        var showApiKey by remember { mutableStateOf(false) }
        val hasSavedCustomKey = customGeminiApiKey.isNotBlank()

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.5f)),
            modifier = Modifier.testTag("api_key_settings_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VpnKey,
                        contentDescription = null,
                        tint = SudanGold
                    )
                    Text(
                        text = strings.apiSettingsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = strings.apiSettingsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (hasSavedCustomKey) {
                        BrandEmeraldGreen.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasSavedCustomKey) BrandEmeraldGreen else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Text(
                        text = if (hasSavedCustomKey) {
                            strings.apiKeyModeCustomBadge
                        } else {
                            strings.apiKeyModeFirebaseBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSavedCustomKey) BrandEmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text(strings.apiKeyInputLabel) },
                    placeholder = { Text(strings.apiKeyInputPlaceholder) },
                    singleLine = true,
                    visualTransformation = if (showApiKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.testTag("api_key_visibility_toggle")
                        ) {
                            Icon(
                                imageVector = if (showApiKey) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = strings.apiKeyInputLabel
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveGeminiApiKey(apiKeyDraft)
                            val toastMsg = if (apiKeyDraft.isBlank()) {
                                strings.apiKeyClearedToast
                            } else {
                                strings.apiKeySavedToast
                            }
                            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_api_key_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandEmeraldGreen,
                            contentColor = BrandMatteBlack
                        )
                    ) {
                        Text(strings.saveApiKeyBtn, fontWeight = FontWeight.Bold)
                    }

                    if (hasSavedCustomKey || apiKeyDraft.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                apiKeyDraft = ""
                                onClearGeminiApiKey()
                                Toast.makeText(context, strings.apiKeyClearedToast, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("clear_api_key_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.clearApiKeyBtn)
                        }
                    }
                }
            }
        }

        // Hugging Face Video Token Settings (SharedPreferences)
        var hfTokenDraft by rememberSaveable(huggingFaceToken) { mutableStateOf(huggingFaceToken) }
        var showHfToken by remember { mutableStateOf(false) }
        var hfTokenError by remember { mutableStateOf<String?>(null) }
        val hasSavedHfToken = huggingFaceToken.isNotBlank()

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.55f)),
            modifier = Modifier.testTag("hf_token_settings_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = BrandEmeraldGlow
                    )
                    Text(
                        text = strings.hfTokenSettingsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = strings.hfTokenSettingsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (hasSavedHfToken) {
                        BrandEmeraldGreen.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasSavedHfToken) BrandEmeraldGreen else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Text(
                        text = if (hasSavedHfToken) {
                            strings.hfTokenActiveBadge
                        } else {
                            strings.hfTokenMissingBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSavedHfToken) BrandEmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                OutlinedTextField(
                    value = hfTokenDraft,
                    onValueChange = {
                        hfTokenDraft = it
                        hfTokenError = null
                    },
                    label = { Text(strings.hfTokenInputLabel) },
                    placeholder = { Text(strings.hfTokenInputPlaceholder) },
                    isError = hfTokenError != null,
                    singleLine = true,
                    visualTransformation = if (showHfToken) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showHfToken = !showHfToken },
                            modifier = Modifier.testTag("hf_token_visibility_toggle")
                        ) {
                            Icon(
                                imageVector = if (showHfToken) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = strings.hfTokenInputLabel
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hf_token_input")
                )

                if (hfTokenError != null) {
                    Text(
                        text = hfTokenError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("hf_token_error_text")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmed = hfTokenDraft.trim()
                            when {
                                trimmed.isEmpty() -> {
                                    onClearHuggingFaceToken()
                                    hfTokenError = null
                                    Toast.makeText(context, strings.hfTokenClearedToast, Toast.LENGTH_SHORT).show()
                                }
                                !ApiKeyStore.isValidHuggingFaceTokenFormat(trimmed) -> {
                                    hfTokenError = strings.hfTokenInvalidPrefixError
                                }
                                else -> {
                                    hfTokenError = null
                                    onSaveHuggingFaceToken(trimmed)
                                    Toast.makeText(context, strings.hfTokenSavedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_hf_token_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandEmeraldGreen,
                            contentColor = BrandMatteBlack
                        )
                    ) {
                        Text(strings.hfTokenSaveBtn, fontWeight = FontWeight.Bold)
                    }

                    if (hasSavedHfToken || hfTokenDraft.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                hfTokenDraft = ""
                                hfTokenError = null
                                onClearHuggingFaceToken()
                                Toast.makeText(context, strings.hfTokenClearedToast, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("clear_hf_token_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.hfTokenClearBtn)
                        }
                    }
                }
            }
        }

        // Subscription Plans Overview
        Text(strings.plansTitle, style = MaterialTheme.typography.titleLarge)
        val plans = listOf(
            Triple("free", strings.planFreeName, strings.planFreeDesc),
            Triple("pro", strings.planProName, strings.planProDesc),
            Triple("enterprise", strings.planEnterpriseName, strings.planEnterpriseDesc)
        )
        plans.forEach { (key, title, desc) ->
            val isCurrent = (userProfile?.plan ?: "free") == key
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (isCurrent) {
                            Text(
                                text = strings.currentPlanBadge,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            text = strings.planManagedNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (userProfile?.isVip() != true) {
            Button(
                onClick = onOpenVipUpgrade,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_upgrade_vip_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmeraldGreen,
                    contentColor = BrandMatteBlack
                )
            ) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.vipModalTitle, fontWeight = FontWeight.Bold)
            }
        }

        // About Developer Section (Settings)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BrandMatteBlack,
            border = BorderStroke(1.2.dp, BrandEmeraldGreen.copy(alpha = 0.7f)),
            modifier = Modifier.testTag("about_developer_section")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = BrandEmeraldGlow
                    )
                    Text(
                        text = strings.aboutDeveloperTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                }
                Text(
                    text = strings.developerBiography,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryDark
                )
                DeveloperCreditBadge()
            }
        }

        // Admin Dashboard Entry (only for Admins)
        if (userProfile?.isAdminUser() == true) {
            Button(
                onClick = onOpenAdmin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("open_admin_dashboard_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SudanGold,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.openAdminDashboard, fontWeight = FontWeight.Bold)
            }
        }

        // Account Session & Sign Out (Settings)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.settingsAccountSectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val activeEmail = userProfile?.email?.ifBlank { firebaseUserEmail } ?: firebaseUserEmail
                if (activeEmail.isNotBlank()) {
                    Text(
                        text = activeEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOutLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    currentLanguage: AppLanguage,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val strings = LocalSudanStrings.current
    val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
    val integrationsState by adminViewModel.integrationsState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val integrations = (integrationsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backLabel
                        )
                    }
                    Text(
                        text = strings.adminTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = SudanGold
                    )
                }

                SecondaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(strings.adminTabStats) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(strings.adminTabUsers) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(strings.adminTabIntegrations) }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text(strings.adminTabBroadcast) }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    val proCount = users.count { it.plan == "pro" || it.plan == "enterprise" }
                    val totalReq = users.sumOf { it.totalRequests }
                    val connectedCount = integrations.count { it.connected }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminStatCard(
                            label = strings.adminStatsUsers,
                            value = users.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        AdminStatCard(
                            label = strings.adminStatsPro,
                            value = proCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminStatCard(
                            label = strings.adminStatsRequests,
                            value = totalReq.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        AdminStatCard(
                            label = strings.adminStatsConnected,
                            value = "$connectedCount / ${integrations.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                1 -> {
                    when (val state = usersState) {
                        is UiState.Loading -> Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            state.data.forEach { user ->
                                AdminUserCard(
                                    user = user,
                                    onSetPlan = { plan ->
                                        adminViewModel.updateUserPlanAndStatus(user.userId, plan, user.accountStatus)
                                    },
                                    onToggleSuspend = {
                                        val nextStatus = if (user.accountStatus == "active") "suspended" else "active"
                                        adminViewModel.updateUserPlanAndStatus(
                                            user.userId,
                                            SubscriptionPlan.fromKey(user.plan),
                                            nextStatus
                                        )
                                    }
                                )
                            }
                        }
                        is UiState.Idle -> {}
                    }
                }
                2 -> {
                    when (val state = integrationsState) {
                        is UiState.Loading -> Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                        is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            state.data.forEach { service ->
                                AdminIntegrationCard(
                                    service = service,
                                    currentLanguage = currentLanguage,
                                    onToggleEnabled = { enabled ->
                                        adminViewModel.updateIntegration(
                                            serviceKey = service.serviceKey,
                                            connected = service.connected,
                                            enabled = enabled,
                                            endpointNote = service.endpointNote
                                        )
                                    }
                                )
                            }
                        }
                        is UiState.Idle -> {}
                    }
                }
                3 -> {
                    AdminBroadcastSection(
                        adminViewModel = adminViewModel,
                        currentLanguage = currentLanguage
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminBroadcastSection(
    adminViewModel: AdminViewModel,
    currentLanguage: AppLanguage
) {
    val strings = LocalSudanStrings.current
    val actionMessage by adminViewModel.actionMessage.collectAsStateWithLifecycle()

    var category by rememberSaveable { mutableStateOf(NotificationCategory.APP_UPDATE) }
    var titleEn by rememberSaveable { mutableStateOf("Sudan AI Update Available") }
    var titleAr by rememberSaveable { mutableStateOf("تحديث جديد لتطبيق Sudan AI") }
    var bodyEn by rememberSaveable { mutableStateOf("Emerald green & matte black notification styling is live.") }
    var bodyAr by rememberSaveable { mutableStateOf("تم إطلاق التصميم الجديد بالزمردي والأسود المطفي وتنبيهات أسرع.") }
    var versionTag by rememberSaveable { mutableStateOf("v1.1.0") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BrandMatteBlack,
        border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = BrandEmeraldGlow)
                Text(
                    text = if (currentLanguage == AppLanguage.AR) "إرسال تحديث أو تنبيه للمستخدمين" else "Broadcast App Update or Assistant Alert",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = category == NotificationCategory.APP_UPDATE,
                    onClick = { category = NotificationCategory.APP_UPDATE },
                    label = { Text(strings.notifCatUpdate) }
                )
                FilterChip(
                    selected = category == NotificationCategory.AI_ASSISTANT,
                    onClick = { category = NotificationCategory.AI_ASSISTANT },
                    label = { Text(strings.notifCatAssistant) }
                )
            }

            OutlinedTextField(
                value = titleAr,
                onValueChange = { titleAr = it },
                label = { Text("Title (AR)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = titleEn,
                onValueChange = { titleEn = it },
                label = { Text("Title (EN)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bodyAr,
                onValueChange = { bodyAr = it },
                label = { Text("Body (AR)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bodyEn,
                onValueChange = { bodyEn = it },
                label = { Text("Body (EN)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = versionTag,
                onValueChange = { versionTag = it },
                label = { Text("Version Tag") },
                modifier = Modifier.fillMaxWidth()
            )

            if (!actionMessage.isNullOrBlank()) {
                Text(
                    text = actionMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandEmeraldGlow
                )
            }

            Button(
                onClick = {
                    adminViewModel.publishAnnouncement(
                        category = category,
                        titleEn = titleEn,
                        titleAr = titleAr,
                        bodyEn = bodyEn,
                        bodyAr = bodyAr,
                        versionTag = versionTag,
                        promoNote = strings.notifFreePromoNote,
                        successMessage = strings.adminPublishSuccess
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmeraldGreen,
                    contentColor = BrandMatteBlack
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.adminPublishUpdateBtn, fontWeight = FontWeight.Bold)
            }

            Text(
                text = if (currentLanguage == AppLanguage.AR) {
                    "ملاحظة: مستخدمو VIP يستقبلون التنبيهات بدون أي إعلانات أو عروض ترويجية."
                } else {
                    "VIP users automatically receive broadcasts with all promotional footers stripped."
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondaryDark
            )
        }
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfile,
    onSetPlan: (SubscriptionPlan) -> Unit,
    onToggleSuspend: () -> Unit
) {
    val strings = LocalSudanStrings.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        user.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${user.plan.uppercase()} • ${user.accountStatus}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (user.isSuspended()) MaterialTheme.colorScheme.error else SudanGold
                )
            }
            Text(
                text = "Chats: ${user.dailyChatCount}/${user.dailyChatLimit} • Images: ${user.dailyImageCount}/${user.dailyImageLimit} • Total: ${user.totalRequests}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onSetPlan(SubscriptionPlan.FREE) }) {
                    Text(strings.adminSetPlanFree)
                }
                TextButton(onClick = { onSetPlan(SubscriptionPlan.PRO) }) {
                    Text(strings.adminSetPlanPro)
                }
                TextButton(onClick = { onSetPlan(SubscriptionPlan.ENTERPRISE) }) {
                    Text(strings.adminSetPlanEnterprise)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onToggleSuspend) {
                    Text(
                        text = if (user.accountStatus == "active") strings.adminSuspendUser else strings.adminActivateUser,
                        color = if (user.accountStatus == "active") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminIntegrationCard(
    service: ServiceIntegration,
    currentLanguage: AppLanguage,
    onToggleEnabled: (Boolean) -> Unit
) {
    val strings = LocalSudanStrings.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (service.connected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else SudanGold.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentLanguage == AppLanguage.AR) service.displayNameAr else service.displayNameEn,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = service.provider,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (service.connected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (service.connected) strings.adminConnectedBadge else strings.adminApiRequiredBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (service.connected) MaterialTheme.colorScheme.onPrimaryContainer else SudanGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = service.endpointNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.adminToggleEnabled, style = MaterialTheme.typography.labelLarge)
                Switch(
                    checked = service.enabled,
                    onCheckedChange = onToggleEnabled
                )
            }
        }
    }
}
