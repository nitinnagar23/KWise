package com.example.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.callerpopup.CallDirection
import com.example.callerpopup.CallerPopupConfig
import com.example.callerpopup.CallerPopupFontSize
import com.example.callerpopup.CallerPopupLogic
import com.example.callerpopup.CallerPopupOverlayManager
import com.example.callerpopup.CallerPopupPayload
import com.example.callerpopup.CallerPopupPermissionsHelper
import com.example.callerpopup.CallerPopupPosition
import com.example.callerpopup.CallerPopupPreferences
import com.example.callerpopup.CallerPopupSize
import com.example.ui.components.KwMoneyState
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.components.KwStatusPill
import com.example.ui.components.KwSwitch
import com.example.ui.theme.forBilingualText
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwThemeState
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.util.tr

/**
 * Live Compose version of the Caller Popup card (§3), used in Settings Preview.
 * Uses exact v2 Dark/Light tokens, 1px Border strong, zero drop shadow, and no status colors.
 */
@Composable
fun CallerPopupPreviewCard(
    payload: CallerPopupPayload,
    config: CallerPopupConfig,
    modifier: Modifier = Modifier,
    onDismissClick: () -> Unit = {}
) {
    val subline = remember(payload.fatherName, payload.village, config) {
        CallerPopupLogic.formatSubline(payload.fatherName, payload.village, config)
    }
    val directionTag = remember(payload.direction, config) {
        CallerPopupLogic.formatDirectionTag(payload.direction, config)
    }
    val talkBackText = remember(payload, config) {
        CallerPopupLogic.buildTalkBackAnnouncement(payload, config)
    }

    val nameBaseStyle = TextStyle(
        fontSize = config.fontSize.nameSp.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = (config.fontSize.nameSp * 1.25f).sp
    ).forBilingualText(payload.name)

    val sublineSampleText = subline.joined()
    val sublineBaseStyle = TextStyle(
        fontSize = config.fontSize.sublineSp.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = (config.fontSize.sublineSp * 1.3f).sp
    ).forBilingualText(sublineSampleText)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = talkBackText
            }
            .testTag("caller_popup_preview_card"),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorderStrong),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(config.size.cardPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Avatar: first letter in wheat gold on Raised, 1px Border
            Box(
                modifier = Modifier
                    .size(config.size.avatarSizeDp.dp)
                    .clip(CircleShape)
                    .background(KwRaised)
                    .border(1.dp, KwBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = CallerPopupLogic.avatarInitial(payload.name),
                    color = KwGoldText,
                    fontSize = (config.size.avatarSizeDp * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 2, 3, 4. Name, S/o Father · Village, Neutral Direction Pill
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = payload.name.trim(),
                    style = nameBaseStyle,
                    color = KwText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (subline.hasAnyContent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (subline.fatherSegment.isNotBlank()) {
                            Text(
                                text = subline.fatherSegment,
                                style = sublineBaseStyle,
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subline.fatherSegment.isNotBlank() && subline.villageSegment.isNotBlank()) {
                            Text(
                                text = " · ",
                                style = sublineBaseStyle,
                                color = KwTextSecondary,
                                maxLines = 1
                            )
                        }
                        if (subline.villageSegment.isNotBlank()) {
                            Text(
                                text = subline.villageSegment,
                                style = sublineBaseStyle,
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                if (directionTag != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = KwRaised,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier.height(24.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = null,
                                tint = KwTextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = directionTag,
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 16.sp
                                ).forBilingualText(directionTag),
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // 5. Close X: 44x44 tap target, radius 14, Raised, 1px Border, label "Dismiss"
            Surface(
                onClick = onDismissClick,
                modifier = Modifier
                    .size(KwTokens.MIN_TAP_AREA_DP.dp)
                    .semantics { contentDescription = "Dismiss" }
                    .testTag("caller_popup_preview_close"),
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = KwTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Quiet permission-lost banner shown in Settings when Display over other apps was revoked (§7).
 */
@Composable
fun CallerPopupPermissionLostBanner(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("caller_popup_permission_lost_banner"),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwUdhariPillBg,
        border = BorderStroke(1.dp, KwUdhariPillBorder),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = KwUdhari,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = tr(
                    "Popup stopped: allow Display over other apps",
                    "पॉपअप रुका: अन्य ऐप्स के ऊपर दिखाने की अनुमति दें"
                ),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText,
                lineHeight = 19.sp,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("caller_popup_banner_open_settings")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tr("Open settings", "सेटिंग्स खोलें"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Settings Screen: "Caller popup" (Guidelines §4 & §6).
 * - Changes save instantly (no Save button).
 * - No solid green button on this screen (Test popup is secondary).
 * - When Master switch is Off, all controls below render at 40% and cannot be changed.
 */
@Composable
fun CallerPopupSettingsScreen(
    onBack: () -> Unit,
    onOpenSetup: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(context) { CallerPopupPreferences.getInstance(context) }
    val config by prefs.configFlow.collectAsState()
    val isDark = KwThemeState.isDark

    var permissions by remember {
        mutableStateOf(CallerPopupPermissionsHelper.snapshot(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = CallerPopupPermissionsHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var previewDirection by remember { mutableStateOf(CallDirection.INCOMING) }
    val previewPayload = remember(previewDirection) {
        CallerPopupLogic.SAMPLE_TEST_PAYLOAD.copy(direction = previewDirection)
    }

    val controlsEnabled = config.enabled
    val permissionLost = CallerPopupLogic.shouldShowPermissionLostBanner(
        config = config,
        isAndroid10Plus = permissions.isSupportedAndroidVersion,
        hasOverlayPermission = permissions.hasOverlayPermission
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // Header: Caller popup · Customers from your directory
        CallerPopupTopBar(
            title = tr("Caller popup", "कॉलर पॉपअप"),
            subtitle = tr("Customers from your directory", "आपकी संपर्क सूची के ग्राहक"),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (permissionLost) {
                CallerPopupPermissionLostBanner(
                    onOpenSettings = {
                        try {
                            context.startActivity(
                                CallerPopupPermissionsHelper.createOverlaySettingsIntent(context)
                            )
                        } catch (_: Throwable) {
                            CallerPopupPermissionsHelper.openAppDetailsSettings(context)
                        }
                    }
                )
            }

            // 1. MASTER SWITCH CARD
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp
            ) {
                CallerPopupSwitchRow(
                    title = tr("Show popup on calls", "कॉल पर पॉपअप दिखाएं"),
                    subtitle = tr(
                        "Only for numbers saved in Contacts",
                        "केवल कॉन्टैक्ट्स में सेव नंबरों के लिए"
                    ),
                    checked = config.enabled,
                    enabled = true,
                    testTag = "caller_popup_master_switch",
                    onCheckedChange = { checked ->
                        prefs.update { it.copy(enabled = checked) }
                        if (checked) {
                            val currentPerms = CallerPopupPermissionsHelper.snapshot(context)
                            permissions = currentPerms
                            val missingRequired = !CallerPopupLogic.canEnableTestPopup(
                                hasCallScreeningRole = currentPerms.hasCallScreeningRole,
                                hasOverlayPermission = currentPerms.hasOverlayPermission
                            )
                            if (missingRequired || !config.hasCompletedInitialSetup) {
                                onOpenSetup()
                            }
                        } else {
                            CallerPopupOverlayManager.dismiss()
                        }
                    }
                )
            }

            // Everything below Master dims to 40% and is non-interactive when Master is Off (§4)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (controlsEnabled) 1f else KwTokens.DISABLED_ALPHA)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 2. PREVIEW SECTION + Test popup (secondary button)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallerPopupSectionLabel(tr("PREVIEW", "प्रीव्यू"))
                            Surface(
                                onClick = {
                                    if (controlsEnabled) {
                                        previewDirection = if (previewDirection == CallDirection.INCOMING) {
                                            CallDirection.OUTGOING
                                        } else {
                                            CallDirection.INCOMING
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder)
                            ) {
                                Text(
                                    text = if (previewDirection == CallDirection.INCOMING) {
                                        tr("Showing: Incoming", "प्रीव्यू: इनकमिंग")
                                    } else {
                                        tr("Showing: Outgoing", "प्रीव्यू: आउटगोइंग")
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        CallerPopupPreviewCard(
                            payload = previewPayload,
                            config = config
                        )

                        KwSecondaryButton(
                            text = tr("Test popup", "पॉपअप जांचें"),
                            leadingIcon = Icons.Outlined.PhoneInTalk,
                            enabled = controlsEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("caller_popup_settings_test_btn"),
                            onClick = {
                                val currentPerms = CallerPopupPermissionsHelper.snapshot(context)
                                permissions = currentPerms
                                if (!currentPerms.hasOverlayPermission) {
                                    onOpenSetup()
                                } else {
                                    val shown = CallerPopupOverlayManager.showTestPopup(
                                        context = context,
                                        config = config,
                                        isDarkTheme = isDark
                                    )
                                    if (!shown) {
                                        Toast.makeText(
                                            context,
                                            "Allow Display over other apps first",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        )
                    }

                    // 3. WHEN TO SHOW
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CallerPopupSectionLabel(tr("WHEN TO SHOW", "कब दिखाएं"))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CallerPopupSwitchRow(
                                    title = tr("Incoming calls", "इनकमिंग कॉल"),
                                    subtitle = null,
                                    checked = config.showIncoming,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_incoming_switch",
                                    onCheckedChange = { checked ->
                                        prefs.update { it.copy(showIncoming = checked) }
                                    }
                                )
                                HorizontalDivider(
                                    color = KwBorder,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                CallerPopupSwitchRow(
                                    title = tr("Outgoing calls", "आउटगोइंग कॉल"),
                                    subtitle = null,
                                    checked = config.showOutgoing,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_outgoing_switch",
                                    onCheckedChange = { checked ->
                                        prefs.update { it.copy(showOutgoing = checked) }
                                    }
                                )
                                HorizontalDivider(
                                    color = KwBorder,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                CallerPopupSwitchRow(
                                    title = tr("Show on lock screen", "लॉक स्क्रीन पर दिखाएं"),
                                    subtitle = null,
                                    checked = config.showOnLockScreen,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_lockscreen_switch",
                                    onCheckedChange = { checked ->
                                        prefs.update { it.copy(showOnLockScreen = checked) }
                                    }
                                )
                            }
                        }
                    }

                    // 4. LOOK (Position, Size, Font size)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CallerPopupSectionLabel(tr("LOOK", "दिखावट"))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = tr("Position", "स्थिति"),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    KwSegmentedControl(
                                        options = listOf(
                                            tr("Top", "ऊपर"),
                                            tr("Middle", "बीच"),
                                            tr("Bottom", "नीचे"),
                                            tr("Custom", "कस्टम")
                                        ),
                                        selectedIndex = config.position.ordinal,
                                        onSelect = { idx ->
                                            if (controlsEnabled) {
                                                val chosen = CallerPopupPosition.entries.getOrElse(idx) {
                                                    CallerPopupPosition.TOP
                                                }
                                                prefs.update { it.copy(position = chosen) }
                                            }
                                        },
                                        optionTestTags = listOf(
                                            "pos_top_seg",
                                            "pos_middle_seg",
                                            "pos_bottom_seg",
                                            "pos_custom_seg"
                                        )
                                    )
                                    if (config.position == CallerPopupPosition.BOTTOM) {
                                        Text(
                                            text = tr(
                                                "Stays above the Answer and Decline buttons",
                                                "कॉल उठाने और काटने के बटन के ऊपर रहता है"
                                            ),
                                            fontSize = 12.sp,
                                            color = KwTextMuted
                                        )
                                    } else if (config.position == CallerPopupPosition.CUSTOM) {
                                        CallerPopupCustomPositionEditor(
                                            percent = config.customPositionPercent,
                                            enabled = controlsEnabled,
                                            onPercentChange = { nextPercent ->
                                                prefs.update {
                                                    it.copy(
                                                        position = CallerPopupPosition.CUSTOM,
                                                        customPositionPercent = CallerPopupLogic.clampCustomPositionPercent(nextPercent)
                                                    )
                                                }
                                            },
                                            onDragOnLiveScreen = {
                                                val currentPerms = CallerPopupPermissionsHelper.snapshot(context)
                                                permissions = currentPerms
                                                if (!currentPerms.hasOverlayPermission) {
                                                    onOpenSetup()
                                                } else {
                                                    val shown = CallerPopupOverlayManager.showPositionAdjustmentOverlay(
                                                        context = context,
                                                        config = config.copy(position = CallerPopupPosition.CUSTOM),
                                                        isDarkTheme = isDark,
                                                        onPositionSaved = { savedPercent ->
                                                            prefs.update {
                                                                it.copy(
                                                                    position = CallerPopupPosition.CUSTOM,
                                                                    customPositionPercent = savedPercent
                                                                )
                                                            }
                                                        }
                                                    )
                                                    if (!shown) {
                                                        Toast.makeText(
                                                            context,
                                                            "Allow Display over other apps first",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }

                                HorizontalDivider(color = KwBorder, thickness = 1.dp)

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = tr("Size", "आकार"),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    KwSegmentedControl(
                                        options = listOf(
                                            tr("Compact", "छोटा"),
                                            tr("Regular", "सामान्य"),
                                            tr("Large", "बड़ा")
                                        ),
                                        selectedIndex = config.size.ordinal,
                                        onSelect = { idx ->
                                            if (controlsEnabled) {
                                                val chosen = CallerPopupSize.entries.getOrElse(idx) {
                                                    CallerPopupSize.REGULAR
                                                }
                                                prefs.update { it.copy(size = chosen) }
                                            }
                                        },
                                        optionTestTags = listOf(
                                            "size_compact_seg",
                                            "size_regular_seg",
                                            "size_large_seg"
                                        )
                                    )
                                }

                                HorizontalDivider(color = KwBorder, thickness = 1.dp)

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = tr("Font size", "फ़ॉन्ट आकार"),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    KwSegmentedControl(
                                        options = listOf(
                                            tr("Small", "छोटा"),
                                            tr("Medium", "मध्यम"),
                                            tr("Large", "बड़ा")
                                        ),
                                        selectedIndex = config.fontSize.ordinal,
                                        onSelect = { idx ->
                                            if (controlsEnabled) {
                                                val chosen = CallerPopupFontSize.entries.getOrElse(idx) {
                                                    CallerPopupFontSize.MEDIUM
                                                }
                                                prefs.update { it.copy(fontSize = chosen) }
                                            }
                                        },
                                        optionTestTags = listOf(
                                            "font_small_seg",
                                            "font_medium_seg",
                                            "font_large_seg"
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 5. DETAILS SHOWN
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CallerPopupSectionLabel(tr("DETAILS SHOWN", "दिखाया जाने वाला विवरण"))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CallerPopupSwitchRow(
                                    title = tr("Father name", "पिता का नाम"),
                                    subtitle = null,
                                    checked = config.showFatherName,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_father_switch",
                                    onCheckedChange = { checked ->
                                        prefs.update { it.copy(showFatherName = checked) }
                                    }
                                )
                                HorizontalDivider(
                                    color = KwBorder,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                CallerPopupSwitchRow(
                                    title = tr("Village", "गाँव"),
                                    subtitle = null,
                                    checked = config.showVillage,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_village_switch",
                                    onCheckedChange = { checked ->
                                        prefs.update { it.copy(showVillage = checked) }
                                    }
                                )
                            }
                        }
                    }

                    // 6. WORDING (52dp inputs, radius 14dp)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CallerPopupSectionLabel(tr("WORDING", "शब्द"))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CallerPopupTextInputField(
                                    label = tr("Father prefix", "पिता के नाम का उपसर्ग"),
                                    value = config.fatherPrefix,
                                    placeholder = "S/o",
                                    maxChars = CallerPopupConfig.MAX_FATHER_PREFIX_LENGTH,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_father_prefix_input",
                                    onValueChange = { next ->
                                        prefs.update {
                                            it.copy(fatherPrefix = CallerPopupLogic.clampFatherPrefix(next))
                                        }
                                    }
                                )

                                CallerPopupTextInputField(
                                    label = tr("Incoming label", "इनकमिंग लेबल"),
                                    value = config.incomingLabel,
                                    placeholder = "Incoming",
                                    maxChars = CallerPopupConfig.MAX_DIRECTION_LABEL_LENGTH,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_incoming_label_input",
                                    onValueChange = { next ->
                                        prefs.update {
                                            it.copy(incomingLabel = CallerPopupLogic.clampDirectionLabel(next))
                                        }
                                    }
                                )

                                CallerPopupTextInputField(
                                    label = tr("Outgoing label", "आउटगोइंग लेबल"),
                                    value = config.outgoingLabel,
                                    placeholder = "Outgoing",
                                    maxChars = CallerPopupConfig.MAX_DIRECTION_LABEL_LENGTH,
                                    enabled = controlsEnabled,
                                    testTag = "caller_popup_outgoing_label_input",
                                    onValueChange = { next ->
                                        prefs.update {
                                            it.copy(outgoingLabel = CallerPopupLogic.clampDirectionLabel(next))
                                        }
                                    }
                                )

                                Text(
                                    text = tr(
                                        "Leave a call label blank to hide the tag. Leave Father prefix blank to show the father's name alone. Hindi is supported.",
                                        "टैग छिपाने के लिए कॉल लेबल खाली छोड़ें। केवल पिता का नाम दिखाने के लिए उपसर्ग खाली छोड़ें। हिंदी समर्थित है।"
                                    ),
                                    fontSize = 12.sp,
                                    lineHeight = 17.5.sp,
                                    color = KwTextMuted
                                )
                            }
                        }
                    }

                    // 7. PERMISSIONS & SETUP LINK
                    Surface(
                        onClick = { if (controlsEnabled) onOpenSetup() },
                        enabled = controlsEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caller_popup_open_setup_row"),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(KwRaised),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = KwTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Caller popup setup", "कॉलर पॉपअप सेटअप"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = if (CallerPopupLogic.canEnableTestPopup(
                                            permissions.hasCallScreeningRole,
                                            permissions.hasOverlayPermission
                                        )
                                    ) {
                                        tr("Permissions ready", "अनुमतियाँ तैयार हैं")
                                    } else {
                                        tr("Allow required phone permissions", "आवश्यक फ़ोन अनुमतियाँ दें")
                                    },
                                    fontSize = 13.sp,
                                    color = KwTextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = KwTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Consume all pointer events when Master switch is Off so controls cannot be changed (§4)
                if (!controlsEnabled) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent()
                                    }
                                }
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * Setup Screen: "Caller popup setup" (Guidelines §5 & §6).
 * - Privacy note at top: "Customer numbers stay on this phone. Calls from other numbers show nothing."
 * - Steps 1–3 on all Android 10+ devices; Steps 4–5 shown ONLY on Xiaomi, Vivo, Oppo, Realme.
 * - Re-checks status every time the screen resumes.
 * - One solid green button: "Test popup", enabled only when Steps 1 & 2 are Done.
 */
@Composable
fun CallerPopupSetupScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(context) { CallerPopupPreferences.getInstance(context) }
    val config by prefs.configFlow.collectAsState()
    val isDark = KwThemeState.isDark

    var permissions by remember {
        mutableStateOf(CallerPopupPermissionsHelper.snapshot(context))
    }

    val refreshPermissions: () -> Unit = {
        val updated = CallerPopupPermissionsHelper.snapshot(context)
        permissions = updated
        if (CallerPopupLogic.canEnableTestPopup(
                hasCallScreeningRole = updated.hasCallScreeningRole,
                hasOverlayPermission = updated.hasOverlayPermission
            )
        ) {
            prefs.update { it.copy(hasCompletedInitialSetup = true) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
    }

    val phoneStateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
    }

    val canTestPopup = CallerPopupLogic.canEnableTestPopup(
        hasCallScreeningRole = permissions.hasCallScreeningRole,
        hasOverlayPermission = permissions.hasOverlayPermission
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        CallerPopupTopBar(
            title = tr("Caller popup setup", "कॉलर पॉपअप सेटअप"),
            subtitle = tr("Allow these once", "इन्हें एक बार अनुमति दें"),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Privacy note at top (§5 & §6)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("caller_popup_privacy_note"),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = KwPrimary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = tr(
                            "Customer numbers stay on this phone. Calls from other numbers show nothing.",
                            "ग्राहकों के नंबर इसी फ़ोन पर रहते हैं। अन्य नंबरों की कॉल पर कुछ नहीं दिखता।"
                        ),
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp,
                        color = KwTextSecondary
                    )
                }
            }

            // Step 1: Caller ID app
            SetupStepCard(
                stepNumber = 1,
                title = tr("Caller ID app", "कॉलर आईडी ऐप"),
                description = tr(
                    "Android tells KhataWise the call number so saved customers can be named.",
                    "एंड्रॉइड कॉल नंबर KhataWise को देता है ताकि सेव ग्राहकों का नाम दिख सके।"
                ),
                isDone = permissions.hasCallScreeningRole,
                actionLabel = if (permissions.hasCallScreeningRole) {
                    tr("Change", "बदलें")
                } else {
                    tr("Allow", "अनुमति दें")
                },
                testTag = "setup_step_1_btn",
                onAction = {
                    val intent = CallerPopupPermissionsHelper.createCallScreeningRoleIntent(context)
                    if (intent != null) {
                        try {
                            roleLauncher.launch(intent)
                        } catch (_: Throwable) {
                            CallerPopupPermissionsHelper.openAppDetailsSettings(context)
                        }
                    } else {
                        CallerPopupPermissionsHelper.openAppDetailsSettings(context)
                    }
                }
            )

            // Step 2: Display over other apps
            SetupStepCard(
                stepNumber = 2,
                title = tr("Display over other apps", "अन्य ऐप्स के ऊपर दिखाएं"),
                description = tr(
                    "Lets the customer card appear on top of the call screen.",
                    "कॉल स्क्रीन के ऊपर ग्राहक कार्ड दिखाने की अनुमति देता है।"
                ),
                isDone = permissions.hasOverlayPermission,
                actionLabel = if (permissions.hasOverlayPermission) {
                    tr("Change", "बदलें")
                } else {
                    tr("Open settings", "सेटिंग्स खोलें")
                },
                testTag = "setup_step_2_btn",
                onAction = {
                    try {
                        context.startActivity(
                            CallerPopupPermissionsHelper.createOverlaySettingsIntent(context)
                        )
                    } catch (_: Throwable) {
                        CallerPopupPermissionsHelper.openAppDetailsSettings(context)
                    }
                }
            )

            // Step 3: Phone state & Call log (detects saved contacts + closes popup on call end)
            val phoneStepDone = permissions.hasPhoneStatePermission && permissions.hasCallLogPermission
            SetupStepCard(
                stepNumber = 3,
                title = tr("Phone state & call ID", "फ़ोन स्थिति और कॉल पहचान"),
                description = tr(
                    "Detects calls even for numbers saved in your phone contacts and closes the card right when the call ends.",
                    "फ़ोन कॉन्टैक्ट्स में सेव नंबरों की कॉल भी पहचानता है और कॉल समाप्त होते ही कार्ड को तुरंत हटा देता है।"
                ),
                isDone = phoneStepDone,
                actionLabel = if (phoneStepDone) {
                    tr("Change", "बदलें")
                } else {
                    tr("Allow", "अनुमति दें")
                },
                testTag = "setup_step_3_btn",
                onAction = {
                    if (phoneStepDone) {
                        CallerPopupPermissionsHelper.openAppDetailsSettings(context)
                    } else {
                        phoneStateLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_PHONE_STATE,
                                Manifest.permission.READ_CALL_LOG
                            )
                        )
                    }
                }
            )

            // Steps 4 & 5: Shown ONLY on Xiaomi, Vivo, Oppo, and Realme (§5)
            if (permissions.isRestrictedOemDevice) {
                SetupStepCard(
                    stepNumber = 4,
                    title = tr("Background pop-ups", "बैकग्राउंड पॉपअप"),
                    description = tr(
                        "Allows the card to show while KhataWise is running in the background.",
                        "जब KhataWise बैकग्राउंड में हो तब भी कार्ड दिखाने की अनुमति देता है।"
                    ),
                    isDone = config.oemBgPopupOpened,
                    actionLabel = if (config.oemBgPopupOpened) {
                        tr("Change", "बदलें")
                    } else {
                        tr("Open settings", "सेटिंग्स खोलें")
                    },
                    testTag = "setup_step_4_btn",
                    onAction = {
                        prefs.update { it.copy(oemBgPopupOpened = true) }
                        CallerPopupPermissionsHelper.openOemBackgroundPopupSettings(context)
                    }
                )

                SetupStepCard(
                    stepNumber = 5,
                    title = tr("Autostart", "ऑटोस्टार्ट"),
                    description = tr(
                        "Lets KhataWise start by itself so cards still appear after a restart.",
                        "फ़ोन रीस्टार्ट के बाद भी कार्ड दिखने के लिए KhataWise को स्वतः चालू होने देता है।"
                    ),
                    isDone = config.oemAutostartOpened,
                    actionLabel = if (config.oemAutostartOpened) {
                        tr("Change", "बदलें")
                    } else {
                        tr("Open settings", "सेटिंग्स खोलें")
                    },
                    testTag = "setup_step_5_btn",
                    onAction = {
                        prefs.update { it.copy(oemAutostartOpened = true) }
                        CallerPopupPermissionsHelper.openOemAutostartSettings(context)
                    }
                )
            }

            // Quiet known-limits note (§2.3)
            Text(
                text = tr(
                    "Works for regular SIM calls. If a number is also saved in your phone's own contacts, your phone may show its own label.",
                    "यह सामान्य सिम कॉल के लिए काम करता है। यदि नंबर फ़ोन के अपने कॉन्टैक्ट्स में भी सेव है, तो फ़ोन अपना नाम दिखा सकता है।"
                ),
                fontSize = 12.sp,
                lineHeight = 17.5.sp,
                color = KwTextMuted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        // Fixed bottom footer with Step 3 warning line (if needed) + ONE solid green button: Test popup (§5)
        Surface(
            color = KwBg,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!permissions.hasPhoneStatePermission) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("setup_step3_warning_line")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = KwUdhari,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr(
                                "Without Phone state, the card closes after 20 seconds instead of on call end.",
                                "फ़ोन स्थिति अनुमति के बिना कार्ड कॉल खत्म होने के बजाय 20 सेकंड बाद हटेगा।"
                            ),
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                            color = KwUdhari
                        )
                    }
                }

                KwPrimaryButton(
                    text = tr("Test popup", "पॉपअप जांचें"),
                    enabled = canTestPopup,
                    strongHaptic = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_test_popup_primary_btn"),
                    onClick = {
                        prefs.update { it.copy(hasCompletedInitialSetup = true, enabled = true) }
                        val shown = CallerPopupOverlayManager.showTestPopup(
                            context = context,
                            config = config.copy(enabled = true),
                            isDarkTheme = isDark
                        )
                        if (shown) {
                            Toast.makeText(
                                context,
                                "Showing sample popup for 5 seconds",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CallerPopupTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KwBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .testTag("caller_popup_back_btn"),
                shape = RoundedCornerShape(12.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("Back", "वापस"),
                        tint = KwText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = KwBorder, thickness = 1.dp)
    }
}

@Composable
private fun CallerPopupSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = KwTextMuted,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
}

@Composable
private fun CallerPopupSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = KwTextSecondary
                )
            }
        }
        KwSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            contentDescriptionText = title,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun CallerPopupTextInputField(
    label: String,
    value: String,
    placeholder: String,
    maxChars: Int,
    enabled: Boolean,
    testTag: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText
            )
            Text(
                text = "${value.length}/$maxChars",
                fontSize = 12.sp,
                color = KwTextMuted
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(KwTokens.INPUT_HEIGHT_DP.dp)
                .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
                .background(KwRaised)
                .border(1.dp, KwBorder, RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 15.sp,
                    color = KwTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    if (enabled) {
                        onValueChange(next.take(maxChars))
                    }
                },
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText
                ).forBilingualText(value.ifEmpty { placeholder }),
                cursorBrush = SolidColor(KwPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

@Composable
private fun SetupStepCard(
    stepNumber: Int,
    title: String,
    description: String,
    isDone: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(KwRaised)
                        .border(1.dp, KwBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stepNumber.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                }

                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Status tag: Done (Clear + check) or Needed (Terracotta + clock) (§5)
                KwStatusPill(
                    state = if (isDone) KwMoneyState.CLEAR else KwMoneyState.HAS_UDHARI,
                    label = if (isDone) tr("Done", "पूरा हुआ") else tr("Needed", "आवश्यक")
                )
            }

            Text(
                text = description,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = KwTextSecondary
            )

            // Secondary button (Raised, 48dp tall) (§5)
            KwSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

/**
 * Interactive vertical position customizer so users on any Android dialer (Google, Samsung,
 * Oppo/Realme/OnePlus, Xiaomi, Vivo) can place the Caller Popup without covering Answer/Decline
 * or caller controls. Supports slider, -5%/+5% fine nudges, mini-screen drag, and live overlay drag.
 */
@Composable
private fun CallerPopupCustomPositionEditor(
    percent: Int,
    enabled: Boolean,
    onPercentChange: (Int) -> Unit,
    onDragOnLiveScreen: () -> Unit
) {
    val clamped = CallerPopupLogic.clampCustomPositionPercent(percent)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(KwRaised)
            .border(1.dp, KwBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("caller_popup_custom_position_editor"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Custom vertical position", "कस्टम ऊँचाई स्थिति"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText
                )
                Text(
                    text = tr(
                        "Adjust to fit your phone's dialer screen",
                        "अपने फ़ोन की कॉल स्क्रीन के अनुसार सेट करें"
                    ),
                    fontSize = 11.5.sp,
                    color = KwTextMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorderStrong)
            ) {
                Text(
                    text = "$clamped%",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwPrimary,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("custom_pos_percent_label")
                )
            }
        }

        // Interactive mini phone-dialer preview (drag directly inside or move slider below)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .width(164.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(KwBg)
                    .border(1.5.dp, KwBorderStrong, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        detectVerticalDragGestures { change, _ ->
                            change.consume()
                            val usableHeight = (size.height - 36).coerceAtLeast(1)
                            val yRatio = ((change.position.y - 18f) / usableHeight.toFloat()).coerceIn(0f, 1f)
                            onPercentChange((yRatio * 100f).roundToInt())
                        }
                    }
                    .testTag("custom_pos_mini_phone_preview")
            ) {
                val trackHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                    (maxHeight - 36.dp).toPx().coerceAtLeast(1f)
                }
                val cardOffsetY = ((clamped / 100f) * trackHeightPx).roundToInt()

                // Dialer status bar & caller placeholder at top
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(KwBorderStrong)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(KwRaised)
                            .border(1.dp, KwBorder, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .width(58.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(KwBorder)
                    )
                }

                // Dialer Answer / Decline placeholders at bottom
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(KwUdhariPillBg)
                            .border(1.dp, KwUdhariPillBorder, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(KwPrimary.copy(alpha = 0.22f))
                            .border(1.dp, KwPrimary.copy(alpha = 0.55f), CircleShape)
                    )
                }

                // Draggable miniature KhataWise caller popup card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, cardOffsetY) },
                    shape = RoundedCornerShape(10.dp),
                    color = KwCard,
                    border = BorderStroke(1.5.dp, KwPrimary),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(KwRaised)
                                .border(1.dp, KwBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "C",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwGoldText
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Customer Name",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText,
                                maxLines = 1
                            )
                            Text(
                                text = "S/o Guardian · Village",
                                fontSize = 7.5.sp,
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Slider + fine nudge controls
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("Top", "ऊपर"),
                    fontSize = 11.5.sp,
                    color = KwTextMuted
                )
                Text(
                    text = tr("Bottom", "नीचे"),
                    fontSize = 11.5.sp,
                    color = KwTextMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { if (enabled) onPercentChange(clamped - 5) },
                    enabled = enabled && clamped > 0,
                    shape = RoundedCornerShape(10.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("custom_pos_nudge_up")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "−",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                    }
                }

                Slider(
                    value = clamped.toFloat(),
                    onValueChange = { if (enabled) onPercentChange(it.roundToInt()) },
                    valueRange = 0f..100f,
                    enabled = enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = KwPrimary,
                        activeTrackColor = KwPrimary,
                        inactiveTrackColor = KwBorderStrong
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_pos_slider")
                )

                Surface(
                    onClick = { if (enabled) onPercentChange(clamped + 5) },
                    enabled = enabled && clamped < 100,
                    shape = RoundedCornerShape(10.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("custom_pos_nudge_down")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "+",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                    }
                }
            }
        }

        // Live screen drag overlay action
        KwSecondaryButton(
            text = tr("Drag on live screen", "स्क्रीन पर खींचकर सेट करें"),
            leadingIcon = Icons.Outlined.OpenWith,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_pos_drag_live_btn"),
            onClick = onDragOnLiveScreen
        )
    }
}

