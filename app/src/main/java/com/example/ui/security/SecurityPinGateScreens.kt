package com.example.ui.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.KhataWiseApp
import com.example.security.AppSecurityConfig
import com.example.security.AppSecurityLogic
import com.example.security.AppSecurityPreferences
import com.example.security.PinChangeValidationResult
import com.example.security.PinValidationError
import com.example.security.SensitiveArea
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.util.BiometricAuthManager
import com.example.util.PinVerifyResult
import com.example.util.SecurityUtils
import com.example.util.findFragmentActivity
import com.example.util.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Full-screen App Opening PIN gate displayed over the entire app when App Lock is enabled.
 */
@Composable
fun AppOpeningLockScreen(
    shopName: String,
    userName: String,
    config: AppSecurityConfig,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val securityPrefs = remember { AppSecurityPreferences.getInstance(context) }

    // Block back navigation while app is locked
    BackHandler(enabled = true) { }

    val lockedMsgTemplate = tr(
        "Too many failed attempts! Locked for %ds.",
        "बहुत सारे गलत प्रयास! %d सेकंड के लिए लॉक।"
    )
    val incorrectPinMsg = tr("Incorrect App Opening PIN", "गलत ऐप ओपनिंग पिन")
    val bioTitle = tr("Unlock KhataWise", "खातावाइज अनलॉक करें")
    val bioSubtitle = tr("Verify fingerprint to open the app", "ऐप खोलने के लिए फिंगरप्रिंट सत्यापित करें")

    PinLockGateScaffold(
        icon = Icons.Default.Shield,
        badgeLabel = shopName.ifBlank { "KhataWise" },
        title = tr("App Locked", "ऐप लॉक है"),
        subtitle = if (userName.isNotBlank()) {
            tr("Enter App Opening PIN for $userName", "$userName के लिए ऐप ओपनिंग पिन दर्ज करें")
        } else {
            tr("Enter your 4-digit App Opening PIN", "अपना 4-अंकीय ऐप ओपनिंग पिन दर्ज करें")
        },
        hasPinConfigured = config.appLockPinHash.isNotBlank(),
        biometricEnabled = config.appLockBiometricEnabled,
        biometricTitle = bioTitle,
        biometricSubtitle = bioSubtitle,
        applySystemBarInsets = true,
        onBack = null,
        screenTestTag = "app_opening_lock_screen",
        onVerifyPin = { enteredPin ->
            withContext(Dispatchers.Default) {
                securityPrefs.verifyAppPinWithLockout(enteredPin)
            }
        },
        incorrectPinMessage = incorrectPinMsg,
        lockedMessageTemplate = lockedMsgTemplate,
        onSuccess = {
            KhataWiseApp.setAppUnlocked(true)
            onUnlocked()
        }
    )
}

/**
 * Reusable gate for sensitive financial areas (Reports, Suppliers/Purchases, Cashbook).
 * Uses the separate Sensitive / Reports PIN (distinct from App Opening PIN) and optional biometric.
 */
@Composable
fun SensitiveAreaLockGate(
    area: SensitiveArea,
    onBack: (() -> Unit)?,
    actorRole: com.example.model.Role? = com.example.model.Role.ADMINISTRATOR,
    alwaysRequireVerification: Boolean = false,
    onVerified: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val securityPrefs = remember { AppSecurityPreferences.getInstance(context) }
    val config by securityPrefs.configFlow.collectAsState()
    val isSensitiveUnlocked by KhataWiseApp.isSensitiveUnlocked.collectAsState()

    val mustLock = AppSecurityLogic.shouldRequireSensitiveUnlock(
        config = config,
        area = area,
        isSensitiveUnlocked = if (alwaysRequireVerification) false else isSensitiveUnlocked,
        actorRole = actorRole
    )

    if (!mustLock) {
        content()
        return
    }

    val title = when (area) {
        SensitiveArea.REPORTS -> tr("Reports & Profits Locked", "रिपोर्ट और मुनाफा लॉक है")
        SensitiveArea.SUPPLIERS -> tr("Suppliers & Bills Locked", "सप्लायर और बिल लॉक है")
        SensitiveArea.CASHBOOK -> tr("Cashbook Locked", "कैशबुक लॉक है")
        SensitiveArea.STAFF_DEVICES -> tr("Staff, Roles & Devices Locked", "स्टाफ, भूमिकाएँ और डिवाइस लॉक हैं")
        SensitiveArea.RESET_SHOP_DATA -> tr("Reset Shop Data Locked", "दुकान डेटा रीसेट लॉक है")
    }
    val subtitle = when (area) {
        SensitiveArea.REPORTS -> tr(
            "Enter your Reports & Sensitive PIN to view profits, margins, and reports.",
            "मुनाफा, मार्जिन और रिपोर्ट देखने के लिए अपना संवेदनशील पिन दर्ज करें।"
        )
        SensitiveArea.SUPPLIERS -> tr(
            "Enter your Reports & Sensitive PIN to view supplier bills and payables.",
            "सप्लायर बिल और बकाया देखने के लिए अपना संवेदनशील पिन दर्ज करें।"
        )
        SensitiveArea.CASHBOOK -> tr(
            "Enter your Reports & Sensitive PIN to view cashbook entries.",
            "कैशबुक प्रविष्टियाँ देखने के लिए अपना संवेदनशील पिन दर्ज करें।"
        )
        SensitiveArea.STAFF_DEVICES -> tr(
            "Enter your Reports & Sensitive PIN to manage staff, roles, and paired devices.",
            "स्टाफ, भूमिकाएँ और जुड़े डिवाइस प्रबंधित करने के लिए अपना संवेदनशील पिन दर्ज करें।"
        )
        SensitiveArea.RESET_SHOP_DATA -> tr(
            "Enter your Reports & Sensitive PIN before resetting all shop data.",
            "दुकान का सारा डेटा रीसेट करने से पहले अपना संवेदनशील पिन दर्ज करें।"
        )
    }
    val lockedMsgTemplate = tr(
        "Too many failed attempts! Locked for %ds.",
        "बहुत सारे गलत प्रयास! %d सेकंड के लिए लॉक।"
    )
    val incorrectPinMsg = tr(
        "Incorrect Reports & Sensitive PIN",
        "गलत रिपोर्ट व संवेदनशील पिन"
    )
    val bioTitle = tr("Unlock Sensitive Information", "संवेदनशील जानकारी अनलॉक करें")
    val bioSubtitle = tr(
        "Verify fingerprint to open protected business data",
        "सुरक्षित व्यापारिक डेटा खोलने के लिए फिंगरप्रिंट सत्यापित करें"
    )

    PinLockGateScaffold(
        icon = Icons.Default.Lock,
        badgeLabel = tr("Sensitive Information · Separate PIN", "संवेदनशील जानकारी · अलग पिन"),
        title = title,
        subtitle = subtitle,
        hasPinConfigured = config.sensitivePinHash.isNotBlank(),
        biometricEnabled = config.sensitiveBiometricEnabled,
        biometricTitle = bioTitle,
        biometricSubtitle = bioSubtitle,
        applySystemBarInsets = false,
        onBack = onBack,
        screenTestTag = "sensitive_lock_gate_${area.name.lowercase(Locale.ROOT)}",
        onVerifyPin = { enteredPin ->
            withContext(Dispatchers.Default) {
                securityPrefs.verifySensitivePinWithLockout(enteredPin)
            }
        },
        incorrectPinMessage = incorrectPinMsg,
        lockedMessageTemplate = lockedMsgTemplate,
        onSuccess = {
            KhataWiseApp.setSensitiveUnlocked(true)
            onVerified?.invoke()
        }
    )
}

@Composable
private fun PinLockGateScaffold(
    icon: ImageVector,
    badgeLabel: String,
    title: String,
    subtitle: String,
    hasPinConfigured: Boolean,
    biometricEnabled: Boolean,
    biometricTitle: String,
    biometricSubtitle: String,
    applySystemBarInsets: Boolean,
    onBack: (() -> Unit)?,
    screenTestTag: String,
    onVerifyPin: suspend (String) -> PinVerifyResult,
    incorrectPinMessage: String,
    lockedMessageTemplate: String,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fragmentActivity = context.findFragmentActivity()

    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    fun triggerBiometric() {
        if (!biometricEnabled) return
        if (fragmentActivity != null) {
            BiometricAuthManager.authenticate(
                activity = fragmentActivity,
                title = biometricTitle,
                subtitle = biometricSubtitle,
                onSuccess = {
                    errorMessage = null
                    onSuccess()
                },
                onError = { err ->
                    errorMessage = err
                }
            )
        }
    }

    fun submitPin(enteredPin: String) {
        if (!hasPinConfigured || enteredPin.length != 4 || isVerifying) return
        isVerifying = true
        scope.launch {
            try {
                when (val result = onVerifyPin(enteredPin)) {
                    is PinVerifyResult.Success -> {
                        errorMessage = null
                        isVerifying = false
                        onSuccess()
                        return@launch
                    }
                    is PinVerifyResult.LockedOut -> {
                        errorMessage = runCatching {
                            String.format(
                                Locale.getDefault(),
                                lockedMessageTemplate,
                                result.remainingLockoutSeconds
                            )
                        }.getOrElse {
                            "Locked for ${result.remainingLockoutSeconds}s."
                        }
                        delay(180L)
                        pinInput = ""
                    }
                    is PinVerifyResult.Failed -> {
                        errorMessage = incorrectPinMessage
                        delay(180L)
                        pinInput = ""
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                errorMessage = incorrectPinMessage
                pinInput = ""
            } finally {
                isVerifying = false
            }
        }
    }

    fun onDigitTapped(digit: String) {
        if (!hasPinConfigured || isVerifying || pinInput.length >= 4) return
        errorMessage = null
        val updated = pinInput + digit
        pinInput = updated
        if (updated.length == 4) {
            submitPin(updated)
        }
    }

    val containerModifier = Modifier
        .fillMaxSize()
        .background(KwBg)
        .then(
            if (applySystemBarInsets) {
                Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
            } else {
                Modifier
            }
        )
        .testTag(screenTestTag)

    BoxWithConstraints(modifier = containerModifier) {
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
        val emblemSize: Dp = if (compactHeight) 52.dp else 64.dp
        val keyFontSp = if (compactHeight) 21.sp else 24.sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = if (compactHeight) 10.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Bar (Back button or balanced top anchor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    Surface(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("security_gate_back_btn"),
                        shape = RoundedCornerShape(12.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = KwText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Center Header + PIN Dots + Status Line
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(emblemSize)
                        .clip(CircleShape)
                        .background(KwPrimary.copy(alpha = 0.14f))
                        .border(1.5.dp, KwPrimary.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = KwPrimary,
                        modifier = Modifier.size(if (compactHeight) 26.dp else 30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 12.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 10.dp))

                Text(
                    text = title,
                    fontSize = if (compactHeight) 20.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    fontSize = if (compactHeight) 12.5.sp else 13.5.sp,
                    lineHeight = if (compactHeight) 17.sp else 19.sp,
                    color = KwTextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                if (hasPinConfigured) {
                    Spacer(modifier = Modifier.height(if (compactHeight) 14.dp else 20.dp))

                    // 4 PIN Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until 4) {
                            val filled = i < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) KwPrimary else Color.Transparent)
                                    .border(
                                        2.dp,
                                        if (errorMessage != null) KwOverdue else KwPrimary,
                                        CircleShape
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                isVerifying -> tr("Verifying PIN...", "पिन की जांच हो रही है...")
                                errorMessage != null -> errorMessage!!
                                else -> tr("Enter 4-digit PIN", "4-अंकीय पिन दर्ज करें")
                            },
                            fontSize = 13.sp,
                            fontWeight = if (errorMessage != null) FontWeight.Bold else FontWeight.Medium,
                            color = if (errorMessage != null) KwOverdue else KwTextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("security_gate_status_text")
                        )
                    }
                }
            }

            // 3. Bottom Keypad (or Biometric-only Action)
            if (hasPinConfigured) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                Column(
                    modifier = Modifier.padding(bottom = if (compactHeight) 4.dp else 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    rows.forEach { rowDigits ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(colGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowDigits.forEach { digit ->
                                SecurityKeyCircle(
                                    size = keySize,
                                    onClick = { onDigitTapped(digit) },
                                    testTag = "security_pin_key_$digit"
                                ) {
                                    Text(
                                        text = digit,
                                        fontSize = keyFontSp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )
                                }
                            }
                        }
                    }

                    // Bottom row: Optional Biometric | 0 | Backspace
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(colGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (biometricEnabled) {
                            SecurityKeyCircle(
                                size = keySize,
                                onClick = { triggerBiometric() },
                                testTag = "security_pin_biometric_btn"
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Fingerprint Unlock",
                                    tint = KwPrimary,
                                    modifier = Modifier.size(if (compactHeight) 24.dp else 28.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(keySize))
                        }

                        SecurityKeyCircle(
                            size = keySize,
                            onClick = { onDigitTapped("0") },
                            testTag = "security_pin_key_0"
                        ) {
                            Text(
                                text = "0",
                                fontSize = keyFontSp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                        }

                        SecurityKeyCircle(
                            size = keySize,
                            onClick = {
                                if (pinInput.isNotEmpty() && !isVerifying) {
                                    errorMessage = null
                                    pinInput = pinInput.dropLast(1)
                                }
                            },
                            testTag = "security_pin_backspace"
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                contentDescription = "Backspace",
                                tint = KwTextSecondary,
                                modifier = Modifier.size(if (compactHeight) 21.dp else 24.dp)
                            )
                        }
                    }
                }
            } else if (biometricEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwOverdue,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = { triggerBiometric() },
                        colors = ButtonDefaults.buttonColors(containerColor = KwPrimary, contentColor = KwOnPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("security_biometric_only_btn")
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(tr("Unlock with Fingerprint", "फिंगरप्रिंट से अनलॉक करें"), fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SecurityKeyCircle(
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
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/**
 * Maps [PinValidationError] into a concise localized user-facing message.
 */
@Composable
fun pinValidationErrorMessage(error: PinValidationError): String {
    return when (error) {
        PinValidationError.INVALID_FORMAT -> tr(
            "Please enter a valid 4-digit PIN.",
            "कृपया 4 अंकों का मान्य पिन दर्ज करें।"
        )
        PinValidationError.CURRENT_PIN_REQUIRED -> tr(
            "Please enter your current (last) 4-digit PIN first.",
            "कृपया पहले अपना वर्तमान (पिछला) 4-अंकीय पिन दर्ज करें।"
        )
        PinValidationError.CURRENT_PIN_INCORRECT -> tr(
            "Current (last) PIN is incorrect.",
            "वर्तमान (पिछला) पिन गलत है।"
        )
        PinValidationError.SAME_AS_OTHER_PIN -> tr(
            "App Opening PIN and Reports / Sensitive PIN cannot be the same.",
            "ऐप ओपनिंग पिन और रिपोर्ट / संवेदनशील पिन एक जैसे नहीं हो सकते।"
        )
        PinValidationError.CONFIRMATION_MISMATCH -> tr(
            "New PIN and Confirm PIN do not match.",
            "नया पिन और कन्फर्म पिन मेल नहीं खाते।"
        )
        PinValidationError.UNAUTHORIZED_RESET -> tr(
            "Only Admin can reset another member's PIN without the old PIN.",
            "केवल एडमिन ही पुराने पिन के बिना दूसरे सदस्य का पिन रीसेट कर सकता है।"
        )
    }
}

/**
 * Dialog for setting or updating a 4-digit PIN with mandatory Last PIN check when one already exists.
 */
@Composable
fun SecurityPinChangeDialog(
    title: String,
    subtitle: String,
    requireCurrentPin: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (currentPin: String, newPin: String, confirmPin: String) -> PinChangeValidationResult
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<PinValidationError?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val errorText = validationError?.let { pinValidationErrorMessage(it) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KwPrimary,
        unfocusedBorderColor = KwBorder,
        focusedTextColor = KwText,
        unfocusedTextColor = KwText,
        focusedLabelColor = KwPrimary,
        unfocusedLabelColor = KwTextSecondary
    )

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = KwCard,
        titleContentColor = KwText,
        textContentColor = KwTextSecondary,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = KwText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = subtitle, fontSize = 13.sp, color = KwTextSecondary)

                if (requireCurrentPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = {
                            currentPin = SecurityUtils.normalizePinDigits(it).take(4)
                            validationError = null
                        },
                        label = { Text(tr("Current (Last) 4-digit PIN", "वर्तमान (पिछला) 4-अंकीय पिन")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_dialog_current_input")
                    )
                }

                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = SecurityUtils.normalizePinDigits(it).take(4)
                        validationError = null
                    },
                    label = { Text(tr("New 4-digit PIN", "नया 4-अंकीय पिन")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_new_input")
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = SecurityUtils.normalizePinDigits(it).take(4)
                        validationError = null
                    },
                    label = { Text(tr("Confirm new 4-digit PIN", "नए 4-अंकीय पिन की पुष्टि करें")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_confirm_input")
                )

                if (errorText != null) {
                    Surface(
                        color = KwOverdue.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KwOverdue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwOverdue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch {
                        try {
                            val result = onSubmit(currentPin, newPin, confirmPin)
                            isSaving = false
                            when (result) {
                                is PinChangeValidationResult.Valid -> onDismiss()
                                is PinChangeValidationResult.Error -> validationError = result.reason
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            isSaving = false
                            validationError = PinValidationError.INVALID_FORMAT
                        }
                    }
                },
                enabled = !isSaving &&
                    newPin.length == 4 &&
                    confirmPin.length == 4 &&
                    (!requireCurrentPin || currentPin.length == 4),
                colors = ButtonDefaults.buttonColors(containerColor = KwPrimary, contentColor = KwOnPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("pin_dialog_submit_btn")
            ) {
                Text(
                    text = if (requireCurrentPin) tr("Update PIN", "पिन अपडेट करें") else tr("Set PIN", "पिन सेट करें"),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isSaving) onDismiss() }) {
                Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
            }
        }
    )
}

/**
 * Dialog requiring the current PIN before disabling an active security lock.
 */
@Composable
fun VerifyCurrentPinDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onVerify: suspend (pin: String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    var isIncorrect by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KwPrimary,
        unfocusedBorderColor = KwBorder,
        focusedTextColor = KwText,
        unfocusedTextColor = KwText,
        focusedLabelColor = KwPrimary,
        unfocusedLabelColor = KwTextSecondary
    )

    AlertDialog(
        onDismissRequest = { if (!isChecking) onDismiss() },
        containerColor = KwCard,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = KwText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = subtitle, fontSize = 13.sp, color = KwTextSecondary)
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = SecurityUtils.normalizePinDigits(it).take(4)
                        isIncorrect = false
                    },
                    label = { Text(tr("Current 4-digit PIN", "वर्तमान 4-अंकीय पिन")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isIncorrect) {
                    Text(
                        text = tr("Incorrect PIN. Please try again.", "गलत पिन। कृपया पुनः प्रयास करें।"),
                        color = KwOverdue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isChecking || pinInput.length != 4) return@Button
                    isChecking = true
                    scope.launch {
                        try {
                            val ok = onVerify(pinInput)
                            isChecking = false
                            if (ok) {
                                onDismiss()
                            } else {
                                isIncorrect = true
                                pinInput = ""
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            isChecking = false
                            isIncorrect = true
                            pinInput = ""
                        }
                    }
                },
                enabled = !isChecking && pinInput.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = KwPrimary, contentColor = KwOnPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(tr("Verify", "सत्यापित करें"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isChecking) onDismiss() }) {
                Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
            }
        }
    )
}
