package com.example.ui.auth

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.KwPrimaryButton
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.util.LocalAppLanguage
import com.example.util.tr

/**
 * Fresh Admin Login shop selection & registration flow in KhataWise v2 tokens
 * (fully theme-aware across Obsidian Pine Dark & Warm Alabaster Light).
 */
@Composable
fun AdminFreshLoginScreen(
    accountDisplayName: String,
    accountEmail: String,
    step: AdminFreshLoginStep,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSelectRegisteredShop: (RegisteredShopInfo) -> Unit,
    onConfirmOpenRegisteredShop: (RegisteredShopInfo) -> Unit,
    onRegisterNewShop: () -> Unit,
    onRetryLookup: () -> Unit,
    onNavigateBackStep: () -> Unit,
    onSwitchGoogleAccount: () -> Unit
) {
    val isHindi = LocalAppLanguage.current == "hi"
    var showRegisterNewWhenExistsDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = !isSubmitting) {
        if (step is AdminFreshLoginStep.ReadOnlyShopConfirmation) {
            onNavigateBackStep()
        } else {
            onSwitchGoogleAccount()
        }
    }

    if (showRegisterNewWhenExistsDialog) {
        AlertDialog(
            onDismissRequest = { showRegisterNewWhenExistsDialog = false },
            containerColor = KwCard,
            titleContentColor = KwText,
            textContentColor = KwTextSecondary,
            title = {
                Text(
                    text = tr("Delete old shop & register new?", "पुरानी दुकान हटाएं और नई शुरू करें?"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = KwText
                )
            },
            text = {
                Text(
                    text = tr(
                        "You already have a registered shop under this Admin ID. Registering a new shop will permanently delete the old shop's bills, customers, stock, and cloud backup before opening setup.",
                        "इस एडमिन आईडी पर पहले से एक दुकान पंजीकृत है। नई दुकान शुरू करने पर पुरानी दुकान के सभी बिल, ग्राहक, स्टॉक और क्लाउड बैकअप स्थायी रूप से हट जाएंगे।"
                    ),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = KwTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRegisterNewWhenExistsDialog = false
                        onRegisterNewShop()
                    }
                ) {
                    Text(
                        text = tr("Delete & Start New", "हटाएं और नई शुरू करें"),
                        color = KwUdhari,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegisterNewWhenExistsDialog = false }) {
                    Text(
                        text = tr("Cancel", "रद्द करें"),
                        color = KwTextSecondary
                    )
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 18.dp)
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = {
                    if (!isSubmitting) {
                        if (step is AdminFreshLoginStep.ReadOnlyShopConfirmation) {
                            onNavigateBackStep()
                        } else {
                            onSwitchGoogleAccount()
                        }
                    }
                },
                modifier = Modifier
                    .size(42.dp)
                    .testTag("admin_fresh_login_back_btn"),
                shape = RoundedCornerShape(12.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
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

            Surface(
                shape = RoundedCornerShape(50),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = KwPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = tr("Admin ID", "एडमिन आईडी"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main Scrollable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Signed-in Admin ID card (always visible so user knows which Google ID was checked)
            SignedInAdminBanner(
                displayName = accountDisplayName,
                email = accountEmail
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwUdhariPillBg,
                    border = BorderStroke(1.dp, KwUdhariPillBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = KwUdhari,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMessage,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = KwText
                        )
                    }
                }
            }

            when (step) {
                AdminFreshLoginStep.Checking -> {
                    CheckingRegisteredShopCard(email = accountEmail)
                }

                is AdminFreshLoginStep.ShopFoundOptions -> {
                    ShopFoundChoiceSection(
                        shops = step.shops,
                        isSubmitting = isSubmitting,
                        onChooseExistingShop = onSelectRegisteredShop,
                        onChooseRegisterNew = { showRegisterNewWhenExistsDialog = true }
                    )
                }

                is AdminFreshLoginStep.ReadOnlyShopConfirmation -> {
                    ReadOnlyShopConfirmationSection(
                        shop = step.selectedShop,
                        isHindi = isHindi
                    )
                }

                AdminFreshLoginStep.NoShopRegistered -> {
                    NoShopRegisteredSection(
                        accountEmail = accountEmail
                    )
                }

                is AdminFreshLoginStep.LookupFailed -> {
                    LookupFailedSection(
                        message = step.message,
                        isSubmitting = isSubmitting,
                        onRetry = onRetryLookup,
                        onRegisterNewOffline = onRegisterNewShop
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Fixed Bottom Action Footer
        Spacer(modifier = Modifier.height(10.dp))

        when (step) {
            is AdminFreshLoginStep.ReadOnlyShopConfirmation -> {
                KwPrimaryButton(
                    text = tr("Confirm & Open Shop", "पुष्टि करें और दुकान खोलें"),
                    onClick = { onConfirmOpenRegisteredShop(step.selectedShop) },
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    strongHaptic = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_open_registered_shop_btn")
                )
                Spacer(modifier = Modifier.height(8.dp))
                SecondaryOutlineActionButton(
                    text = tr("Back to options", "विकल्पों पर वापस जाएं"),
                    enabled = !isSubmitting,
                    onClick = onNavigateBackStep,
                    testTag = "back_to_shop_options_btn"
                )
            }

            AdminFreshLoginStep.NoShopRegistered -> {
                KwPrimaryButton(
                    text = tr("Register a New Shop", "नई दुकान पंजीकृत करें"),
                    onClick = onRegisterNewShop,
                    leadingIcon = Icons.Outlined.AddBusiness,
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    strongHaptic = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("no_shop_register_new_btn")
                )
                Spacer(modifier = Modifier.height(8.dp))
                SecondaryOutlineActionButton(
                    text = tr("Use a different Google ID", "दूसरी Google आईडी उपयोग करें"),
                    enabled = !isSubmitting,
                    onClick = onSwitchGoogleAccount,
                    testTag = "switch_google_account_btn"
                )
            }

            is AdminFreshLoginStep.ShopFoundOptions -> {
                SecondaryOutlineActionButton(
                    text = tr("Use a different Google ID", "दूसरी Google आईडी उपयोग करें"),
                    enabled = !isSubmitting,
                    onClick = onSwitchGoogleAccount,
                    testTag = "switch_google_account_btn"
                )
            }

            is AdminFreshLoginStep.LookupFailed -> {
                KwPrimaryButton(
                    text = tr("Retry Check", "पुनः जांचें"),
                    onClick = onRetryLookup,
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("retry_shop_lookup_btn")
                )
                Spacer(modifier = Modifier.height(8.dp))
                SecondaryOutlineActionButton(
                    text = tr("Use a different Google ID", "दूसरी Google आईडी उपयोग करें"),
                    enabled = !isSubmitting,
                    onClick = onSwitchGoogleAccount,
                    testTag = "switch_google_account_btn"
                )
            }

            AdminFreshLoginStep.Checking -> {
                SecondaryOutlineActionButton(
                    text = tr("Cancel", "रद्द करें"),
                    enabled = true,
                    onClick = onSwitchGoogleAccount,
                    testTag = "cancel_shop_lookup_btn"
                )
            }
        }
    }
}

@Composable
private fun SignedInAdminBanner(
    displayName: String,
    email: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(KwRaised),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = KwGoldText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName.ifBlank { tr("Signed-in Admin", "साइन-इन एडमिन") },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (email.isNotBlank()) {
                    Text(
                        text = email,
                        fontSize = 13.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckingRegisteredShopCard(email: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = KwPrimary,
                strokeWidth = 3.dp
            )
            Text(
                text = tr("Checking registered shops...", "पंजीकृत दुकानों की जांच हो रही है..."),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = KwText
            )
            Text(
                text = if (email.isNotBlank()) {
                    tr(
                        "Looking up shop records linked to $email",
                        "$email से जुड़ी दुकान का विवरण खोजा जा रहा है"
                    )
                } else {
                    tr(
                        "Looking up shop records linked to this Admin ID",
                        "इस एडमिन आईडी से जुड़ी दुकान का विवरण खोजा जा रहा है"
                    )
                },
                fontSize = 13.5.sp,
                color = KwTextSecondary,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun ShopFoundChoiceSection(
    shops: List<RegisteredShopInfo>,
    isSubmitting: Boolean,
    onChooseExistingShop: (RegisteredShopInfo) -> Unit,
    onChooseRegisterNew: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header + Status Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = KwClearPillBg,
            border = BorderStroke(1.dp, KwClearPillBorder)
        ) {
            Text(
                text = tr("Registered shop found", "पंजीकृत दुकान मिली"),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwClear,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = tr("Choose how to continue", "आगे बढ़ने का विकल्प चुनें"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = KwText
            )
            Text(
                text = tr(
                    "Select your already registered shop to review its details before opening, or register a new shop.",
                    "खोलने से पहले जानकारी देखने के लिए अपनी पहले से पंजीकृत दुकान चुनें, या नई दुकान पंजीकृत करें।"
                ),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = KwTextSecondary
            )
        }

        // Option A: Choose Already Registered Shop
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = tr("OPTION A · ALREADY REGISTERED SHOP", "विकल्प A · पहले से पंजीकृत दुकान"),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = KwTextMuted
            )

            shops.forEach { shop ->
                val subtitle = AdminFreshLoginLogic.buildShopSubtitle(shop)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp))
                        .clickable(enabled = !isSubmitting) {
                            onChooseExistingShop(shop)
                        }
                        .testTag("choose_registered_shop_${shop.shopId}"),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.5.dp, KwPrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(KwClearPillBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                tint = KwClear,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = shop.shopName,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 13.sp,
                                    color = KwTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = tr(
                                    "Tap to review shop details & confirm",
                                    "दुकान की जानकारी देखने और पुष्टि करने के लिए टैप करें"
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwPrimary
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = KwTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Option B: Register a New Shop
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = tr("OPTION B · NEW REGISTRATION", "विकल्प B · नया पंजीकरण"),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = KwTextMuted
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp))
                    .clickable(enabled = !isSubmitting) {
                        onChooseRegisterNew()
                    }
                    .testTag("option_b_register_new_shop_btn"),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(KwRaised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddBusiness,
                            contentDescription = null,
                            tint = KwText,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tr("Register a New Shop", "नई दुकान पंजीकृत करें"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = tr(
                                "Set up fresh shop details with the registration wizard",
                                "सेटअप विज़ार्ड के साथ नई दुकान का विवरण दर्ज करें"
                            ),
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = KwTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyShopConfirmationSection(
    shop: RegisteredShopInfo,
    isHindi: Boolean
) {
    val notSetLabel = tr("Not set", "सेट नहीं")
    val rows = remember(shop, notSetLabel) {
        AdminFreshLoginLogic.buildReadOnlyShopInfoRows(
            shop = shop,
            notSetLabel = notSetLabel
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Read-only badge
        Surface(
            shape = RoundedCornerShape(50),
            color = KwGoldPillBg,
            border = BorderStroke(1.dp, KwGoldPillBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = KwGoldText,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = tr("Read-only shop information", "केवल पढ़ने योग्य दुकान जानकारी"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwGoldText
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = tr("Review & confirm shop", "दुकान की जांच और पुष्टि करें"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = KwText
            )
            Text(
                text = tr(
                    "Please verify these details before opening this shop on your device.",
                    "अपने डिवाइस पर यह दुकान खोलने से पहले कृपया इन विवरणों की जांच करें।"
                ),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = KwTextSecondary
            )
        }

        // Read-only details card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("readonly_shop_info_card"),
            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
            color = KwCard,
            border = BorderStroke(1.dp, KwBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, row ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isHindi) row.labelHi else row.labelEn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = KwTextMuted
                        )
                        Text(
                            text = row.value,
                            fontSize = 15.sp,
                            fontWeight = if (row.key == "shop_name") FontWeight.Bold else FontWeight.SemiBold,
                            color = if (row.isMissing) KwTextMuted else KwText
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            color = KwBorder,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Info callout noting details can be corrected later
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
            color = KwRaised,
            border = BorderStroke(1.dp, KwBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = KwPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = tr(
                        "Shop information is read-only here and can be corrected later anytime in Settings → Store profile.",
                        "दुकान की जानकारी यहाँ केवल पढ़ने के लिए है और बाद में Settings → Store profile में कभी भी सुधारी जा सकती है।"
                    ),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = KwTextSecondary
                )
            }
        }
    }
}

@Composable
private fun NoShopRegisteredSection(
    accountEmail: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Explicit notice card stating NO shop is registered with this ID
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("no_shop_registered_card"),
            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
            color = KwCard,
            border = BorderStroke(1.dp, KwUdhariPillBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(KwUdhariPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = KwUdhari,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = KwUdhariPillBg,
                            border = BorderStroke(1.dp, KwUdhariPillBorder)
                        ) {
                            Text(
                                text = tr("No shop found", "कोई दुकान नहीं मिली"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwUdhari,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = tr(
                                "No shop is registered with this ID",
                                "इस आईडी के साथ कोई दुकान पंजीकृत नहीं है"
                            ),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                    }
                }

                Text(
                    text = if (accountEmail.isNotBlank()) {
                        tr(
                            "We checked cloud records for $accountEmail and found no registered shop linked to this Admin ID.",
                            "हमने $accountEmail के क्लाउड रिकॉर्ड की जांच की और इस एडमिन आईडी से जुड़ी कोई पंजीकृत दुकान नहीं मिली।"
                        )
                    } else {
                        tr(
                            "We checked cloud records for this Admin ID and found no registered shop linked to it.",
                            "हमने इस एडमिन आईडी के क्लाउड रिकॉर्ड की जांच की और इससे जुड़ी कोई पंजीकृत दुकान नहीं मिली।"
                        )
                    },
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = KwTextSecondary
                )

                HorizontalDivider(color = KwBorder, thickness = 1.dp)

                Text(
                    text = tr(
                        "Tap \"Register a New Shop\" below to set up your store, or switch to another Google ID if your shop is registered under a different account.",
                        "अपनी दुकान सेटअप करने के लिए नीचे \"नई दुकान पंजीकृत करें\" पर टैप करें, या यदि आपकी दुकान किसी अन्य खाते में पंजीकृत है तो दूसरी Google आईडी चुनें।"
                    ),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = KwTextMuted
                )
            }
        }
    }
}

@Composable
private fun LookupFailedSection(
    message: String,
    isSubmitting: Boolean,
    onRetry: () -> Unit,
    onRegisterNewOffline: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_lookup_error_card"),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KwUdhariPillBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = KwUdhari,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = tr(
                        "Could not check registered shops",
                        "पंजीकृत दुकानों की जांच नहीं हो सकी"
                    ),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
            }

            Text(
                text = message.ifBlank {
                    tr(
                        "Please check your internet connection and try again.",
                        "कृपया अपना इंटरनेट कनेक्शन जांचें और पुनः प्रयास करें।"
                    )
                },
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = KwTextSecondary
            )

            HorizontalDivider(color = KwBorder, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = onRegisterNewOffline
                ) {
                    Text(
                        text = tr("Register a new shop anyway", "फिर भी नई दुकान पंजीकृत करें"),
                        color = KwPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryOutlineActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        color = KwRaised,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
