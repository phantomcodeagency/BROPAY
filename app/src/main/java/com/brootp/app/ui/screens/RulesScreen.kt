package com.brootp.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.unit.dp
import com.brootp.app.data.preferences.FilterMode
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.theme.BroBlack
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurfaceElevated
import com.brootp.app.ui.theme.BroSurfaceSubtle
import com.brootp.app.ui.theme.BroWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(viewModel: BroOtpViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()

    var keywordInput by remember { mutableStateOf("") }
    var blockedSenderInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Rules",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BroWhite
                )
                Text(
                    text = "Filter criteria, background reliability, and admin access",
                    style = MaterialTheme.typography.bodySmall,
                    color = BroMutedText
                )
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Forwarding Filter Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    FilterMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setFilterMode(mode) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.filterMode == mode,
                                onClick = { viewModel.setFilterMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = BroWhite,
                                    unselectedColor = BroMutedText
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BroWhite
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BroMutedText
                                )
                            }
                        }
                    }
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
                        text = "Keyword Filters",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            singleLine = true,
                            label = { Text("Add keyword") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BroWhite,
                                unfocusedBorderColor = BroBorder,
                                focusedTextColor = BroWhite,
                                unfocusedTextColor = BroWhite
                            )
                        )
                        Button(
                            onClick = {
                                viewModel.addKeyword(keywordInput)
                                keywordInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroWhite,
                                contentColor = BroBlack
                            )
                        ) {
                            Text("Add")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        settings.keywords.sorted().forEach { kw ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.removeKeyword(kw) },
                                label = { Text(kw) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove keyword"
                                    )
                                },
                                colors = InputChipDefaults.inputChipColors(
                                    containerColor = BroSurfaceSubtle,
                                    labelColor = BroWhite,
                                    trailingIconColor = BroMutedText
                                ),
                                border = BorderStroke(1.dp, BroBorder)
                            )
                        }
                    }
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
                        text = "Blocked Senders",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = blockedSenderInput,
                            onValueChange = { blockedSenderInput = it },
                            singleLine = true,
                            label = { Text("Sender ID or number") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BroWhite,
                                unfocusedBorderColor = BroBorder,
                                focusedTextColor = BroWhite,
                                unfocusedTextColor = BroWhite
                            )
                        )
                        Button(
                            onClick = {
                                viewModel.addBlockedSender(blockedSenderInput)
                                blockedSenderInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroWhite,
                                contentColor = BroBlack
                            )
                        ) {
                            Text("Block")
                        }
                    }
                    if (settings.blockedSenders.isEmpty()) {
                        Text(
                            text = "No senders blocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            settings.blockedSenders.sorted().forEach { sender ->
                                InputChip(
                                    selected = false,
                                    onClick = { viewModel.removeBlockedSender(sender) },
                                    label = { Text(sender) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Unblock sender"
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        containerColor = BroSurfaceSubtle,
                                        labelColor = BroWhite,
                                        trailingIconColor = BroMutedText
                                    ),
                                    border = BorderStroke(1.dp, BroBorder)
                                )
                            }
                        }
                    }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatterySaver,
                            contentDescription = "Battery Optimization",
                            tint = BroWhite
                        )
                        Text(
                            text = "Battery Optimization",
                            style = MaterialTheme.typography.titleMedium,
                            color = BroWhite
                        )
                    }
                    Text(
                        text = "Exclude BRO OTP from Doze battery restrictions to keep background SMS forwarding instant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BroMutedText
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure {
                                    context.startActivity(
                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    )
                                }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, BroBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BroWhite)
                    ) {
                        Text("Open Battery Optimization Settings")
                    }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = "Admin Control",
                            tint = BroWhite
                        )
                        Text(
                            text = "Admin Login & Device Control",
                            style = MaterialTheme.typography.titleMedium,
                            color = BroWhite
                        )
                    }
                    Text(
                        text = "Two-step verified console to inspect connected devices, live 90s heartbeats, and revoke device access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BroMutedText
                    )
                    Button(
                        onClick = { viewModel.openAdminAuthFlow() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroWhite,
                            contentColor = BroBlack
                        )
                    ) {
                        Text("Unlock Admin Panel")
                    }
                }
            }
        }
    }
}
