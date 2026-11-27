package com.example.ui.notifications

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.LocalSudanStrings
import com.example.core.model.NotificationCategory
import com.example.core.model.NotificationPreferences
import com.example.core.model.UserNotification
import com.example.core.model.UserProfile
import com.example.core.notifications.SudanNotificationHelper
import com.example.ui.components.GlowingEmeraldBadge
import com.example.ui.components.SudanAiBrandLogoPill
import com.example.ui.theme.BrandEmeraldGlow
import com.example.ui.theme.BrandEmeraldGreen
import com.example.ui.theme.BrandEmeraldSoft
import com.example.ui.theme.BrandMatteBlack
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark

private val NotifMatteCardBg = Color(0xFF101412)
private val NotifMatteSurfaceBg = Color(0xFF0C100E)
private val NotifEmeraldOutline = Color(0xFF1A4D2E)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    notifications: List<UserNotification>,
    preferences: NotificationPreferences,
    userProfile: UserProfile?,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onToggleCategory: (NotificationCategory, Boolean) -> Unit,
    onToggleBatterySchedule: (Boolean) -> Unit,
    onTriggerSampleNotification: (NotificationCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalSudanStrings.current
    val isVip = userProfile?.isVip() == true
    val unreadCount = notifications.count { !it.isRead }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var permissionGranted by remember {
        mutableStateOf(SudanNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    // Enforce Matte Black (#080808) & Emerald Green (#00C853) throughout all notification screens
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BrandMatteBlack)
    ) {
        // Header Surface
        Surface(
            color = NotifMatteSurfaceBg,
            border = BorderStroke(0.5.dp, NotifEmeraldOutline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("notifications_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backLabel,
                                tint = BrandEmeraldGreen
                            )
                        }
                        Image(
                            painter = painterResource(id = R.drawable.ic_sudan_ai_monogram),
                            contentDescription = "S – Sudan AI",
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.notificationsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryDark
                            )
                            Text(
                                text = strings.brandLogoTagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandEmeraldGreen
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        if (unreadCount > 0) {
                            GlowingEmeraldBadge(
                                text = "$unreadCount ${strings.unreadBadgeCountLabel}",
                                pulse = true
                            )
                        }
                    }
                }

                // Official Brand & VIP Ad-Free Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlowingEmeraldBadge(
                        text = if (isVip) strings.vipAdFreeBadge else strings.freePlanNotificationsBadge,
                        pulse = isVip
                    )
                    if (unreadCount > 0 && selectedTab != 2) {
                        TextButton(onClick = onMarkAllRead) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = BrandEmeraldGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = strings.markAllReadLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandEmeraldGreen
                            )
                        }
                    }
                }

                SecondaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = NotifMatteSurfaceBg,
                    contentColor = BrandEmeraldGreen,
                    indicator = {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(selectedTab),
                            color = BrandEmeraldGreen
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = strings.notifTabAll,
                                color = if (selectedTab == 0) BrandEmeraldGlow else TextSecondaryDark
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "${strings.notifTabUnread} ($unreadCount)",
                                color = if (selectedTab == 1) BrandEmeraldGlow else TextSecondaryDark
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(
                                text = strings.notifTabSettings,
                                color = if (selectedTab == 2) BrandEmeraldGlow else TextSecondaryDark
                            )
                        }
                    )
                }
            }
        }

        // Body Content
        when (selectedTab) {
            0, 1 -> {
                val filtered = if (selectedTab == 1) {
                    notifications.filter { !it.isRead }
                } else {
                    notifications
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BrandMatteBlack),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        item(key = "perm_banner") {
                            NotificationPermissionCard(
                                onRequestPermission = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyNotificationsCard()
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            NotificationFeedCard(
                                notification = item,
                                isVipUser = isVip,
                                onTap = {
                                    if (!item.isRead) onMarkRead(item.id)
                                    if (item.targetTab in 0..4) {
                                        onNavigateToTab(item.targetTab)
                                    }
                                },
                                onDelete = { onDeleteNotification(item.id) }
                            )
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BrandMatteBlack),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "perm_status") {
                        if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            NotificationPermissionCard(
                                onRequestPermission = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = NotifMatteCardBg,
                                border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = BrandEmeraldGlow
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.notifPermissionGranted,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimaryDark
                                        )
                                        Text(
                                            text = strings.notificationsSubtitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondaryDark
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Battery Efficiency Toggle (JobScheduler)
                    item(key = "battery_schedule") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = NotifMatteCardBg,
                            border = BorderStroke(1.dp, NotifEmeraldOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = BrandEmeraldGreen
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.batteryEfficientTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimaryDark
                                    )
                                    Text(
                                        text = strings.batteryEfficientSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondaryDark
                                    )
                                }
                                Switch(
                                    checked = preferences.batteryEfficientSchedule,
                                    onCheckedChange = onToggleBatterySchedule,
                                    colors = emeraldSwitchColors()
                                )
                            }
                        }
                    }

                    // Category Preference Switches
                    item(key = "cat_header") {
                        Text(
                            text = strings.notifCategoriesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandEmeraldGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(NotificationCategory.entries, key = { "pref_${it.key}" }) { category ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NotifMatteCardBg,
                            border = BorderStroke(1.dp, NotifEmeraldOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = iconForCategory(category),
                                        contentDescription = null,
                                        tint = BrandEmeraldGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.categoryLabel(category),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimaryDark
                                    )
                                }
                                Switch(
                                    checked = preferences.isCategoryEnabled(category),
                                    onCheckedChange = { onToggleCategory(category, it) },
                                    colors = emeraldSwitchColors()
                                )
                            }
                        }
                    }

                    // Device Notification Test & Brand Preview Section
                    item(key = "preview_header") {
                        Text(
                            text = strings.notifPreviewTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandEmeraldGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    items(NotificationCategory.entries, key = { "test_${it.key}" }) { category ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NotifMatteCardBg,
                            border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_sudan_ai_monogram),
                                        contentDescription = "S – Sudan AI",
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = strings.categoryLabel(category),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimaryDark
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onTriggerSampleNotification(category)
                                            Toast.makeText(context, strings.notifTestSentToast, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    border = BorderStroke(1.dp, BrandEmeraldGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandEmeraldGlow),
                                    modifier = Modifier.testTag("test_notif_${category.key}")
                                ) {
                                    Text(strings.notifSendTestBtn, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationPermissionCard(
    onRequestPermission: () -> Unit
) {
    val strings = LocalSudanStrings.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NotifMatteCardBg,
        border = BorderStroke(1.5.dp, BrandEmeraldGreen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = BrandEmeraldGlow
                )
                Text(
                    text = strings.notifPermissionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = strings.notifPermissionBody,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark
            )
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmeraldGreen,
                    contentColor = BrandMatteBlack
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grant_notifications_button")
            ) {
                Text(strings.enableNotificationsBtn, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyNotificationsCard() {
    val strings = LocalSudanStrings.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = NotifMatteCardBg,
        border = BorderStroke(1.dp, NotifEmeraldOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SudanAiBrandLogoPill()
            Text(
                text = strings.emptyNotificationsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimaryDark
            )
            Text(
                text = strings.emptyNotificationsSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark
            )
        }
    }
}

@Composable
private fun NotificationFeedCard(
    notification: UserNotification,
    isVipUser: Boolean,
    onTap: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalSudanStrings.current
    val category = NotificationCategory.fromKey(notification.category)
    val isUnread = !notification.isRead

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(18.dp),
        color = NotifMatteCardBg,
        border = BorderStroke(
            width = if (isUnread) 1.4.dp else 1.dp,
            color = if (isUnread) BrandEmeraldGreen else NotifEmeraldOutline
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_sudan_ai_monogram),
                        contentDescription = "S – Sudan AI",
                        modifier = Modifier.size(30.dp)
                    )
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                BrandEmeraldGlow.copy(alpha = 0.85f),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.maxDimension * 1.4f
                                    )
                                }
                                .clip(CircleShape)
                                .background(BrandEmeraldGlow)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = BrandMatteBlack,
                        border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = strings.categoryLabel(category),
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandEmeraldSoft,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = TextSecondaryDark,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = notification.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark
            )

            Text(
                text = notification.body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark
            )

            // VIP users never see advertisement / promo notes
            if (!isVipUser && !notification.isVipAdFree && notification.promoNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BrandMatteBlack,
                    border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = notification.promoNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandEmeraldGlow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (isVipUser || notification.isVipAdFree) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = BrandEmeraldGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = strings.vipAdFreeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandEmeraldGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun emeraldSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = BrandMatteBlack,
    checkedTrackColor = BrandEmeraldGreen,
    uncheckedThumbColor = BrandEmeraldSoft,
    uncheckedTrackColor = BrandMatteBlack,
    uncheckedBorderColor = NotifEmeraldOutline
)

private fun iconForCategory(category: NotificationCategory): ImageVector = when (category) {
    NotificationCategory.WELCOME -> Icons.Rounded.WavingHand
    NotificationCategory.DAILY_RESET -> Icons.Rounded.Refresh
    NotificationCategory.VIP_ACTIVATION -> Icons.Rounded.Verified
    NotificationCategory.APP_UPDATE -> Icons.Rounded.SystemUpdate
    NotificationCategory.AI_ASSISTANT -> Icons.Rounded.AutoAwesome
}
