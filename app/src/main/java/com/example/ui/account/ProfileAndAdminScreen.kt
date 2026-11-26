package com.example.ui.account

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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.firebase.signOut
import com.example.core.i18n.LocalSudanStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.ServiceIntegration
import com.example.core.model.SubscriptionPlan
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.ui.components.SudanLogoAvatar
import com.example.ui.theme.SudanGold
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    currentLanguage: AppLanguage,
    currentThemeMode: AppThemeMode,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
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
        Text(strings.profileTitle, style = MaterialTheme.typography.headlineSmall)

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
                        Text(
                            text = userProfile?.displayName ?: "SUDAN AI User",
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
                        text = userProfile?.email.orEmpty(),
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

                    val chatRatio = if (userProfile.dailyChatLimit > 0) {
                        (userProfile.dailyChatCount.toFloat() / userProfile.dailyChatLimit.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.chatsUsedLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${userProfile.dailyChatCount} / ${userProfile.dailyChatLimit}",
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

        // Sign Out
        OutlinedButton(
            onClick = {
                signOut(credentialManager = credentialManager, scope = scope)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.signOutLabel)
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
            }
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
