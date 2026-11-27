package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.config.Constants
import com.example.core.i18n.LocalSudanStrings
import com.example.ui.theme.BrandEmeraldGlow
import com.example.ui.theme.BrandEmeraldGreen
import com.example.ui.theme.BrandEmeraldSoft
import com.example.ui.theme.BrandMatteBlack
import com.example.ui.theme.SudanGold
import com.example.ui.theme.SudanGoldLight
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark

@Composable
fun VipUpgradeDialog(
    isOutOfMessages: Boolean = false,
    isRewardedAdLoading: Boolean = false,
    onDismiss: () -> Unit,
    onActivateCode: (code: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onWatchRewardedAd: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalSudanStrings.current

    var activationCode by rememberSaveable { mutableStateOf("") }
    var isActivating by remember { mutableStateOf(false) }
    var codeError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .testTag("vip_upgrade_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = BrandMatteBlack,
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(BrandEmeraldGreen, SudanGold, BrandEmeraldGlow)
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(
                                    color = BrandEmeraldGreen.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "VIP",
                                tint = SudanGold,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = strings.vipModalTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SudanGoldLight
                            )
                            Text(
                                text = strings.vipModalSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandEmeraldSoft
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = TextSecondaryDark
                        )
                    }
                }

                // Rewarded Video Ad Option (for free users needing +5 messages)
                if (isOutOfMessages) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0C1510),
                        border = BorderStroke(1.2.dp, BrandEmeraldGreen)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.quotaReachedChat,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryDark,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = onWatchRewardedAd,
                                enabled = !isRewardedAdLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandEmeraldGreen,
                                    contentColor = BrandMatteBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("watch_rewarded_ad_button")
                            ) {
                                if (isRewardedAdLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = BrandMatteBlack,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.rewardedAdLoadingBtn, fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = strings.watchAdForMessagesBtn,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // VIP Benefits List
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0E1310),
                    border = BorderStroke(1.dp, BrandEmeraldGreen.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        strings.vipBenefits.forEach { benefit ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrandEmeraldGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = benefit,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimaryDark
                                )
                            }
                        }
                    }
                }

                // Payment Instructions & Copy Account / Contact Developer
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF10130F),
                    border = BorderStroke(1.dp, SudanGold.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.vipPaymentTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SudanGold
                        )
                        Text(
                            text = strings.vipPaymentBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BrandMatteBlack,
                            border = BorderStroke(0.8.dp, BrandEmeraldGreen.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Bankak: ${Constants.BANKAK_ACCOUNT_NUMBER}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandEmeraldSoft,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${Constants.BANKAK_ACCOUNT_NAME} • WhatsApp: ${Constants.DEVELOPER_WHATSAPP_DISPLAY}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimaryDark
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val copyPayload =
                                        "Bankak: ${Constants.BANKAK_ACCOUNT_NUMBER}\nName: ${Constants.BANKAK_ACCOUNT_NAME}\nWhatsApp: ${Constants.DEVELOPER_WHATSAPP_DISPLAY}"
                                    copyToClipboard(
                                        context = context,
                                        label = "Sudan AI VIP Payment",
                                        text = copyPayload,
                                        toastMessage = strings.vipPaymentCopiedToast
                                    )
                                },
                                border = BorderStroke(1.dp, BrandEmeraldGreen),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandEmeraldSoft),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_account_contact_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.copyAccountContactBtn, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val waIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://wa.me/${Constants.DEVELOPER_WHATSAPP_WA_ME}")
                                        )
                                        context.startActivity(waIntent)
                                    }
                                },
                                border = BorderStroke(1.dp, SudanGold),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SudanGoldLight)
                            ) {
                                Text(strings.openWhatsAppBtn, fontSize = 11.sp)
                            }
                        }
                    }
                }

                // VIP Activation Code Input Box
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = activationCode,
                        onValueChange = {
                            activationCode = it
                            codeError = null
                        },
                        label = { Text(strings.vipCodeLabel) },
                        placeholder = { Text(strings.vipCodePlaceholder) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.VpnKey,
                                contentDescription = null,
                                tint = SudanGold
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vip_code_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandEmeraldGreen,
                            unfocusedBorderColor = BrandEmeraldGreen.copy(alpha = 0.45f),
                            focusedTextColor = TextPrimaryDark,
                            unfocusedTextColor = TextPrimaryDark,
                            focusedLabelColor = BrandEmeraldSoft,
                            unfocusedLabelColor = TextSecondaryDark
                        )
                    )

                    if (!codeError.isNullOrBlank()) {
                        Text(
                            text = codeError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            if (activationCode.isBlank()) {
                                codeError = strings.vipActivationInvalidCode
                                return@Button
                            }
                            isActivating = true
                            codeError = null
                            onActivateCode(
                                activationCode,
                                {
                                    isActivating = false
                                    Toast.makeText(
                                        context,
                                        strings.vipActivationSuccess,
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onDismiss()
                                },
                                { err ->
                                    isActivating = false
                                    codeError = if (err == "INVALID_VIP_CODE") {
                                        strings.vipActivationInvalidCode
                                    } else {
                                        err
                                    }
                                }
                            )
                        },
                        enabled = !isActivating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SudanGold,
                            contentColor = BrandMatteBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("activate_vip_code_button")
                    ) {
                        if (isActivating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = BrandMatteBlack,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = strings.activateVipBtn,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
