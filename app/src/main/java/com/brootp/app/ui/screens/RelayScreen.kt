package com.brootp.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.theme.BroAmber
import com.brootp.app.ui.theme.BroBlack
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroCrimson
import com.brootp.app.ui.theme.BroEmerald
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurfaceElevated
import com.brootp.app.ui.theme.BroWhite

@Composable
fun RelayScreen(viewModel: BroOtpViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val gatewayState by viewModel.gatewayState.collectAsState()

    var simDraft by remember(settings.simLabel) { mutableStateOf(settings.simLabel) }

    var smsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var notificationGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val smsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        smsGranted = result[Manifest.permission.RECEIVE_SMS] == true &&
            result[Manifest.permission.READ_SMS] == true
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGranted = granted
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "BRO OTP",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BroWhite
                )
                Text(
                    text = "Real-time SMS & OTP Telegram Relay",
                    style = MaterialTheme.typography.bodySmall,
                    color = BroMutedText
                )
            }
        }

        if (settings.isDeviceRevoked) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                    border = BorderStroke(1.dp, BroCrimson),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Revoked",
                            tint = BroCrimson
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Device Access Revoked by Admin",
                                style = MaterialTheme.typography.titleMedium,
                                color = BroWhite
                            )
                            Text(
                                text = "This device was removed and blocked from the Admin Panel. SMS forwarding and message logging are disabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BroMutedText
                            )
                        }
                    }
                }
            }
        }

        item {
            val isActive = settings.relayEnabled && !settings.isDeviceRevoked
            Card(
                colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                border = BorderStroke(1.dp, if (isActive) BroEmerald else BroBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isActive) "RELAY ACTIVE" else "STANDBY",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) BroEmerald else BroAmber
                        )
                        Text(
                            text = if (isActive) {
                                "Foreground SMS bridge active on ${settings.simLabel}"
                            } else {
                                "Toggle switch to start persistent SMS-relay service"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = isActive,
                        enabled = !settings.isDeviceRevoked && smsGranted,
                        onCheckedChange = { checked ->
                            viewModel.toggleRelayService(checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BroBlack,
                            checkedTrackColor = BroWhite,
                            uncheckedThumbColor = BroWhite,
                            uncheckedTrackColor = BroBorder
                        )
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                border = BorderStroke(1.dp, BroBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SIM Label",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    Text(
                        text = "Included in every formatted Telegram HTML message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BroMutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = simDraft,
                            onValueChange = { simDraft = it },
                            singleLine = true,
                            label = { Text("Label (e.g. SIM 1 - Corp)") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BroWhite,
                                unfocusedBorderColor = BroBorder,
                                focusedTextColor = BroWhite,
                                unfocusedTextColor = BroWhite
                            )
                        )
                        Button(
                            onClick = { viewModel.updateSimLabel(simDraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroWhite,
                                contentColor = BroBlack
                            )
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Runtime Permissions",
                    style = MaterialTheme.typography.titleMedium,
                    color = BroWhite
                )

                PermissionCard(
                    title = "SMS Receive & Read",
                    subtitle = if (smsGranted) "Granted · Ready to intercept SMS PDUs" else "Required to capture incoming OTP messages",
                    granted = smsGranted,
                    icon = Icons.Outlined.Sms,
                    onRequest = {
                        smsLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.READ_SMS,
                                Manifest.permission.READ_PHONE_STATE
                            )
                        )
                    }
                )

                if (viewModel.requiresNotificationPermission()) {
                    PermissionCard(
                        title = "Foreground Service Notification",
                        subtitle = if (notificationGranted) "Granted · Persistent relay notification enabled" else "Required on Android 13+ for foreground service visibility",
                        granted = notificationGranted,
                        icon = Icons.Outlined.Notifications,
                        onRequest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                border = BorderStroke(1.dp, BroBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Built-in Telegram Gateway",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    Text(
                        text = if (gatewayState.status.isConfigured) {
                            "Configured via BuildConfig secrets (Bot Token & Chat ID protected)"
                        } else {
                            "BuildConfig secrets missing (configure TELEGRAM_BOT_TOKEN & TELEGRAM_CHAT_ID in .env)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (gatewayState.status.isConfigured) BroEmerald else BroAmber
                    )
                    if (gatewayState.status.hasMigratedSupergroup) {
                        Text(
                            text = "Supergroup migration active · Cached -100... chat route",
                            style = MaterialTheme.typography.labelMedium,
                            color = BroMutedText
                        )
                    }
                    gatewayState.lastFeedback?.let { feedback ->
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = BroWhite
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.testBuiltInGateway() },
                            enabled = !gatewayState.isTesting,
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, BroBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BroWhite)
                        ) {
                            if (gatewayState.isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = BroWhite
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Test Built-in Telegram Gateway")
                        }
                        Button(
                            onClick = { viewModel.sendTestOtpToTelegram() },
                            enabled = !gatewayState.isSendingTestOtp && !settings.isDeviceRevoked,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroWhite,
                                contentColor = BroBlack
                            )
                        ) {
                            Text("Send Test OTP to Telegram")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    granted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onRequest: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
        border = BorderStroke(1.dp, BroBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else icon,
                contentDescription = title,
                tint = if (granted) BroEmerald else BroWhite
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = BroWhite
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = BroMutedText
                )
            }
            if (!granted) {
                Button(
                    onClick = onRequest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BroWhite,
                        contentColor = BroBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Grant")
                }
            }
        }
    }
}
