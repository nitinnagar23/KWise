package com.example.ui.upi

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwThemeState
import com.example.ui.theme.KwTokens
import com.example.upi.ActiveUpiResolution
import com.example.upi.EmptyAmountQrCard
import com.example.upi.FramedUpiQrCard
import com.example.upi.PoweredByUpiNpciFooter
import com.example.upi.SavedUpiAccount
import com.example.upi.UpiAmountValidation
import com.example.upi.UpiAppsTrustStrip
import com.example.upi.UpiDevicePrefs
import com.example.upi.UpiQrLogic
import com.example.upi.UpiQrRenderer
import com.example.util.tr
import java.math.BigDecimal
import java.util.UUID

private val QrForestGreen = Color(0xFF146B43)
private val QrForestGreenText = Color(0xFF11613E)
private val QrSoftMintFill = Color(0xFFEAF6F0)
private val QrSoftMintBorder = Color(0xFF9ACBB5)
private val QrSetAmountOuterRing = Color(0xFFE3F0EA)
private val QrSetAmountInnerBorder = Color(0xFFC5DDD3)
private val QrCardBorderLight = Color(0xFFEAEEEC)

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun copyUpiIdToClipboard(context: Context, upiId: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
        Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun qrAmbientBackgroundBrush(): Brush {
    return if (KwThemeState.isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF0E1412),
                Color(0xFF0F1B16),
                Color(0xFF0C100E)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 1600f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFBF7F1),
                Color(0xFFEAF5F0),
                Color(0xFFF8FBF9)
            ),
            start = Offset(0f, 0f),
            end = Offset(1100f, 1200f)
        )
    }
}

/**
 * Full-screen Dialog host that lets Android's WindowManager fit the Dialog window strictly
 * between the system status bar and navigation bar (`decorFitsSystemWindows = true`),
 * with matching status/nav bar colors and icon contrast so header & footer never collide
 * with system bars on any OEM.
 */
@Composable
private fun FullScreenDialogSafeContainer(
    modifier: Modifier = Modifier,
    useAmbientWash: Boolean = true,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val isDark = KwThemeState.isDark
    val statusBarColor = if (isDark) Color(0xFF0E1412) else Color(0xFFFDFEFE)
    val navBarColor = if (isDark) Color(0xFF141A17) else Color(0xFFFFFFFF)

    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        if (dialogWindow != null) {
            runCatching {
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, true)
                dialogWindow.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                dialogWindow.setGravity(Gravity.FILL)
                dialogWindow.setDimAmount(0f)
                dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                dialogWindow.setBackgroundDrawable(ColorDrawable(navBarColor.toArgb()))
                @Suppress("DEPRECATION")
                dialogWindow.statusBarColor = statusBarColor.toArgb()
                @Suppress("DEPRECATION")
                dialogWindow.navigationBarColor = navBarColor.toArgb()
                val controller = WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val bgBrush = qrAmbientBackgroundBrush()
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (useAmbientWash) Modifier.background(bgBrush)
                else Modifier.background(KwBg)
            )
    ) {
        content()
    }
}

/**
 * Intentionally a no-op: screen brightness must remain at the user's current level
 * when showing QR codes (never force-brighten the display).
 */
@Composable
fun UpiBrightnessBoostEffect(@Suppress("UNUSED_PARAMETER") active: Boolean) {
    // Deliberately disabled per user preference.
}

/**
 * Elevated white rounded square back button used on QR Code and Set Amount headers.
 */
@Composable
private fun QrHeaderBackButton(
    onClick: () -> Unit,
    testTagValue: String,
    modifier: Modifier = Modifier
) {
    val isDark = KwThemeState.isDark
    Surface(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTagValue),
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) KwRaised else Color.White,
        border = BorderStroke(1.dp, if (isDark) KwBorder else Color(0xFFE7ECE9)),
        shadowElevation = if (isDark) 0.dp else 2.dp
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

/**
 * Custom circular ₹ + plus icon matching the "Set amount" pill button aesthetic.
 */
@Composable
private fun SetAmountRupeeBadgeIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 1.5.dp.toPx()
            val r = size.minDimension * 0.43f
            drawArc(
                color = tint,
                startAngle = 15f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val px = size.width * 0.77f
            val py = size.height * 0.25f
            val arm = size.width * 0.12f
            drawLine(
                color = tint,
                start = Offset(px - arm, py),
                end = Offset(px + arm, py),
                strokeWidth = stroke * 0.9f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(px, py - arm),
                end = Offset(px, py + arm),
                strokeWidth = stroke * 0.9f,
                cap = StrokeCap.Round
            )
        }
        Text(
            text = "₹",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = tint
        )
    }
}

/**
 * Clean Account Card shown under the QR code (no "Mine" chip):
 * - Bold Payee name + UPI ID with one-tap copy icon
 * - Forest green "Change >" action
 * - Hairline divider + authentic UPI / BHIM / GPay / PhonePe / Paytm vector strip
 */
@Composable
private fun UpiQrAccountDetailCard(
    account: SavedUpiAccount,
    onChangeClick: () -> Unit,
    onCopyUpiClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = KwThemeState.isDark
    val displayName = remember(account.payeeName, account.label) {
        account.payeeName.trim().ifBlank { account.label }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) KwCard else Color.White,
        border = BorderStroke(1.dp, if (isDark) KwBorder else QrCardBorderLight),
        shadowElevation = if (isDark) 0.dp else 5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCopyUpiClick() }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = account.upiId,
                            fontSize = 13.5.sp,
                            color = KwTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy UPI ID",
                            tint = KwTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onChangeClick() }
                        .defaultMinSize(minHeight = 40.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("upi_change_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = tr("Change", "बदलें"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) KwPrimary else QrForestGreenText
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (isDark) KwPrimary else QrForestGreenText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(
                color = if (isDark) KwBorder else Color(0xFFEDF2EF),
                thickness = 1.dp
            )

            UpiAppsTrustStrip(
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Compact UPI row displaying active account label, UPI ID, payee name, and a 44 dp Change button.
 * Used inline inside Billing & Collect Payment forms.
 */
@Composable
fun UpiSelectedAccountRow(
    account: SavedUpiAccount,
    onChangeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = account.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.upiId,
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (account.payeeName.isNotBlank()) {
                    Text(
                        text = account.payeeName,
                        fontSize = 13.sp,
                        color = KwTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            TextButton(
                onClick = onChangeClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                    .testTag("upi_change_btn"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Change",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwPrimary
                )
            }
        }
    }
}

/**
 * Inline Online Payment UPI Card shown inside Billing & Collect Payment screens.
 */
@Composable
fun OnlineUpiPaymentSection(
    accounts: List<SavedUpiAccount>,
    selectedAccount: SavedUpiAccount?,
    needsDeviceDefaultSelection: Boolean,
    amount: BigDecimal,
    onChangeUpiClick: () -> Unit,
    onAddUpiClick: () -> Unit,
    onShowQrClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val amountState = remember(amount) { UpiQrLogic.validateUpiAmount(amount) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (accounts.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add a UPI ID to show a QR.",
                        fontSize = 14.sp,
                        color = KwTextSecondary
                    )
                    Button(
                        onClick = onAddUpiClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("inline_add_upi_btn"),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KwPrimary,
                            contentColor = KwOnPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add UPI ID",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            if (selectedAccount != null) {
                UpiSelectedAccountRow(
                    account = selectedAccount,
                    onChangeClick = onChangeUpiClick
                )
            } else if (needsDeviceDefaultSelection) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp))
                        .clickable { onChangeUpiClick() },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorderStrong)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Choose default UPI ID",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwText
                            )
                            Text(
                                text = "Select which UPI ID this device uses for QRs",
                                fontSize = 13.sp,
                                color = KwTextSecondary
                            )
                        }
                        Text(
                            text = "Choose",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwPrimary
                        )
                    }
                }
            }

            if (amountState == UpiAmountValidation.TOO_HIGH) {
                Text(
                    text = UpiQrLogic.AMOUNT_TOO_HIGH_ERROR,
                    fontSize = 13.sp,
                    color = KwOverdue,
                    fontWeight = FontWeight.Medium
                )
            }

            val buttonLabel = if (amountState == UpiAmountValidation.VALID) {
                "Show QR · ${UpiQrLogic.formatIndianAmountDisplay(amount)}"
            } else {
                "Show QR"
            }

            Button(
                onClick = onShowQrClick,
                enabled = amountState == UpiAmountValidation.VALID,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                    .testTag("show_upi_qr_btn"),
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KwPrimary,
                    contentColor = KwOnPrimary,
                    disabledContainerColor = KwPrimary.copy(alpha = KwTokens.DISABLED_ALPHA),
                    disabledContentColor = KwOnPrimary.copy(alpha = 0.7f)
                )
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/**
 * First-class in-tree full-screen "Scan to pay" QR screen (used from Billing Online / Payer split
 * & Collect payment).
 *
 * - Renders directly inside MainActivity's edge-to-edge Scaffold (NO Dialog window), so it
 *   always respects both Status Bar and Navigation Bar cleanly on every Android version & OEM.
 * - Fits cleanly in a single screen (no scroll needed) and keeps screen brightness unchanged.
 * - Pressing Back / leaving saves NOTHING.
 * - Pressing "Payment received" invokes [onPaymentReceived] to save payment as Online.
 */
@Composable
fun ScanToPayQrScreen(
    subtitle: String,
    amount: BigDecimal,
    accounts: List<SavedUpiAccount>,
    initialAccountId: String?,
    defaultPayeeNameHint: String,
    onSaveAccounts: (List<SavedUpiAccount>, newDeviceDefaultId: String?) -> Unit,
    onPaymentReceived: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = KwThemeState.isDark
    var deviceDefaultId by remember(context, accounts) {
        mutableStateOf(UpiDevicePrefs.getDefaultUpiAccountId(context))
    }
    var qrAccountIdOverride by remember(initialAccountId) { mutableStateOf(initialAccountId) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickerIsSettingDefault by remember { mutableStateOf(false) }
    var showAddUpiForm by remember { mutableStateOf(false) }

    BackHandler {
        if (showAddUpiForm) {
            showAddUpiForm = false
        } else {
            onDismiss()
        }
    }

    val resolution = remember(accounts, deviceDefaultId) {
        UpiQrLogic.resolveDeviceActiveUpiAccount(accounts, deviceDefaultId)
    }

    val activeAccount: SavedUpiAccount? = remember(accounts, qrAccountIdOverride, resolution) {
        val overrideMatch = qrAccountIdOverride?.let { id -> accounts.firstOrNull { it.id == id } }
        overrideMatch ?: (resolution as? ActiveUpiResolution.Ready)?.account
    }

    LaunchedEffect(resolution, qrAccountIdOverride) {
        if (qrAccountIdOverride == null && resolution is ActiveUpiResolution.NeedsDeviceDefaultSelection) {
            pickerIsSettingDefault = true
            showAccountPicker = true
        }
    }

    val amountState = remember(amount) { UpiQrLogic.validateUpiAmount(amount) }
    val upiLink = remember(activeAccount, amount, amountState) {
        if (activeAccount != null && amountState == UpiAmountValidation.VALID) {
            runCatching {
                UpiQrLogic.buildUpiPaymentLink(
                    upiId = activeAccount.upiId,
                    payeeName = activeAccount.payeeName,
                    amount = amount
                )
            }.getOrNull()
        } else null
    }

    val bgBrush = qrAmbientBackgroundBrush()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!showAddUpiForm) Modifier.background(bgBrush)
                else Modifier.background(KwBg)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        if (showAddUpiForm) {
                AddOrEditUpiIdScreen(
                    existingAccounts = accounts,
                    editingAccount = null,
                    isCurrentlyDefault = false,
                    defaultPayeeNameHint = defaultPayeeNameHint,
                    onSave = { label, upiId, payeeName, makeDefault ->
                        val result = UpiQrLogic.saveUpiAccount(
                            accounts = accounts,
                            currentDefaultId = deviceDefaultId,
                            editingId = null,
                            label = label,
                            upiId = upiId,
                            payeeName = payeeName,
                            makeDefault = makeDefault,
                            nowMillis = System.currentTimeMillis(),
                            newId = "upi_${UUID.randomUUID().toString().take(8)}"
                        )
                        UpiDevicePrefs.setDefaultUpiAccountId(context, result.deviceDefaultId)
                        deviceDefaultId = result.deviceDefaultId
                        qrAccountIdOverride = result.affectedAccount?.id
                        onSaveAccounts(result.accounts, result.deviceDefaultId)
                        showAddUpiForm = false
                    },
                    onBack = { showAddUpiForm = false }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) KwCard else Color(0xFFFDFEFE))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QrHeaderBackButton(
                                onClick = onDismiss,
                                testTagValue = "scan_to_pay_back_btn"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Scan to pay", "भुगतान के लिए स्कैन करें"),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwText
                                )
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = if (isDark) KwBorder else Color(0xFFE7ECE9), thickness = 1.dp)
                    }

                    // Single-screen responsive body (no scroll needed)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        val qrCardWidth = minOf(
                            maxWidth - 28.dp,
                            (maxHeight - 210.dp).coerceAtLeast(180.dp)
                        ).coerceIn(180.dp, 280.dp)

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Compact fixed-amount pill
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isDark) KwRaised else Color.White,
                                border = BorderStroke(1.dp, if (isDark) KwBorder else QrSetAmountInnerBorder),
                                shadowElevation = if (isDark) 0.dp else 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = UpiQrLogic.formatIndianAmountDisplay(amount),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) KwText else QrForestGreenText,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Text(
                                        text = "• Fixed in QR",
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }

                            when {
                                accounts.isEmpty() -> {
                                    EmptyNoUpiAccountsCard(
                                        size = qrCardWidth,
                                        onAddUpiClick = { showAddUpiForm = true }
                                    )
                                }
                                amountState == UpiAmountValidation.TOO_HIGH -> {
                                    EmptyAmountQrCard(
                                        message = UpiQrLogic.AMOUNT_TOO_HIGH_ERROR,
                                        cardSize = qrCardWidth
                                    )
                                }
                                amountState == UpiAmountValidation.EMPTY -> {
                                    EmptyAmountQrCard(
                                        message = "Enter an amount",
                                        cardSize = qrCardWidth
                                    )
                                }
                                activeAccount != null && upiLink != null -> {
                                    FramedUpiQrCard(
                                        upiLink = upiLink,
                                        amount = amount,
                                        accountLabel = activeAccount.label,
                                        cardWidth = qrCardWidth
                                    )
                                }
                                else -> {
                                    EmptyAmountQrCard(
                                        message = "Choose a UPI ID",
                                        cardSize = qrCardWidth
                                    )
                                }
                            }

                            if (activeAccount != null) {
                                UpiQrAccountDetailCard(
                                    account = activeAccount,
                                    onChangeClick = {
                                        pickerIsSettingDefault = false
                                        showAccountPicker = true
                                    },
                                    onCopyUpiClick = { copyUpiIdToClipboard(context, activeAccount.upiId) }
                                )
                            } else if (accounts.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        pickerIsSettingDefault = true
                                        showAccountPicker = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, KwPrimary),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KwPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                                ) {
                                    Text("Choose UPI ID", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Bottom bar: Share + Payment received + trust footer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) KwCard else Color.White)
                    ) {
                        HorizontalDivider(color = if (isDark) KwBorder else Color(0xFFE7ECE9), thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val link = upiLink ?: return@OutlinedButton
                                        val shareResult = UpiQrRenderer.shareUpiQrImageOnly(
                                            context = context,
                                            upiLink = link,
                                            amount = amount
                                        )
                                        if (shareResult.isFailure) {
                                            Toast.makeText(
                                                context,
                                                "Couldn't share QR image. Try again.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    enabled = upiLink != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .semantics { contentDescription = "Share UPI QR image" }
                                        .testTag("scan_to_pay_share_btn"),
                                    shape = RoundedCornerShape(15.dp),
                                    border = BorderStroke(1.dp, KwBorderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KwText)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Share",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Button(
                                    onClick = onPaymentReceived,
                                    enabled = activeAccount != null && amountState == UpiAmountValidation.VALID,
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .height(50.dp)
                                        .semantics { contentDescription = "Payment received" }
                                        .testTag("scan_to_pay_received_btn"),
                                    shape = RoundedCornerShape(15.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = QrForestGreen,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Payment received",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            PoweredByUpiNpciFooter()
                        }
                    }
                }
            }

        if (showAccountPicker && accounts.isNotEmpty()) {
            SelectUpiAccountSheet(
                accounts = accounts,
                selectedAccountId = activeAccount?.id,
                deviceDefaultId = deviceDefaultId,
                isSettingDeviceDefault = pickerIsSettingDefault,
                onSelect = { picked ->
                    if (pickerIsSettingDefault) {
                        UpiDevicePrefs.setDefaultUpiAccountId(context, picked.id)
                        deviceDefaultId = picked.id
                    }
                    qrAccountIdOverride = picked.id
                    showAccountPicker = false
                },
                onAddNewUpiId = {
                    showAccountPicker = false
                    showAddUpiForm = true
                },
                onDismiss = { showAccountPicker = false }
            )
        }
    }
}

/**
 * Dialog compatibility wrapper around [ScanToPayQrScreen].
 */
@Composable
fun ScanToPayQrDialog(
    subtitle: String,
    amount: BigDecimal,
    accounts: List<SavedUpiAccount>,
    initialAccountId: String?,
    defaultPayeeNameHint: String,
    onSaveAccounts: (List<SavedUpiAccount>, newDeviceDefaultId: String?) -> Unit,
    onPaymentReceived: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        FullScreenDialogSafeContainer {
            ScanToPayQrScreen(
                subtitle = subtitle,
                amount = amount,
                accounts = accounts,
                initialAccountId = initialAccountId,
                defaultPayeeNameHint = defaultPayeeNameHint,
                onSaveAccounts = onSaveAccounts,
                onPaymentReceived = onPaymentReceived,
                onDismiss = onDismiss
            )
        }
    }
}

/**
 * First-class full-screen QR Code screen hosted directly in MainActivity's NavHost.
 *
 * - Inherits MainActivity's native edge-to-edge Scaffold insets (status bar, display cutout,
 *   and navigation bar) with zero Dialog window overlap or misalignment.
 * - Fits cleanly in a single screen with NO scrolling required.
 * - Never changes screen brightness.
 * - No "Mine" chip on the account card.
 * - Crisp vector UPI, BHIM, GPay, PhonePe, Paytm & NPCI icons.
 */
@Composable
fun QuickQrScreen(
    accounts: List<SavedUpiAccount>,
    defaultPayeeNameHint: String,
    onSaveAccounts: (List<SavedUpiAccount>, newDeviceDefaultId: String?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = KwThemeState.isDark

    var showSetAmountScreen by remember { mutableStateOf(false) }
    var appliedAmountRaw by remember { mutableStateOf("") }
    var appliedNote by remember { mutableStateOf("") }

    var deviceDefaultId by remember(context, accounts) {
        mutableStateOf(UpiDevicePrefs.getDefaultUpiAccountId(context))
    }
    var qrAccountIdOverride by remember { mutableStateOf<String?>(null) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickerIsSettingDefault by remember { mutableStateOf(false) }
    var showAddUpiForm by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = showAddUpiForm || showSetAmountScreen) {
        when {
            showAddUpiForm -> showAddUpiForm = false
            showSetAmountScreen -> showSetAmountScreen = false
        }
    }

    val resolution = remember(accounts, deviceDefaultId) {
        UpiQrLogic.resolveDeviceActiveUpiAccount(accounts, deviceDefaultId)
    }

    val activeAccount: SavedUpiAccount? = remember(accounts, qrAccountIdOverride, resolution) {
        val overrideMatch = qrAccountIdOverride?.let { id -> accounts.firstOrNull { it.id == id } }
        overrideMatch ?: (resolution as? ActiveUpiResolution.Ready)?.account
    }

    LaunchedEffect(resolution, qrAccountIdOverride) {
        if (qrAccountIdOverride == null && resolution is ActiveUpiResolution.NeedsDeviceDefaultSelection) {
            pickerIsSettingDefault = true
            showAccountPicker = true
        }
    }

    val appliedParsedAmount = remember(appliedAmountRaw) {
        UpiQrLogic.parseAmountInput(appliedAmountRaw)
    }
    val appliedAmountState = remember(appliedParsedAmount) {
        UpiQrLogic.validateUpiAmount(appliedParsedAmount)
    }
    val activeFixedAmount: BigDecimal? = remember(appliedParsedAmount, appliedAmountState) {
        if (appliedParsedAmount != null && appliedAmountState == UpiAmountValidation.VALID) {
            appliedParsedAmount
        } else {
            null
        }
    }

    val upiLink = remember(activeAccount, activeFixedAmount, appliedNote) {
        when {
            activeAccount == null -> null
            activeFixedAmount != null -> runCatching {
                UpiQrLogic.buildUpiPaymentLink(
                    upiId = activeAccount.upiId,
                    payeeName = activeAccount.payeeName,
                    amount = activeFixedAmount,
                    note = appliedNote.ifBlank { null }
                )
            }.getOrNull()
            else -> runCatching {
                UpiQrLogic.buildOpenAmountUpiPaymentLink(
                    upiId = activeAccount.upiId,
                    payeeName = activeAccount.payeeName
                )
            }.getOrNull()
        }
    }

    val bgBrush = qrAmbientBackgroundBrush()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!showAddUpiForm) Modifier.background(bgBrush)
                else Modifier.background(KwBg)
            )
    ) {
        when {
            showAddUpiForm -> {
                AddOrEditUpiIdScreen(
                    existingAccounts = accounts,
                    editingAccount = null,
                    isCurrentlyDefault = false,
                    defaultPayeeNameHint = defaultPayeeNameHint,
                    onSave = { label, upiId, payeeName, makeDefault ->
                        val result = UpiQrLogic.saveUpiAccount(
                            accounts = accounts,
                            currentDefaultId = deviceDefaultId,
                            editingId = null,
                            label = label,
                            upiId = upiId,
                            payeeName = payeeName,
                            makeDefault = makeDefault,
                            nowMillis = System.currentTimeMillis(),
                            newId = "upi_${UUID.randomUUID().toString().take(8)}"
                        )
                        UpiDevicePrefs.setDefaultUpiAccountId(context, result.deviceDefaultId)
                        deviceDefaultId = result.deviceDefaultId
                        qrAccountIdOverride = result.affectedAccount?.id
                        onSaveAccounts(result.accounts, result.deviceDefaultId)
                        showAddUpiForm = false
                    },
                    onBack = { showAddUpiForm = false }
                )
            }

            showSetAmountScreen && activeAccount != null -> {
                SetAmountQrScreen(
                    account = activeAccount,
                    initialAmountRaw = appliedAmountRaw,
                    initialNote = appliedNote,
                    onGenerateQr = { newAmountRaw, newNote ->
                        appliedAmountRaw = newAmountRaw
                        appliedNote = newNote.trim()
                        showSetAmountScreen = false
                    },
                    onBack = { showSetAmountScreen = false }
                )
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 1. Fixed Top Header (respects status bar via MainActivity Scaffold)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) KwCard else Color(0xFFFDFEFE))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QrHeaderBackButton(
                                onClick = onBack,
                                testTagValue = "quick_qr_back_btn"
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = tr("QR Code", "QR कोड"),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText,
                                modifier = Modifier.weight(1f)
                            )

                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { showOverflowMenu = true }
                                        .testTag("quick_qr_more_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isDark) KwText else Color(0xFF1F2B27),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "More options",
                                            tint = if (isDark) KwText else Color(0xFF1F2B27),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    containerColor = com.example.ui.theme.KwCard
                                ) {
                                    if (activeAccount != null) {
                                        DropdownMenuItem(
                                            text = { Text("Copy UPI ID") },
                                            onClick = {
                                                showOverflowMenu = false
                                                copyUpiIdToClipboard(context, activeAccount.upiId)
                                            }
                                        )
                                    }
                                    if (accounts.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Change UPI ID") },
                                            onClick = {
                                                showOverflowMenu = false
                                                pickerIsSettingDefault = false
                                                showAccountPicker = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Add new UPI ID") },
                                        onClick = {
                                            showOverflowMenu = false
                                            showAddUpiForm = true
                                        }
                                    )
                                    if (activeFixedAmount != null) {
                                        DropdownMenuItem(
                                            text = { Text("Clear fixed amount") },
                                            onClick = {
                                                showOverflowMenu = false
                                                appliedAmountRaw = ""
                                                appliedNote = ""
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            color = if (isDark) KwBorder else Color(0xFFE7ECE9),
                            thickness = 1.dp
                        )
                    }

                    // 2. Single-Screen Responsive Middle Content (ZERO scrolling required!)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        // Reserve ~196dp for Set Amount pill (48dp) + Account Card (112dp) + breathing room (36dp)
                        val qrCardWidth = minOf(
                            maxWidth - 28.dp,
                            (maxHeight - 208.dp).coerceAtLeast(184.dp)
                        ).coerceIn(184.dp, 286.dp)

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Framed QR Card
                            when {
                                accounts.isEmpty() -> {
                                    EmptyNoUpiAccountsCard(
                                        size = qrCardWidth,
                                        onAddUpiClick = { showAddUpiForm = true }
                                    )
                                }
                                activeAccount != null && upiLink != null -> {
                                    FramedUpiQrCard(
                                        upiLink = upiLink,
                                        amount = activeFixedAmount,
                                        accountLabel = activeAccount.label,
                                        cardWidth = qrCardWidth
                                    )
                                }
                                else -> {
                                    EmptyAmountQrCard(
                                        message = "Choose a UPI ID",
                                        cardSize = qrCardWidth
                                    )
                                }
                            }

                            // Centered double-ringed "Set amount" pill button
                            if (activeAccount != null) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isDark) KwPrimary.copy(alpha = 0.16f) else QrSetAmountOuterRing)
                                            .padding(4.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isDark) KwCard else Color.White,
                                            border = BorderStroke(
                                                1.2.dp,
                                                if (isDark) KwPrimary.copy(alpha = 0.45f) else QrSetAmountInnerBorder
                                            ),
                                            shadowElevation = if (isDark) 0.dp else 2.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clickable { showSetAmountScreen = true }
                                                    .padding(
                                                        start = 16.dp,
                                                        end = if (activeFixedAmount != null) 8.dp else 20.dp,
                                                        top = 8.dp,
                                                        bottom = 8.dp
                                                    )
                                                    .testTag("quick_qr_set_amount_btn"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                SetAmountRupeeBadgeIcon(
                                                    tint = if (isDark) KwPrimary else QrForestGreenText
                                                )
                                                Text(
                                                    text = if (activeFixedAmount != null) {
                                                        UpiQrLogic.formatIndianAmountDisplay(activeFixedAmount)
                                                    } else {
                                                        tr("Set amount", "राशि तय करें")
                                                    },
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDark) KwPrimary else QrForestGreenText,
                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                )
                                                if (activeFixedAmount != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isDark) KwRaised else QrSoftMintFill
                                                            )
                                                            .clickable {
                                                                appliedAmountRaw = ""
                                                                appliedNote = ""
                                                            }
                                                            .testTag("quick_qr_clear_amount_btn"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = tr("Clear amount", "राशि हटाएँ"),
                                                            tint = if (isDark) KwTextSecondary else QrForestGreenText,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (activeFixedAmount != null && appliedNote.isNotBlank()) {
                                        Text(
                                            text = appliedNote,
                                            fontSize = 12.sp,
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Clean Account Card (no "Mine" chip)
                            if (activeAccount != null) {
                                UpiQrAccountDetailCard(
                                    account = activeAccount,
                                    onChangeClick = {
                                        pickerIsSettingDefault = false
                                        showAccountPicker = true
                                    },
                                    onCopyUpiClick = { copyUpiIdToClipboard(context, activeAccount.upiId) }
                                )
                            } else if (accounts.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        pickerIsSettingDefault = true
                                        showAccountPicker = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, KwPrimary),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KwPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                                ) {
                                    Text("Choose UPI ID", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // 3. Fixed Bottom Footer (respects navigation bar via MainActivity Scaffold)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isDark) KwCard else Color.White)
                    ) {
                        HorizontalDivider(
                            color = if (isDark) KwBorder else Color(0xFFE7ECE9),
                            thickness = 1.dp
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val link = upiLink ?: return@Button
                                    val res = UpiQrRenderer.shareUpiQrImageOnly(
                                        context = context,
                                        upiLink = link,
                                        amount = activeFixedAmount
                                    )
                                    if (res.isFailure) {
                                        Toast.makeText(
                                            context,
                                            "Couldn't share QR image. Try again.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                enabled = upiLink != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .semantics { contentDescription = "Share UPI QR image" }
                                    .testTag("quick_qr_share_btn"),
                                shape = RoundedCornerShape(15.dp),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = if (isDark) 0.dp else 3.dp,
                                    pressedElevation = 1.dp
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = QrForestGreen,
                                    contentColor = Color.White,
                                    disabledContainerColor = QrForestGreen.copy(alpha = KwTokens.DISABLED_ALPHA),
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tr("Share QR Code", "QR कोड शेयर करें"),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            PoweredByUpiNpciFooter()
                        }
                    }
                }
            }
        }
    }

    if (showAccountPicker && accounts.isNotEmpty()) {
        SelectUpiAccountSheet(
            accounts = accounts,
            selectedAccountId = activeAccount?.id,
            deviceDefaultId = deviceDefaultId,
            isSettingDeviceDefault = pickerIsSettingDefault,
            onSelect = { picked ->
                if (pickerIsSettingDefault) {
                    UpiDevicePrefs.setDefaultUpiAccountId(context, picked.id)
                    deviceDefaultId = picked.id
                }
                qrAccountIdOverride = picked.id
                showAccountPicker = false
            },
            onAddNewUpiId = {
                showAccountPicker = false
                showAddUpiForm = true
            },
            onDismiss = { showAccountPicker = false }
        )
    }
}

/**
 * Dialog wrapper around [QuickQrScreen] kept for compatibility with any modal caller.
 */
@Composable
fun QuickQrDialog(
    accounts: List<SavedUpiAccount>,
    defaultPayeeNameHint: String,
    onSaveAccounts: (List<SavedUpiAccount>, newDeviceDefaultId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        FullScreenDialogSafeContainer {
            QuickQrScreen(
                accounts = accounts,
                defaultPayeeNameHint = defaultPayeeNameHint,
                onSaveAccounts = onSaveAccounts,
                onBack = onDismiss
            )
        }
    }
}

/**
 * Full-screen "Set Amount" screen opened from the QR Code screen's "Set amount" pill.
 * Fits completely on a single screen with NO scrolling required (only scrolls if soft keyboard
 * shrinks the viewport while typing an optional note).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetAmountQrScreen(
    account: SavedUpiAccount,
    initialAmountRaw: String,
    initialNote: String,
    onGenerateQr: (amountRaw: String, note: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isDark = KwThemeState.isDark
    var draftRaw by remember(initialAmountRaw) { mutableStateOf(initialAmountRaw) }
    var draftNote by remember(initialNote) { mutableStateOf(initialNote) }

    val parsedAmount = remember(draftRaw) { UpiQrLogic.parseAmountInput(draftRaw) }
    val amountState = remember(parsedAmount) { UpiQrLogic.validateUpiAmount(parsedAmount) }
    val groupedDisplay = remember(draftRaw) { UpiQrLogic.formatAmountInputWithIndianGrouping(draftRaw) }
    val presetAmounts = remember { listOf("100", "200", "500", "1000", "2000", "5000") }

    val cursorTransition = rememberInfiniteTransition(label = "amount_caret")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "caret_alpha"
    )

    val receiverName = remember(account.payeeName, account.label) {
        account.payeeName.trim().ifBlank { account.label }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Fixed Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) KwCard else Color(0xFFFDFEFE))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QrHeaderBackButton(
                    onClick = onBack,
                    testTagValue = "set_amount_back_btn"
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Set Amount", "राशि तय करें"),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                    Text(
                        text = tr("Enter amount to receive via QR code", "QR कोड से राशि प्राप्त करने के लिए दर्ज करें"),
                        fontSize = 12.5.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = if (isDark) KwBorder else Color(0xFFE7ECE9), thickness = 1.dp)
        }

        // 2. Responsive Single-Screen Body + Keypad (no scroll needed under normal height)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val isTightViewport = maxHeight < 460.dp
            val keyHeight = when {
                maxHeight >= 560.dp -> 50.dp
                maxHeight >= 500.dp -> 45.dp
                else -> 40.dp
            }
            val bodyModifier = if (isTightViewport) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxSize()
            }

            Column(
                modifier = bodyModifier,
                verticalArrangement = if (isTightViewport) Arrangement.spacedBy(10.dp) else Arrangement.SpaceBetween
            ) {
                // Hero Amount + Presets + Optional Note Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = if (isDark) KwCard else Color.White,
                    border = BorderStroke(1.dp, if (isDark) KwBorder else QrCardBorderLight),
                    shadowElevation = if (isDark) 0.dp else 5.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ENTER AMOUNT",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                            color = KwTextSecondary
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.testTag("set_amount_display")
                        ) {
                            Text(
                                text = "₹ ",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (draftRaw.isEmpty()) KwTextMuted else KwText
                            )
                            Text(
                                text = groupedDisplay,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (draftRaw.isEmpty()) KwTextMuted else KwText,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(36.dp)
                                    .alpha(cursorAlpha)
                                    .background(
                                        if (amountState == UpiAmountValidation.TOO_HIGH) KwOverdue else QrForestGreen,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }

                        if (amountState == UpiAmountValidation.TOO_HIGH) {
                            Text(
                                text = UpiQrLogic.AMOUNT_TOO_HIGH_ERROR,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = KwOverdue,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Preset amount chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presetAmounts.forEach { preset ->
                                val presetBd = BigDecimal(preset)
                                val isSelected = parsedAmount != null && parsedAmount.compareTo(presetBd) == 0
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { draftRaw = preset }
                                        .testTag("preset_amount_$preset"),
                                    shape = RoundedCornerShape(50),
                                    color = when {
                                        isSelected && isDark -> KwPrimary.copy(alpha = 0.22f)
                                        isSelected -> QrSoftMintFill
                                        isDark -> KwRaised
                                        else -> Color.White
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.3.dp else 1.dp,
                                        color = when {
                                            isSelected && isDark -> KwPrimary
                                            isSelected -> QrSoftMintBorder
                                            isDark -> KwBorderStrong
                                            else -> Color(0xFFD9E1DD)
                                        }
                                    )
                                ) {
                                    Text(
                                        text = UpiQrLogic.formatIndianAmountDisplay(presetBd),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = when {
                                            isSelected && isDark -> KwPrimary
                                            isSelected -> QrForestGreenText
                                            else -> KwText
                                        },
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Compact outlined "Add a note (optional)" box
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            color = if (isDark) KwRaised else Color.White,
                            border = BorderStroke(1.dp, if (isDark) KwBorderStrong else Color(0xFFD9E1DD))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalOffer,
                                    contentDescription = null,
                                    tint = KwTextSecondary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tr("Add a note (optional)", "नोट जोड़ें (वैकल्पिक)"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    BasicTextField(
                                        value = draftNote,
                                        onValueChange = { if (it.length <= 50) draftNote = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontSize = 13.sp,
                                            color = KwText
                                        ),
                                        cursorBrush = SolidColor(QrForestGreen),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("set_amount_note_input"),
                                        decorationBox = { innerTextField ->
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                if (draftNote.isEmpty()) {
                                                    Text(
                                                        text = "e.g., Grocery, Dinner, Business payment",
                                                        fontSize = 12.5.sp,
                                                        color = KwTextMuted
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                }
                                if (draftNote.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear note",
                                        tint = KwTextMuted,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .clickable { draftNote = "" }
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact "Receiving to" card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) KwCard else Color.White,
                    border = BorderStroke(1.dp, if (isDark) KwBorder else QrCardBorderLight),
                    shadowElevation = if (isDark) 0.dp else 3.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Receiving to: $receiverName",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = account.upiId,
                                fontSize = 13.sp,
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified UPI",
                                tint = if (isDark) KwPrimary else QrForestGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Custom 4×3 Numeric Keypad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val digitRows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9")
                    )
                    digitRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            row.forEach { digit ->
                                NumericKeypadDigitKey(
                                    label = digit,
                                    keyHeight = keyHeight,
                                    onClick = { draftRaw = UpiQrLogic.applyKeypadKey(draftRaw, digit) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight)
                                .clip(RoundedCornerShape(13.dp))
                                .combinedClickable(
                                    onClick = { draftRaw = UpiQrLogic.applyKeypadKey(draftRaw, "BACKSPACE") },
                                    onLongClick = { draftRaw = UpiQrLogic.applyKeypadKey(draftRaw, "CLEAR") }
                                )
                                .testTag("keypad_backspace"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                contentDescription = "Backspace",
                                tint = KwText,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        NumericKeypadDigitKey(
                            label = "0",
                            keyHeight = keyHeight,
                            onClick = { draftRaw = UpiQrLogic.applyKeypadKey(draftRaw, "0") },
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { draftRaw = UpiQrLogic.applyKeypadKey(draftRaw, ".") }
                                .testTag("keypad_dot"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ".",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                        }
                    }
                }
            }
        }

        // 3. Fixed Bottom CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) KwCard else Color.White)
        ) {
            HorizontalDivider(color = if (isDark) KwBorder else Color(0xFFE7ECE9), thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onGenerateQr(draftRaw, draftNote) },
                    enabled = amountState == UpiAmountValidation.VALID,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_qr_code_btn"),
                    shape = RoundedCornerShape(15.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = if (isDark) 0.dp else 3.dp,
                        pressedElevation = 1.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = QrForestGreen,
                        contentColor = Color.White,
                        disabledContainerColor = QrForestGreen.copy(alpha = KwTokens.DISABLED_ALPHA),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Generate QR Code", "QR कोड बनाएं"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = if (amountState == UpiAmountValidation.VALID && parsedAmount != null) {
                        "This QR code will only accept exactly ${UpiQrLogic.formatIndianAmountDisplay(parsedAmount)}."
                    } else {
                        "Enter an amount up to ₹1,00,000."
                    },
                    fontSize = 12.sp,
                    color = KwTextSecondary,
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun NumericKeypadDigitKey(
    label: String,
    keyHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = KwThemeState.isDark
    Surface(
        modifier = modifier
            .height(keyHeight)
            .clip(RoundedCornerShape(13.dp))
            .clickable { onClick() }
            .testTag("keypad_$label"),
        shape = RoundedCornerShape(13.dp),
        color = if (isDark) KwCard else Color.White,
        border = BorderStroke(1.dp, if (isDark) KwBorder else Color(0xFFE1E7E4)),
        shadowElevation = if (isDark) 0.dp else 1.5.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText
            )
        }
    }
}

@Composable
private fun EmptyNoUpiAccountsCard(
    size: Dp,
    onAddUpiClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(26.dp),
        color = Color.White,
        border = BorderStroke(1.dp, QrCardBorderLight),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Add a UPI ID to show a QR.",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF14211C),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onAddUpiClick,
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                border = BorderStroke(1.dp, QrForestGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = QrForestGreen),
                modifier = Modifier.height(44.dp)
            ) {
                Text(
                    text = "Add UPI ID",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
