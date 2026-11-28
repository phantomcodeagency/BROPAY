package com.brootp.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.brootp.app.ui.AdminSessionStage
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.theme.BroBlack
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroCrimson
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurfaceElevated
import com.brootp.app.ui.theme.BroWhite

@Composable
fun AdminAuthDialog(viewModel: BroOtpViewModel) {
    val authState by viewModel.adminAuthState.collectAsState()

    Dialog(onDismissRequest = { viewModel.lockAdminSession() }) {
        Card(
            colors = CardDefaults.cardColors(containerColor = BroSurfaceElevated),
            border = BorderStroke(1.dp, BroBorder),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (authState.stage) {
                    AdminSessionStage.SETUP -> {
                        val preview = authState.generatedPreview
                        var userId by remember(preview) { mutableStateOf(preview?.userId.orEmpty()) }
                        var password by remember(preview) { mutableStateOf(preview?.password.orEmpty()) }
                        var question by remember(preview) {
                            mutableStateOf(preview?.securityQuestion ?: "What is your device recovery passphrase?")
                        }
                        var answer by remember(preview) { mutableStateOf(preview?.securityAnswer.orEmpty()) }

                        Text(
                            text = "First-Run Admin Setup",
                            style = MaterialTheme.typography.titleLarge,
                            color = BroWhite
                        )
                        Text(
                            text = "Credentials are salted with SecureRandom and hashed using PBKDF2WithHmacSHA256.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )

                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            singleLine = true,
                            label = { Text("Admin User ID") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            singleLine = true,
                            label = { Text("Admin Password (min 8 chars)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )
                        OutlinedTextField(
                            value = question,
                            onValueChange = { question = it },
                            singleLine = true,
                            label = { Text("Security Question") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it },
                            singleLine = true,
                            label = { Text("Security Answer") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )

                        authState.errorMessage?.let { err ->
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = BroCrimson)
                        }

                        OutlinedButton(
                            onClick = { viewModel.regenerateCredentials() },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, BroBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BroWhite)
                        ) {
                            Text("Generate High-Security Credentials")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.lockAdminSession() }) {
                                Text("Cancel", color = BroMutedText)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    viewModel.saveInitialAdminSetup(userId, password, question, answer)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroWhite,
                                    contentColor = BroBlack
                                )
                            ) {
                                Text("Save & Unlock")
                            }
                        }
                    }

                    AdminSessionStage.STEP_1_CREDENTIALS -> {
                        var userId by remember { mutableStateOf("") }
                        var password by remember { mutableStateOf("") }
                        val lockedOut = authState.lockoutSecondsRemaining > 0L

                        Text(
                            text = "Admin Login · Step 1 of 2",
                            style = MaterialTheme.typography.titleLarge,
                            color = BroWhite
                        )
                        Text(
                            text = "Enter Admin User ID and Password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BroMutedText
                        )

                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            singleLine = true,
                            enabled = !lockedOut,
                            label = { Text("Admin User ID") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            singleLine = true,
                            enabled = !lockedOut,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )

                        if (lockedOut) {
                            Text(
                                text = "Lockout active · Retry in ${authState.lockoutSecondsRemaining}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = BroCrimson
                            )
                        } else {
                            authState.errorMessage?.let { err ->
                                Text(text = err, style = MaterialTheme.typography.bodySmall, color = BroCrimson)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.lockAdminSession() }) {
                                Text("Cancel", color = BroMutedText)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = !lockedOut && !authState.isSubmitting,
                                onClick = { viewModel.submitAdminStepOne(userId, password) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroWhite,
                                    contentColor = BroBlack
                                )
                            ) {
                                Text("Continue")
                            }
                        }
                    }

                    AdminSessionStage.STEP_2_SECURITY_QA -> {
                        var answer by remember { mutableStateOf("") }
                        val question = viewModel.getSecurityQuestion()

                        Text(
                            text = "Admin Login · Step 2 of 2",
                            style = MaterialTheme.typography.titleLarge,
                            color = BroWhite
                        )
                        Text(
                            text = question,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BroWhite
                        )

                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it },
                            singleLine = true,
                            label = { Text("Security Answer") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = textFieldColors()
                        )

                        authState.errorMessage?.let { err ->
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = BroCrimson)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.lockAdminSession() }) {
                                Text("Cancel", color = BroMutedText)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = !authState.isSubmitting,
                                onClick = { viewModel.submitAdminStepTwo(answer) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroWhite,
                                    contentColor = BroBlack
                                )
                            ) {
                                Text("Verify & Enter")
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BroWhite,
    unfocusedBorderColor = BroBorder,
    focusedTextColor = BroWhite,
    unfocusedTextColor = BroWhite
)
