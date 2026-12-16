package com.example.ui.upi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.upi.SavedUpiAccount
import com.example.upi.UpiQrLogic
import java.util.UUID

/**
 * UPI IDs Management Screen (KhataWise UPI QR Guidelines v1.0 §5.1).
 *
 * - Header: "UPI IDs", subtitle "Choose the default"
 * - Each row: label, UPI ID below it, Default tag (green tint + check icon + "Default")
 *   or Set default button (44 dp tall), plus ⋮ overflow menu (Edit, Delete)
 * - Helper: "The default ID is used for every QR. You can switch it on the QR screen."
 * - Bottom green button: "Add UPI ID" (48 dp, radius 14)
 */
@Composable
fun UpiIdsListScreen(
    accounts: List<SavedUpiAccount>,
    deviceDefaultId: String?,
    defaultPayeeNameHint: String,
    isQrScreenOpen: Boolean = false,
    onSetDeviceDefault: (String) -> Unit,
    onSaveAccounts: (List<SavedUpiAccount>, newDeviceDefaultId: String?) -> Unit,
    onBack: () -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<SavedUpiAccount?>(null) }
    var pendingDeleteAccount by remember { mutableStateOf<SavedUpiAccount?>(null) }
    var selectedReplacementDefaultId by remember { mutableStateOf<String?>(null) }
    var blockedDeleteMessage by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (showForm) {
            showForm = false
            editingAccount = null
        } else {
            onBack()
        }
    }

    if (showForm) {
        AddOrEditUpiIdScreen(
            existingAccounts = accounts,
            editingAccount = editingAccount,
            isCurrentlyDefault = editingAccount != null && editingAccount?.id == deviceDefaultId,
            defaultPayeeNameHint = defaultPayeeNameHint,
            onSave = { label, upiId, payeeName, makeDefault ->
                val result = UpiQrLogic.saveUpiAccount(
                    accounts = accounts,
                    currentDefaultId = deviceDefaultId,
                    editingId = editingAccount?.id,
                    label = label,
                    upiId = upiId,
                    payeeName = payeeName,
                    makeDefault = makeDefault,
                    nowMillis = System.currentTimeMillis(),
                    newId = "upi_${UUID.randomUUID().toString().take(8)}"
                )
                onSaveAccounts(result.accounts, result.deviceDefaultId)
                showForm = false
                editingAccount = null
            },
            onBack = {
                showForm = false
                editingAccount = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Surface(color = KwCard, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onBack() }
                            .testTag("upi_ids_back_btn"),
                        shape = RoundedCornerShape(12.dp),
                        color = KwRaised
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

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UPI IDs",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = "Choose the default",
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }
                }
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (accounts.isEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = null,
                            tint = KwTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Add a UPI ID to show a QR.",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Text(
                            text = "The default ID is used for every QR. You can switch it on the QR screen.",
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }
                }
            } else {
                accounts.forEach { account ->
                    val isDefault = account.id == deviceDefaultId
                    UpiAccountListRow(
                        account = account,
                        isDefault = isDefault,
                        onSetDefault = { onSetDeviceDefault(account.id) },
                        onEdit = {
                            editingAccount = account
                            showForm = true
                        },
                        onDelete = {
                            if (isQrScreenOpen && accounts.size <= 1) {
                                blockedDeleteMessage = "The last remaining UPI ID cannot be deleted while a QR screen is open."
                            } else {
                                val remaining = accounts.filterNot { it.id == account.id }
                                selectedReplacementDefaultId = remaining.minByOrNull { it.createdAt }?.id
                                pendingDeleteAccount = account
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "The default ID is used for every QR. You can switch it on the QR screen.",
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    lineHeight = 19.sp
                )
            }
        }

        // Bottom primary button (ONLY green button on this screen, 48 dp, radius 14)
        Surface(
            color = KwCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            editingAccount = null
                            showForm = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("add_upi_id_btn"),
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add UPI ID",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Delete confirmation dialog (asks to choose new default if deleting current default & others remain)
    val toDelete = pendingDeleteAccount
    if (toDelete != null) {
        val remaining = accounts.filterNot { it.id == toDelete.id }
        val isDeletingDefault = toDelete.id == deviceDefaultId && remaining.isNotEmpty()

        AlertDialog(
            onDismissRequest = { pendingDeleteAccount = null },
            containerColor = KwCard,
            title = {
                Text(
                    text = if (isDeletingDefault) "Pick a new default first" else "Delete UPI ID?",
                    color = KwText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isDeletingDefault) {
                            "${toDelete.label} (${toDelete.upiId}) is the default on this device. Choose which UPI ID should become the new default."
                        } else {
                            "Remove ${toDelete.label} (${toDelete.upiId}) from saved UPI IDs?"
                        },
                        color = KwTextSecondary,
                        fontSize = 14.sp
                    )
                    if (isDeletingDefault) {
                        remaining.forEach { candidate ->
                            val picked = candidate.id == selectedReplacementDefaultId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedReplacementDefaultId = candidate.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (picked) KwClearPillBg else KwRaised,
                                border = BorderStroke(1.dp, if (picked) KwClearPillBorder else KwBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = picked,
                                        onClick = { selectedReplacementDefaultId = candidate.id },
                                        colors = RadioButtonDefaults.colors(selectedColor = KwPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.label,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = candidate.upiId,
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
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val result = UpiQrLogic.deleteUpiAccount(
                            accounts = accounts,
                            currentDefaultId = deviceDefaultId,
                            deleteId = toDelete.id,
                            replacementDefaultId = selectedReplacementDefaultId
                        )
                        onSaveAccounts(result.accounts, result.deviceDefaultId)
                        pendingDeleteAccount = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text(
                        text = "Delete",
                        color = KwOverdue,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteAccount = null },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text(
                        text = "Cancel",
                        color = KwTextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
        )
    }

    if (blockedDeleteMessage != null) {
        AlertDialog(
            onDismissRequest = { blockedDeleteMessage = null },
            containerColor = KwCard,
            title = { Text("Cannot delete", color = KwText, fontWeight = FontWeight.Bold) },
            text = { Text(blockedDeleteMessage.orEmpty(), color = KwTextSecondary, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = { blockedDeleteMessage = null }) {
                    Text("OK", color = KwPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun UpiAccountListRow(
    account: SavedUpiAccount,
    isDefault: Boolean,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, if (isDefault) KwClearPillBorder else KwBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 72.dp)
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = account.label,
                    fontSize = 15.sp,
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
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isDefault) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = KwClearPillBg,
                    border = BorderStroke(1.dp, KwClearPillBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = KwClear,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Default",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwClear
                        )
                    }
                }
            } else {
                TextButton(
                    onClick = onSetDefault,
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Set default",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwPrimary
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options for ${account.label}",
                        tint = KwTextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = KwCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit", color = KwText, fontSize = 14.sp) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = KwOverdue, fontSize = 14.sp) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Add / Edit UPI ID form (KhataWise UPI QR Guidelines v1.0 §5.2).
 *
 * Fields:
 * - Label ("Shop UPI", not shown to customers)
 * - UPI ID (helper: "Format: name@bank", validates before saving, duplicate warning)
 * - Payee name (max 30 chars, helper: "Shown in the customer's UPI app")
 * - Make default switch (ON for the first ID)
 * Bottom green Save button (48 dp, radius 14).
 */
@Composable
fun AddOrEditUpiIdScreen(
    existingAccounts: List<SavedUpiAccount>,
    editingAccount: SavedUpiAccount? = null,
    isCurrentlyDefault: Boolean = false,
    defaultPayeeNameHint: String = "",
    onSave: (label: String, upiId: String, payeeName: String, makeDefault: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val isFirstId = existingAccounts.isEmpty() && editingAccount == null
    var label by remember(editingAccount) {
        mutableStateOf(editingAccount?.label ?: if (isFirstId) "Shop UPI" else "")
    }
    var upiId by remember(editingAccount) {
        mutableStateOf(editingAccount?.upiId ?: "")
    }
    var payeeName by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.payeeName
                ?: UpiQrLogic.sanitizePayeeName(defaultPayeeNameHint)
        )
    }
    var makeDefault by remember(editingAccount, isFirstId, isCurrentlyDefault) {
        mutableStateOf(if (isFirstId) true else isCurrentlyDefault)
    }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmedUpi = upiId.trim()
    val isUpiValid = UpiQrLogic.validateUpiId(trimmedUpi)
    val duplicateAccount = remember(existingAccounts, trimmedUpi, editingAccount) {
        UpiQrLogic.findDuplicateUpiAccount(existingAccounts, trimmedUpi, excludeId = editingAccount?.id)
    }
    val showUpiError = (attemptedSubmit || trimmedUpi.contains('@')) && trimmedUpi.isNotEmpty() && !isUpiValid
    val showEmptyUpiError = attemptedSubmit && trimmedUpi.isEmpty()

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Header
        Surface(color = KwCard, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onBack() },
                        shape = RoundedCornerShape(12.dp),
                        color = KwRaised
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

                    Text(
                        text = if (editingAccount == null) "Add UPI ID" else "Edit UPI ID",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                }
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = KwCard,
                unfocusedContainerColor = KwCard,
                focusedBorderColor = KwPrimary,
                unfocusedBorderColor = KwBorderStrong,
                focusedTextColor = KwText,
                unfocusedTextColor = KwText,
                cursorColor = KwPrimary,
                errorBorderColor = KwOverdue
            )

            // 1. Label
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Label",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 40) label = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Shop UPI", color = KwTextMuted, fontSize = 14.sp) },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                Text(
                    text = "A short name for you, for example \"Shop UPI\". Not shown to customers.",
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
            }

            // 2. UPI ID
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "UPI ID",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.replace(" ", "") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = showUpiError || showEmptyUpiError,
                    placeholder = { Text("sharma@okaxis", color = KwTextMuted, fontSize = 14.sp) },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                Text(
                    text = if (showUpiError || showEmptyUpiError) {
                        "Enter a valid UPI ID (Format: name@bank)"
                    } else {
                        "Format: name@bank"
                    },
                    fontSize = 13.sp,
                    color = if (showUpiError || showEmptyUpiError) KwOverdue else KwTextSecondary
                )

                if (duplicateAccount != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = KwUdhariPillBg,
                        border = BorderStroke(1.dp, KwUdhariPillBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = KwUdhari,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "This UPI ID is already saved as \"${duplicateAccount.label}\".",
                                fontSize = 13.sp,
                                color = KwUdhari,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 3. Payee name
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payee name",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText
                    )
                    Text(
                        text = "${payeeName.length}/${UpiQrLogic.MAX_PAYEE_NAME_LENGTH}",
                        fontSize = 13.sp,
                        color = KwTextSecondary
                    )
                }
                OutlinedTextField(
                    value = payeeName,
                    onValueChange = {
                        if (it.length <= UpiQrLogic.MAX_PAYEE_NAME_LENGTH) {
                            payeeName = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Sharma Feeds", color = KwTextMuted, fontSize = 14.sp) },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                Text(
                    text = "Shown in the customer's UPI app",
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
            }

            // 4. Make default switch
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 60.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Make default",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Text(
                            text = if (isFirstId) {
                                "Your first UPI ID becomes the default on this device."
                            } else {
                                "Saved on this device only"
                            },
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = makeDefault,
                        onCheckedChange = { if (!isFirstId) makeDefault = it },
                        enabled = !isFirstId,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = KwOnPrimary,
                            checkedTrackColor = KwPrimary,
                            uncheckedThumbColor = KwTextSecondary,
                            uncheckedTrackColor = KwRaised,
                            uncheckedBorderColor = KwBorderStrong
                        )
                    )
                }
            }
        }

        // Bottom green Save button (48 dp, radius 14)
        Surface(color = KwCard, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            attemptedSubmit = true
                            if (isUpiValid) {
                                val resolvedLabel = label.trim().ifBlank { "Shop UPI" }
                                val resolvedPayee = UpiQrLogic.sanitizePayeeName(payeeName)
                                    .ifBlank { resolvedLabel.take(UpiQrLogic.MAX_PAYEE_NAME_LENGTH) }
                                onSave(resolvedLabel, trimmedUpi, resolvedPayee, makeDefault || isFirstId)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("save_upi_id_btn"),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KwPrimary,
                            contentColor = KwOnPrimary
                        )
                    ) {
                        Text(
                            text = "Save",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet for picking a UPI ID:
 * - On QR / Billing / Collect / Quick QR: switches ID for this QR only (`isSettingDeviceDefault = false`).
 * - On a new device with no local default yet (§5.3): picks this device's default (`isSettingDeviceDefault = true`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectUpiAccountSheet(
    accounts: List<SavedUpiAccount>,
    selectedAccountId: String?,
    deviceDefaultId: String?,
    isSettingDeviceDefault: Boolean = false,
    onSelect: (SavedUpiAccount) -> Unit,
    onAddNewUpiId: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KwCard,
        shape = RoundedCornerShape(topStart = KwTokens.RADIUS_SHEET_DP.dp, topEnd = KwTokens.RADIUS_SHEET_DP.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isSettingDeviceDefault) "Choose default UPI ID" else "Choose UPI ID",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = KwText
            )
            Text(
                text = if (isSettingDeviceDefault) {
                    "Pick the default UPI ID for this device."
                } else {
                    "Changes the UPI ID for this QR only."
                },
                fontSize = 13.sp,
                color = KwTextSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            accounts.forEach { account ->
                val isSelected = account.id == selectedAccountId
                val isDeviceDef = account.id == deviceDefaultId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
                        .clickable { onSelect(account) }
                        .semantics { contentDescription = "${account.label}, ${account.upiId}" },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = if (isSelected) KwClearPillBg else KwRaised,
                    border = BorderStroke(1.dp, if (isSelected) KwClearPillBorder else KwBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = account.label,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isDeviceDef) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = KwClearPillBg,
                                        border = BorderStroke(1.dp, KwClearPillBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = KwClear,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Default",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = KwClear
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${account.upiId} · ${account.payeeName}",
                                fontSize = 13.sp,
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = KwPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (onAddNewUpiId != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
                        .clickable { onAddNewUpiId() },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, KwBorderStrong)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = KwPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add UPI ID",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
