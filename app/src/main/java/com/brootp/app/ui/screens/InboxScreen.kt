package com.brootp.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brootp.app.data.local.DeliveryStatus
import com.brootp.app.data.local.ForwardedMessageEntity
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.theme.BroAmber
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroCrimson
import com.brootp.app.ui.theme.BroEmerald
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurfaceElevated
import com.brootp.app.ui.theme.BroSurfaceSubtle
import com.brootp.app.ui.theme.BroWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InboxScreen(viewModel: BroOtpViewModel) {
    val messages by viewModel.messages.collectAsState()
    val formatter = remember { SimpleDateFormat("MMM dd · HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Inbox",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BroWhite
                )
                Text(
                    text = "${messages.size} intercepted messages recorded locally",
                    style = MaterialTheme.typography.bodySmall,
                    color = BroMutedText
                )
            }
        }

        if (messages.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
                    border = BorderStroke(1.dp, BroBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No SMS messages logged yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = BroWhite
                        )
                        Text(
                            text = "Enable the relay service or send a test OTP from the Relay tab to inspect live Telegram delivery status here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )
                    }
                }
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                InboxMessageCard(
                    message = msg,
                    formattedTime = formatter.format(Date(msg.createdAtEpochMs)),
                    onRetry = { viewModel.retryMessage(msg.id) }
                )
            }
        }
    }
}

@Composable
private fun InboxMessageCard(
    message: ForwardedMessageEntity,
    formattedTime: String,
    onRetry: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val statusColor = when (message.deliveryStatus) {
        DeliveryStatus.SENT.name -> BroEmerald
        DeliveryStatus.FAILED.name, DeliveryStatus.REVOKED.name -> BroCrimson
        DeliveryStatus.PENDING.name -> BroAmber
        else -> BroMutedText
    }
    val statusLabel = when (message.deliveryStatus) {
        DeliveryStatus.SENT.name -> "Telegram ✓"
        DeliveryStatus.FAILED.name -> "Failed"
        DeliveryStatus.PENDING.name -> "Sending…"
        DeliveryStatus.FILTERED.name -> "Filtered"
        DeliveryStatus.REVOKED.name -> "Revoked"
        else -> message.deliveryStatus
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.sender,
                        style = MaterialTheme.typography.titleMedium,
                        color = BroWhite
                    )
                    Text(
                        text = "${message.simLabel} · $formattedTime",
                        style = MaterialTheme.typography.bodySmall,
                        color = BroMutedText
                    )
                }
                Box(
                    modifier = Modifier
                        .background(BroSurfaceSubtle, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }
            }

            if (!message.extractedOtp.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BroSurfaceSubtle, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Extracted OTP",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )
                        Text(
                            text = message.extractedOtp,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = BroWhite
                        )
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(message.extractedOtp))
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy OTP",
                            tint = BroWhite
                        )
                    }
                }
            }

            Text(
                text = message.body,
                style = MaterialTheme.typography.bodyMedium,
                color = BroWhite
            )

            if (!message.errorMessage.isNullOrBlank()) {
                Text(
                    text = message.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = BroCrimson
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, BroBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BroWhite),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Re-forward"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry / Re-forward")
                }
            }
        }
    }
}
