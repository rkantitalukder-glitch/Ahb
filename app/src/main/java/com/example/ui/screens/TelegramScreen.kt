package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppConfig
import com.example.model.TelegramAuthState
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.OjanthaColors

@Composable
fun TelegramScreen(
    config: AppConfig,
    authState: TelegramAuthState,
    onSaveAndConnect: (apiId: String, apiHash: String, phone: String, password: String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiId by remember(config.apiId) { mutableStateOf(config.apiId) }
    var apiHash by remember(config.apiHash) { mutableStateOf(config.apiHash) }
    var phone by remember(config.phoneNumber) { mutableStateOf(config.phoneNumber) }
    var cloudPassword by remember(config.telegramPassword) { mutableStateOf(config.telegramPassword) }

    var showHash by remember { mutableStateOf(false) }
    var showCloudPass by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var promptPassword by remember { mutableStateOf("") }

    LaunchedEffect(config) {
        if (apiId.isBlank() && config.apiId.isNotBlank()) apiId = config.apiId
        if (apiHash.isBlank() && config.apiHash.isNotBlank()) apiHash = config.apiHash
        if (phone.isBlank() && config.phoneNumber.isNotBlank()) phone = config.phoneNumber
        if (cloudPassword.isBlank() && config.telegramPassword.isNotBlank()) {
            cloudPassword = config.telegramPassword
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Session Status & OTP / 2FA Verification Card
        item {
            val (badgeText, badgeColor) = when (authState) {
                is TelegramAuthState.Ready -> "Connected" to OjanthaColors.Emerald
                is TelegramAuthState.Initializing -> "Initializing" to OjanthaColors.Sky
                is TelegramAuthState.WaitPhoneNumber -> "Sending Phone" to OjanthaColors.Sky
                is TelegramAuthState.WaitCode -> "OTP Required" to OjanthaColors.Gold
                is TelegramAuthState.WaitPassword -> "2FA Password" to OjanthaColors.Violet
                is TelegramAuthState.Error -> "Error" to OjanthaColors.Crimson
                is TelegramAuthState.Disconnected -> "Disconnected" to OjanthaColors.TextDim
            }

            GlassCard(
                accentGradient = true,
                borderColor = badgeColor.copy(alpha = 0.5f)
            ) {
                SectionHeader(
                    title = "Telegram MTProto Session",
                    subtitle = "TDLib real-time user client",
                    trailing = {
                        StatusPill(label = badgeText, color = badgeColor)
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                when (authState) {
                    is TelegramAuthState.Ready -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = OjanthaColors.EmeraldGlow,
                            border = BorderStroke(1.dp, OjanthaColors.Emerald.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Connected",
                                        tint = OjanthaColors.Emerald,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = authState.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = OjanthaColors.TextMain,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val details = listOfNotNull(
                                            authState.username?.let { "@$it" },
                                            authState.phoneNumber
                                        ).joinToString(" • ")
                                        if (details.isNotBlank()) {
                                            Text(
                                                text = details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = OjanthaColors.Emerald
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("logout_telegram_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, OjanthaColors.Crimson)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Logout Telegram",
                                tint = OjanthaColors.Crimson
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("LOGOUT SESSION", color = OjanthaColors.Crimson, fontWeight = FontWeight.Bold)
                        }
                    }

                    is TelegramAuthState.Initializing, is TelegramAuthState.WaitPhoneNumber -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = OjanthaColors.Sky,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Handshaking with Telegram servers...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OjanthaColors.TextSub
                            )
                        }
                    }

                    is TelegramAuthState.WaitCode -> {
                        Text(
                            text = "Enter the login code sent to your Telegram app (${authState.phoneHint})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OjanthaColors.Gold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter(Char::isDigit) },
                            label = { Text("Telegram OTP Code") },
                            leadingIcon = {
                                Icon(Icons.Rounded.MarkEmailRead, contentDescription = null)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_otp_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onSubmitCode(otpCode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("verify_otp_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OjanthaColors.Gold,
                                contentColor = Color(0xFF1A1200)
                            )
                        ) {
                            Text("VERIFY CODE", fontWeight = FontWeight.Bold)
                        }
                    }

                    is TelegramAuthState.WaitPassword -> {
                        Text(
                            text = "Telegram 2FA password required" +
                                if (authState.passwordHint.isNotBlank()) " (Hint: ${authState.passwordHint})" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OjanthaColors.Violet
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = promptPassword,
                            onValueChange = { promptPassword = it },
                            label = { Text("Telegram 2FA Cloud Password") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_2fa_prompt_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onSubmitPassword(promptPassword) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("verify_tg_password_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OjanthaColors.Violet,
                                contentColor = OjanthaColors.TextMain
                            )
                        ) {
                            Text("UNLOCK ACCOUNT", fontWeight = FontWeight.Bold)
                        }
                    }

                    is TelegramAuthState.Error -> {
                        Text(
                            text = authState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OjanthaColors.Crimson
                        )
                    }

                    is TelegramAuthState.Disconnected -> {
                        Text(
                            text = "Enter your Telegram API ID, API Hash, and Phone Number below to connect.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OjanthaColors.TextSub
                        )
                    }
                }
            }
        }

        // 2. Telegram API Credentials Form
        item {
            GlassCard {
                SectionHeader(
                    title = "Telegram API Credentials",
                    subtitle = "Obtained from my.telegram.org • Saved locally"
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = apiId,
                    onValueChange = { apiId = it.filter(Char::isDigit) },
                    label = { Text("API ID (Numeric)") },
                    placeholder = { Text("e.g. 35334157") },
                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_api_id_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = apiHash,
                    onValueChange = { apiHash = it },
                    label = { Text("API Hash") },
                    placeholder = { Text("32-character hex hash") },
                    visualTransformation = if (showHash) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showHash = !showHash }) {
                            Icon(
                                imageVector = if (showHash) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle API Hash Visibility"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_api_hash_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (with country code)") },
                    placeholder = { Text("+8801XXXXXXXXX") },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_phone_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = cloudPassword,
                    onValueChange = { cloudPassword = it },
                    label = { Text("Cloud 2FA Password (Optional)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    visualTransformation = if (showCloudPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showCloudPass = !showCloudPass }) {
                            Icon(
                                imageVector = if (showCloudPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Password Visibility"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_cloud_pass_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { onSaveAndConnect(apiId, apiHash, phone, cloudPassword) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("connect_telegram_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OjanthaColors.Gold,
                        contentColor = Color(0xFF1A1200)
                    )
                ) {
                    Text("SAVE & CONNECT TELEGRAM", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
