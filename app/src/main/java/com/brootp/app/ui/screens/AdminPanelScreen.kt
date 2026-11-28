package com.brootp.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brootp.app.data.local.ConnectedDeviceEntity
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.DeviceFilter
import com.brootp.app.ui.theme.BroBlack
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroCrimson
import com.brootp.app.ui.theme.BroEmerald
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurfaceElevated
import com.brootp.app.ui.theme.BroSurfaceSubtle
import com.brootp.app.ui.theme.BroWhite

@Composable
fun AdminPanelScreen(viewModel: BroOtpViewModel) {
    val allDevices by viewModel.devices.collectAsState()
    val filteredDevices by viewModel.filteredDevices.collectAsState()
    val search by viewModel.deviceSearch.collectAsState()
    val filter by viewModel.deviceFilter.collectAsState()
    val nowMs by viewModel.nowTickerMs.collectAsState()

    var pendingRemovalDevice by remember { mutableStateOf<ConnectedDeviceEntity?>(null) }

    val onlineCount = allDevices.count { viewModel.isOnline(it, nowMs) }
    val offlineCount = allDevices.size - onlineCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BroWhite
                    )
                    Text(
                        text = "Connected Device Registry",
                        style = MaterialTheme.typography.bodySmall,
                        color = BroMutedText
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.lockAdminSession() },
                    border = BorderStroke(1.dp, BroBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BroWhite)
                ) {
                    Icon(imageVector = Icons.Outlined.Lock, contentDescription = "Lock Admin")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lock & Exit")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryTile("Total", allDevices.size.toString(), BroWhite, Modifier.weight(1f))
                SummaryTile("Online", onlineCount.toString(), BroEmerald, Modifier.weight(1f))
                SummaryTile("Offline", offlineCount.toString(), BroMutedText, Modifier.weight(1f))
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceFilter.entries.forEach { option ->
                    val count = when (option) {
                        DeviceFilter.ALL -> allDevices.size
                        DeviceFilter.ONLINE -> onlineCount
                        DeviceFilter.OFFLINE -> offlineCount
                    }
                    FilterChip(
                        selected = filter == option,
                        onClick = { viewModel.setDeviceFilter(option) },
                        label = { Text("${option.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BroWhite,
                            selectedLabelColor = BroBlack,
                            containerColor = BroSurfaceElevated,
                            labelColor = BroWhite
                        ),
                        border = BorderStroke(1.dp, BroBorder)
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { viewModel.setDeviceSearch(it) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search devices",
                        tint = BroMutedText
                    )
                },
                label = { Text("Filter by phone number, device name, or ID") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BroWhite,
                    unfocusedBorderColor = BroBorder,
                    focusedTextColor = BroWhite,
                    unfocusedTextColor = BroWhite
                )
            )
        }

        if (filteredDevices.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                    border = BorderStroke(1.dp, BroBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No matching devices",
                            style = MaterialTheme.typography.titleMedium,
                            color = BroWhite
                        )
                        Text(
                            text = "Adjust your search or status filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )
                    }
                }
            }
        } else {
            items(filteredDevices, key = { it.deviceId }) { device ->
                val online = viewModel.isOnline(device, nowMs)
                val elapsedSec = ((nowMs - device.lastSeenEpochMs).coerceAtLeast(0L)) / 1000L
                val lastSeenLabel = when {
                    elapsedSec < 60 -> "${elapsedSec}s ago"
                    elapsedSec < 3600 -> "${elapsedSec / 60}m ago"
                    else -> "${elapsedSec / 3600}h ago"
                }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.deviceName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BroWhite
                                )
                                Text(
                                    text = "${device.deviceId} · ${device.phoneNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BroMutedText
                                )
                            }
                            Text(
                                text = if (online) "Online" else "Offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (online) BroEmerald else BroMutedText
                            )
                        }

                        Text(
                            text = "SIM: ${device.simInfo} · Battery: ${device.batteryLevel}% · Last seen $lastSeenLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { pendingRemovalDevice = device },
                                border = BorderStroke(1.dp, BroCrimson),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BroCrimson),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = "Remove & Block"
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remove & Block Device")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemovalDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemovalDevice = null },
            containerColor = BroSurfaceSubtle,
            title = { Text("Remove & Block Device?", color = BroWhite) },
            text = {
                Text(
                    text = "Revoking ${target.deviceName} (${target.deviceId}) stops SMS forwarding and blocks new message logs in this panel.",
                    color = BroMutedText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeAndBlockDevice(target.deviceId)
                        pendingRemovalDevice = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BroCrimson,
                        contentColor = BroWhite
                    )
                ) {
                    Text("Remove & Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemovalDevice = null }) {
                    Text("Cancel", color = BroWhite)
                }
            }
        )
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
        border = BorderStroke(1.dp, BroBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = BroMutedText
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        }
    }
}
