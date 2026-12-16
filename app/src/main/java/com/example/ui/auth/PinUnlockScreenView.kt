package com.example.ui.auth

import com.example.ui.theme.KwSurface
import com.example.ui.theme.kw
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Role
import com.example.model.User
import com.example.util.BiometricAuthManager
import com.example.util.SecurityUtils
import com.example.util.findFragmentActivity
import com.example.util.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal val LoginBrandGreen: Color get() = kw(0xFF0E6F43)
internal val LoginMintTop: Color get() = kw(0xFFE9F6F0)
internal val LoginPageBg: Color get() = com.example.ui.theme.KwBg
internal val LoginNavyText: Color get() = kw(0xFF0F172A)
internal val LoginSubtleText: Color get() = kw(0xFF525866)
internal val LoginCardBorder: Color get() = kw(0xFFE2E8F0)
internal val LoginNavyAvatarBg: Color get() = Color(0xFF14305E)
internal val LoginSoftBadgeBg: Color get() = kw(0xFFE8ECF4)

@Composable
internal fun PinUnlockFullScreen(
    repository: CattleFeedRepository,
    users: List<User>,
    shopName: String,
    onUnlockSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fragmentActivity = context.findFragmentActivity()

    BackHandler { onDismiss() }

    val activeSelectableUsers = remember(users) { users.filter { !it.isDeleted && it.isActive } }
    var selectedUser by remember(activeSelectableUsers) {
        mutableStateOf(activeSelectableUsers.firstOrNull())
    }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    val displayUserName = selectedUser?.name?.takeIf { it.isNotBlank() } ?: tr("User", "उपयोगकर्ता")
    val firstName = remember(displayUserName) {
        displayUserName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { displayUserName } ?: displayUserName
    }
    val userInitials = remember(displayUserName) {
        computeInitials(displayUserName, fallback = "U")
    }
    val roleLabel = when (selectedUser?.role) {
        Role.ADMINISTRATOR -> tr("Admin", "एडमिन")
        Role.MANAGER -> tr("Manager", "मैनेजर")
        else -> tr("Cashier", "कैशियर")
    }
    val resolvedShopName = shopName.takeIf { it.isNotBlank() } ?: "KhataWise Store"

    val lockedMsgTemplate = tr(
        "Too many failed attempts! Locked for %ds.",
        "बहुत सारे गलत प्रयास! %d सेकंड के लिए लॉक।"
    )
    val incorrectPinMsg = tr("Incorrect PIN. Please try again.", "गलत पिन। कृपया पुनः प्रयास करें।")
    val forgotPinToastMsg = tr(
        "Please ask your shop admin to reset your PIN in Staff & Devices, or sign in with Google.",
        "कृपया अपने दुकान एडमिन से स्टाफ और डिवाइस में अपना पिन रीसेट करने के लिए कहें, या Google से साइन इन करें।"
    )
    val biometricTitle = tr("Unlock KhataWise Register", "खातावाइज रजिस्टर अनलॉक करें")
    val biometricSubtitle = tr(
        "Use Fingerprint or Face Unlock to open your shop register",
        "अपना दुकान रजिस्टर खोलने के लिए फिंगरप्रिंट या फेस अनलॉक का उपयोग करें"
    )
    val deactivatedUserMsg = tr(
        "This account is deactivated. Contact your shop admin.",
        "यह खाता निष्क्रिय है। कृपया दुकान एडमिन से संपर्क करें।"
    )

    fun verifyPinNow(enteredPin: String) {
        if (isVerifying || enteredPin.length < 4) return
        isVerifying = true
        scope.launch {
            try {
                val activeUsers = repository.getActiveUsersList().filter { !it.isDeleted && it.isActive }
                val primaryTarget = selectedUser?.let { sel -> activeUsers.firstOrNull { it.id == sel.id } }
                    ?: activeUsers.firstOrNull()
                if (primaryTarget == null) {
                    pinError = deactivatedUserMsg
                    pinInput = ""
                    return@launch
                }
                val deviceLockoutKey = "device_pin_unlock"
                val userLockoutKey = primaryTarget.id

                if (SecurityUtils.isPinLockedOut(deviceLockoutKey) || SecurityUtils.isPinLockedOut(userLockoutKey)) {
                    val remSec = maxOf(
                        SecurityUtils.getRemainingLockoutSeconds(deviceLockoutKey),
                        SecurityUtils.getRemainingLockoutSeconds(userLockoutKey)
                    )
                    pinError = runCatching {
                        String.format(Locale.getDefault(), lockedMsgTemplate, remSec)
                    }.getOrElse { "Locked for ${remSec}s." }
                    pinInput = ""
                    return@launch
                }

                // Offload 120,000-iteration PBKDF2 to Dispatchers.Default
                val matchedUser: User? = withContext(Dispatchers.Default) {
                    if (primaryTarget.isActive && !primaryTarget.isDeleted &&
                        primaryTarget.pinHash.isNotBlank() &&
                        SecurityUtils.verifyPin(enteredPin, primaryTarget.pinHash)
                    ) {
                        primaryTarget
                    } else {
                        null
                    }
                }

                if (matchedUser != null) {
                    withContext(Dispatchers.IO + NonCancellable) {
                        SecurityUtils.resetLockout(deviceLockoutKey, context)
                        SecurityUtils.resetLockout(userLockoutKey, context)
                        SecurityUtils.resetLockout(matchedUser.id, context)
                        repository.setActiveUser(matchedUser.id)
                    }
                    isVerifying = false
                    onUnlockSuccess()
                    return@launch
                } else {
                    val deviceRes = SecurityUtils.recordFailedPinAttempt(
                        userId = deviceLockoutKey,
                        context = context
                    )
                    val userRes = if (userLockoutKey != deviceLockoutKey) {
                        SecurityUtils.recordFailedPinAttempt(
                            userId = userLockoutKey,
                            context = context
                        )
                    } else {
                        deviceRes
                    }
                    val locked = deviceRes.isLockedOut || userRes.isLockedOut
                    val remSec = maxOf(deviceRes.remainingLockoutSeconds, userRes.remainingLockoutSeconds)
                    pinError = if (locked) {
                        runCatching {
                            String.format(Locale.getDefault(), lockedMsgTemplate, remSec)
                        }.getOrElse { "Locked for ${remSec}s." }
                    } else {
                        incorrectPinMsg
                    }
                    delay(180L)
                    pinInput = ""
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                pinError = incorrectPinMsg
                pinInput = ""
            } finally {
                isVerifying = false
            }
        }
    }

    fun onDigitTapped(digit: String) {
        if (isVerifying || pinInput.length >= 4) return
        pinError = null
        val updated = pinInput + digit
        pinInput = updated
        if (updated.length == 4) {
            verifyPinNow(updated)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to LoginMintTop,
                        0.34f to LoginMintTop,
                        0.38f to LoginPageBg,
                        1.0f to LoginPageBg
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Hidden BasicTextField to maintain compatibility with any test targeting "offline_pin_input"
        BasicTextField(
            value = pinInput,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
            onValueChange = { input ->
                if (!isVerifying) {
                    val digits = input.filter { it.isDigit() }.take(4)
                    pinInput = digits
                    pinError = null
                    if (digits.length == 4) {
                        verifyPinNow(digits)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .testTag("offline_pin_input")
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val compactHeight = maxHeight < 640.dp
            val mediumHeight = maxHeight < 720.dp
            val keySize: Dp = when {
                compactHeight -> 56.dp
                mediumHeight -> 64.dp
                else -> 70.dp
            }
            val rowGap: Dp = when {
                compactHeight -> 8.dp
                mediumHeight -> 12.dp
                else -> 14.dp
            }
            val colGap: Dp = if (maxWidth < 350.dp) 18.dp else 24.dp
            val avatarSize: Dp = if (compactHeight) 56.dp else 68.dp
            val keyFontSp = if (compactHeight) 22.sp else 25.sp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = if (compactHeight) 10.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Row with Back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("pin_unlock_back_btn"),
                        shape = RoundedCornerShape(12.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, LoginCardBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = LoginNavyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 2. Center Profile + PIN Dots + Status
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(kw(0xFFE1E8F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userInitials,
                            fontSize = if (compactHeight) 20.sp else 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = LoginNavyAvatarBg
                        )
                    }

                    Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 12.dp))

                    Text(
                        text = tr("Welcome back, $firstName", "वापसी पर स्वागत है, $firstName"),
                        fontSize = if (compactHeight) 20.sp else 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = LoginNavyText,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = LoginSoftBadgeBg
                        ) {
                            Text(
                                text = roleLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = LoginNavyText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "  ·  $resolvedShopName",
                            fontSize = 13.sp,
                            color = LoginSubtleText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (activeSelectableUsers.size > 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            activeSelectableUsers.forEach { candidate ->
                                val isChosen = candidate.id == selectedUser?.id
                                Surface(
                                    onClick = {
                                        selectedUser = candidate
                                        pinInput = ""
                                        pinError = null
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isChosen) LoginBrandGreen else KwSurface,
                                    border = BorderStroke(1.dp, if (isChosen) LoginBrandGreen else LoginCardBorder)
                                ) {
                                    Text(
                                        text = candidate.name.ifBlank { "User" },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChosen) Color.White else LoginNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (compactHeight) 14.dp else 18.dp))

                    // 4 PIN Dots Indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until 4) {
                            val isFilled = i < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isFilled) LoginBrandGreen else Color.Transparent)
                                    .border(
                                        width = 2.dp,
                                        color = LoginBrandGreen,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                isVerifying -> tr("Verifying PIN...", "पिन की जांच हो रही है...")
                                pinError != null -> pinError!!
                                else -> tr("Enter your 4-digit PIN", "अपना 4-अंकीय पिन दर्ज करें")
                            },
                            fontSize = 13.sp,
                            color = if (pinError != null) kw(0xFFDC2626) else LoginSubtleText,
                            fontWeight = if (pinError != null) FontWeight.Bold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3. Keypad + Footer
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 12.dp)
                ) {
                    val digitRows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9")
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(rowGap)
                    ) {
                        digitRows.forEach { rowDigits ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(colGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowDigits.forEach { digit ->
                                    PinKeypadCircleButton(
                                        size = keySize,
                                        onClick = { onDigitTapped(digit) },
                                        testTag = "pin_key_$digit"
                                    ) {
                                        Text(
                                            text = digit,
                                            fontSize = keyFontSp,
                                            fontWeight = FontWeight.Bold,
                                            color = LoginNavyText
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Row: Biometric | 0 | Backspace
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(colGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PinKeypadCircleButton(
                                size = keySize,
                                onClick = {
                                    if (fragmentActivity != null) {
                                        val deviceLockoutKey = "device_pin_unlock"
                                        val userLockoutKey = selectedUser?.id ?: deviceLockoutKey
                                        if (SecurityUtils.isPinLockedOut(deviceLockoutKey) || SecurityUtils.isPinLockedOut(userLockoutKey)) {
                                            val remSec = maxOf(
                                                SecurityUtils.getRemainingLockoutSeconds(deviceLockoutKey),
                                                SecurityUtils.getRemainingLockoutSeconds(userLockoutKey)
                                            )
                                            pinError = runCatching {
                                                String.format(Locale.getDefault(), lockedMsgTemplate, remSec)
                                            }.getOrElse { "Locked for ${remSec}s." }
                                        } else {
                                            BiometricAuthManager.authenticate(
                                                activity = fragmentActivity,
                                                title = biometricTitle,
                                                subtitle = biometricSubtitle,
                                                onSuccess = {
                                                    scope.launch {
                                                        try {
                                                            val liveActive = repository.getActiveUsersList().filter { !it.isDeleted && it.isActive }
                                                            val target = selectedUser?.let { sel -> liveActive.firstOrNull { it.id == sel.id } }
                                                                ?: liveActive.firstOrNull()
                                                            if (target == null) {
                                                                pinError = "This account is deactivated. Contact your shop admin."
                                                                return@launch
                                                            }
                                                            if (SecurityUtils.isPinLockedOut(deviceLockoutKey) || SecurityUtils.isPinLockedOut(target.id)) {
                                                                val remSec = maxOf(
                                                                    SecurityUtils.getRemainingLockoutSeconds(deviceLockoutKey),
                                                                    SecurityUtils.getRemainingLockoutSeconds(target.id)
                                                                )
                                                                pinError = runCatching {
                                                                    String.format(Locale.getDefault(), lockedMsgTemplate, remSec)
                                                                }.getOrElse { "Locked for ${remSec}s." }
                                                                return@launch
                                                            }
                                                            withContext(Dispatchers.IO + NonCancellable) {
                                                                repository.setActiveUser(target.id)
                                                            }
                                                            onUnlockSuccess()
                                                        } catch (_: Throwable) {}
                                                    }
                                                },
                                                onError = { err ->
                                                    pinError = err
                                                }
                                            )
                                        }
                                    }
                                },
                                testTag = "biometric_unlock_btn"
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Biometric Unlock",
                                    tint = LoginBrandGreen,
                                    modifier = Modifier.size(if (compactHeight) 24.dp else 28.dp)
                                )
                            }

                            PinKeypadCircleButton(
                                size = keySize,
                                onClick = { onDigitTapped("0") },
                                testTag = "pin_key_0"
                            ) {
                                Text(
                                    text = "0",
                                    fontSize = keyFontSp,
                                    fontWeight = FontWeight.Bold,
                                    color = LoginNavyText
                                )
                            }

                            PinKeypadCircleButton(
                                size = keySize,
                                onClick = {
                                    if (pinInput.isNotEmpty() && !isVerifying) {
                                        pinError = null
                                        pinInput = pinInput.dropLast(1)
                                    }
                                },
                                testTag = "pin_key_backspace"
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "Backspace",
                                    tint = kw(0xFF475569),
                                    modifier = Modifier.size(if (compactHeight) 21.dp else 24.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = tr(
                            "Forgot PIN? Ask your admin to reset it",
                            "पिन भूल गए? इसे रीसेट करने के लिए अपने एडमिन से कहें"
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LoginBrandGreen,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Toast.makeText(context, forgotPinToastMsg, Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("forgot_pin_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeypadCircleButton(
    size: Dp,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .testTag(testTag),
        shape = CircleShape,
        color = KwSurface,
        border = BorderStroke(1.dp, kw(0xFFE5E7EB)),
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

internal fun computeInitials(name: String, fallback: String = "SK"): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.getDefault())
        parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase(Locale.getDefault())
        parts.size == 1 -> parts[0].uppercase(Locale.getDefault())
        else -> fallback
    }
}
