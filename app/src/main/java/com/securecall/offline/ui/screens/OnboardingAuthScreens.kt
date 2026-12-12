package com.securecall.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.securecall.offline.data.repository.SecureCallRepository
import com.securecall.offline.localization.AppStrings
import com.securecall.offline.model.AppLanguage
import com.securecall.offline.model.UserProfilePrefs
import com.securecall.offline.ui.components.GlowingGradientButton
import com.securecall.offline.ui.components.SecureCallLogoMark
import com.securecall.offline.ui.components.SecureCallWordmark
import com.securecall.offline.ui.theme.BorderSlate
import com.securecall.offline.ui.theme.CardSlate
import com.securecall.offline.ui.theme.CyanPulse
import com.securecall.offline.ui.theme.DangerCrimson
import com.securecall.offline.ui.theme.DeepSpace
import com.securecall.offline.ui.theme.ElectricBlue
import com.securecall.offline.ui.theme.ElevatedSlate
import com.securecall.offline.ui.theme.EncryptedEmerald
import com.securecall.offline.ui.theme.MutedSilver
import com.securecall.offline.ui.theme.NeonPurple
import com.securecall.offline.ui.theme.ObsidianBlack
import com.securecall.offline.ui.theme.PureWhite

@Composable
fun SplashScreen(
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0820), ObsidianBlack, Color(0xFF0B0A1F))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            SecureCallLogoMark(size = 120.dp)
            SecureCallWordmark(fontSize = 38.sp)
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = NeonPurple.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f))
            ) {
                Text(
                    text = strings.offlineBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanPulse,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun LoadingScreen(
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0820), ObsidianBlack, Color(0xFF0D0924))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            SecureCallLogoMark(size = 104.dp)
            SecureCallWordmark(fontSize = 34.sp)
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSilver
            )
            Spacer(modifier = Modifier.height(10.dp))
            CircularProgressIndicator(
                color = NeonPurple,
                trackColor = ElevatedSlate,
                strokeWidth = 4.dp,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = strings.loadingText,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
        }
    }
}

@Composable
fun CreateAccountScreen(
    prefs: UserProfilePrefs,
    strings: AppStrings,
    canNavigateBackToLogin: Boolean,
    onCreateAccount: (fullName: String, phoneNumber: String) -> Unit,
    onNavigateToLogin: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B0A22), ObsidianBlack, ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("create_account_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with optional Back + Language Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canNavigateBackToLogin) {
                    IconButton(onClick = onNavigateToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = PureWhite
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }

                LanguageTogglePill(
                    selected = prefs.language,
                    onSelect = onSelectLanguage
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.35f), ElectricBlue.copy(alpha = 0.35f)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = NeonPurple,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.createAccountTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.createAccountSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(26.dp))

            OutlinedTextField(
                value = fullName,
                onValueChange = {
                    fullName = it
                    errorMessage = null
                },
                label = { Text(strings.fullNameLabel) },
                placeholder = { Text(strings.fullNamePlaceholder) },
                leadingIcon = {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = CyanPulse)
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = authTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_full_name_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    errorMessage = null
                },
                label = { Text(strings.phoneNumberLabel) },
                placeholder = { Text(strings.phoneNumberPlaceholder) },
                leadingIcon = {
                    Icon(Icons.Rounded.Phone, contentDescription = null, tint = NeonPurple)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(18.dp),
                colors = authTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_phone_input")
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DangerCrimson,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            GlowingGradientButton(
                text = strings.createAccountButton,
                onClick = {
                    when {
                        fullName.trim().length < 2 -> errorMessage = strings.invalidNameError
                        !SecureCallRepository.isValidPhoneNumber(phoneNumber) ->
                            errorMessage = strings.invalidPhoneError
                        else -> onCreateAccount(fullName.trim(), phoneNumber.trim())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_account_submit_button")
            )

            if (prefs.hasAccount) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = onNavigateToLogin,
                    modifier = Modifier.testTag("go_to_login_button")
                ) {
                    Text(strings.alreadyHaveAccount, color = CyanPulse)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSlate.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = EncryptedEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.privacyLocalOnlyNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    prefs: UserProfilePrefs,
    strings: AppStrings,
    onLoginSaved: () -> Unit,
    onLoginWithCredentials: (String, String) -> Boolean,
    onNavigateToCreateAccount: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var nameInput by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B0A22), ObsidianBlack, ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("login_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LanguageTogglePill(selected = prefs.language, onSelect = onSelectLanguage)
            }

            Spacer(modifier = Modifier.height(16.dp))
            SecureCallLogoMark(size = 82.dp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.loginTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.loginSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (prefs.hasAccount) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(ElectricBlue, NeonPurple))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = prefs.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = prefs.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = prefs.selfPhoneNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPulse
                                )
                            }
                        }

                        GlowingGradientButton(
                            text = strings.continueAsSavedAccount,
                            onClick = onLoginSaved,
                            modifier = Modifier.testTag("login_saved_profile_button")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    errorMsg = null
                },
                label = { Text(strings.fullNameLabel) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = CyanPulse) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = authTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = phoneInput,
                onValueChange = {
                    phoneInput = it
                    errorMsg = null
                },
                label = { Text(strings.phoneNumberLabel) },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = NeonPurple) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(18.dp),
                colors = authTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMsg.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DangerCrimson,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            GlowingGradientButton(
                text = strings.loginButton,
                onClick = {
                    if (!onLoginWithCredentials(nameInput, phoneInput)) {
                        errorMsg = strings.noSavedAccountFound
                    }
                },
                modifier = Modifier.testTag("login_submit_button")
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onNavigateToCreateAccount,
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("switch_to_create_account_button")
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.switchToCreateAccount, color = PureWhite)
            }
        }
    }
}

@Composable
fun LanguageTogglePill(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = CardSlate,
        border = BorderStroke(1.dp, BorderSlate),
        modifier = modifier
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = selected == lang
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) ElectricBlue else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelect(lang) }
                        .testTag("lang_pill_${lang.code}")
                ) {
                    Text(
                        text = if (lang == AppLanguage.EN) "EN" else "नेपाली",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) PureWhite else MutedSilver,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricBlue,
    unfocusedBorderColor = BorderSlate,
    focusedLabelColor = CyanPulse,
    unfocusedLabelColor = MutedSilver,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedContainerColor = DeepSpace.copy(alpha = 0.85f),
    unfocusedContainerColor = DeepSpace.copy(alpha = 0.65f),
    cursorColor = CyanPulse
)
