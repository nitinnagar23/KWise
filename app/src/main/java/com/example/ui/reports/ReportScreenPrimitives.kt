package com.example.ui.reports

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.reports.ExportedReportFile
import com.example.reports.ReportCsvSpec
import com.example.reports.ReportExportEngine
import com.example.reports.ReportPdfSpec
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.pickerThemedContext
import com.example.util.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Shared v2 UI primitives and export controller for all KhataWise report screens
 * (Guidelines §3, §4, §6, §8).
 */

enum class ActiveExportKind {
    CSV,
    PDF,
    SHARE_PDF
}

sealed class ReportExportBannerState {
    data object Hidden : ReportExportBannerState()
    data class Saved(val file: ExportedReportFile, val subject: String) : ReportExportBannerState()
    data class Error(val message: String, val onRetry: () -> Unit) : ReportExportBannerState()
}

@Stable
class ReportExportController(
    private val scope: CoroutineScope
) {
    var activeExport by mutableStateOf<ActiveExportKind?>(null)
        private set

    var bannerState by mutableStateOf<ReportExportBannerState>(ReportExportBannerState.Hidden)
        private set

    val isBusy: Boolean get() = activeExport != null

    fun dismissBanner() {
        bannerState = ReportExportBannerState.Hidden
    }

    fun exportCsv(
        context: android.content.Context,
        subject: String,
        specProvider: () -> Result<ReportCsvSpec>
    ) {
        if (isBusy) return
        activeExport = ActiveExportKind.CSV
        bannerState = ReportExportBannerState.Hidden
        scope.launch {
            val specResult = runCatching { specProvider().getOrThrow() }
            val result = specResult.fold(
                onSuccess = { spec -> ReportExportEngine.exportCsv(context, spec) },
                onFailure = { Result.failure(it) }
            )
            activeExport = null
            result.fold(
                onSuccess = { file ->
                    bannerState = ReportExportBannerState.Saved(file = file, subject = subject)
                },
                onFailure = {
                    bannerState = ReportExportBannerState.Error(
                        message = "Couldn't create the file. Try again.",
                        onRetry = { exportCsv(context, subject, specProvider) }
                    )
                }
            )
        }
    }

    fun exportPdf(
        context: android.content.Context,
        subject: String,
        shareImmediately: Boolean = false,
        specProvider: () -> Result<ReportPdfSpec>
    ) {
        if (isBusy) return
        activeExport = if (shareImmediately) ActiveExportKind.SHARE_PDF else ActiveExportKind.PDF
        bannerState = ReportExportBannerState.Hidden
        scope.launch {
            val specResult = runCatching { specProvider().getOrThrow() }
            val result = specResult.fold(
                onSuccess = { spec -> ReportExportEngine.exportPdf(context, spec) },
                onFailure = { Result.failure(it) }
            )
            activeExport = null
            result.fold(
                onSuccess = { file ->
                    if (shareImmediately) {
                        val shared = ReportExportEngine.shareExportedFile(context, file, subject)
                        if (!shared) {
                            bannerState = ReportExportBannerState.Saved(file = file, subject = subject)
                        }
                    } else {
                        bannerState = ReportExportBannerState.Saved(file = file, subject = subject)
                    }
                },
                onFailure = {
                    bannerState = ReportExportBannerState.Error(
                        message = "Couldn't create the file. Try again.",
                        onRetry = { exportPdf(context, subject, shareImmediately, specProvider) }
                    )
                }
            )
        }
    }
}

@Composable
fun rememberReportExportController(): ReportExportController {
    val scope = rememberCoroutineScope()
    return remember(scope) { ReportExportController(scope) }
}

/**
 * Snackbar-style banner displayed right above the bottom bar matching Guidelines §6 & §8:
 * - Saved: "Saved" with Open and Share buttons
 * - Error: "Couldn't create the file. Try again." with Retry button
 */
@Composable
fun ReportExportFeedbackBanner(
    controller: ReportExportController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    when (val state = controller.bannerState) {
        ReportExportBannerState.Hidden -> Unit
        is ReportExportBannerState.Saved -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = KwText,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("report_export_saved_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr("Saved", "सेव हो गया"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwCard,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                ReportExportEngine.openExportedFile(context, state.file)
                                controller.dismissBanner()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("report_export_open_action")
                        ) {
                            Text(
                                text = tr("Open", "खोलें"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwPrimary
                            )
                        }
                        TextButton(
                            onClick = {
                                ReportExportEngine.shareExportedFile(context, state.file, state.subject)
                                controller.dismissBanner()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("report_export_share_action")
                        ) {
                            Text(
                                text = tr("Share", "शेयर"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwPrimary
                            )
                        }
                    }
                }
            }
        }
        is ReportExportBannerState.Error -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = KwText,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("report_export_error_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.message,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwCard,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    TextButton(
                        onClick = state.onRetry,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("report_export_retry_action")
                    ) {
                        Text(
                            text = tr("Retry", "फिर कोशिश करें"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared report screen header: 44x44 back button, title, one-line subtitle (§3 & §4.1).
 */
@Composable
fun ReportScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    backTag: String = "report_back_btn",
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onBack,
            shape = RoundedCornerShape(12.dp),
            color = KwCard,
            border = BorderStroke(1.dp, KwBorder),
            modifier = Modifier
                .size(44.dp)
                .testTag(backTag)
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
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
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

        trailingContent?.invoke()
    }
}

/**
 * Standard 4-period chip row: This Month (default), Last Month, This Quarter, Custom (§4.1).
 * Pill height 40dp, only selected chip is Primary green.
 */
@Composable
fun StandardReportPeriodChipsRow(
    selectedPeriod: StandardReportPeriod,
    onSelectPeriod: (StandardReportPeriod) -> Unit,
    tagPrefix: String = "report_period"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StandardReportPeriod.entries.forEach { period ->
            val selected = selectedPeriod == period
            Surface(
                onClick = { onSelectPeriod(period) },
                shape = RoundedCornerShape(50),
                color = if (selected) KwPrimary else KwRaised,
                border = if (selected) null else BorderStroke(1.dp, KwBorder),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("${tagPrefix}_${period.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = tr(period.labelEn, period.labelHi),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) KwOnPrimary else KwText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Two side-by-side date picker fields ("From" and "To"), used when Custom period is active
 * and always shown on Statement pickers (§4.1 & §4.2).
 */
@Composable
fun ReportCustomDateFieldsRow(
    fromMillis: Long,
    toMillis: Long,
    onFromChanged: (Long) -> Unit,
    onToChanged: (Long) -> Unit
) {
    val context = LocalContext.current

    fun openPicker(initialMillis: Long, isEndOfDay: Boolean, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            pickerThemedContext(context),
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    set(year, month, day, if (isEndOfDay) 23 else 0, if (isEndOfDay) 59 else 0, if (isEndOfDay) 59 else 0)
                    set(Calendar.MILLISECOND, if (isEndOfDay) 999 else 0)
                }.timeInMillis
                onPicked(picked)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DatePickerFieldTile(
            label = tr("FROM", "शुरुआत"),
            valueText = ReportsDataEngine.formatDateDisplay(fromMillis),
            onClick = {
                openPicker(fromMillis, isEndOfDay = false) { picked ->
                    onFromChanged(picked)
                    if (picked > toMillis) {
                        onToChanged(picked + 24L * 60L * 60L * 1000L - 1L)
                    }
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("report_date_from_field")
        )
        DatePickerFieldTile(
            label = tr("TO", "अंतिम"),
            valueText = ReportsDataEngine.formatDateDisplay(toMillis),
            onClick = {
                openPicker(toMillis, isEndOfDay = true) { picked ->
                    onToChanged(picked)
                    if (picked < fromMillis) {
                        val startOfPicked = ReportsDataEngine.startOfDayMillis(picked)
                        onFromChanged(startOfPicked)
                    }
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("report_date_to_field")
        )
    }
}

@Composable
private fun DatePickerFieldTile(
    label: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        modifier = modifier.defaultMinSize(minHeight = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwTextSecondary,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = valueText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                )
            }
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = KwTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Summary box matching Guidelines §4.1:
 * Label 11.5 / 700 uppercase Secondary, value 24 / 700 tabular, helper line 13 Secondary.
 */
@Composable
fun ReportSummaryBox(
    label: String,
    value: String,
    helper: String,
    valueColor: Color = KwText,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label.uppercase(),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = KwTextSecondary,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum")
            )
            if (helper.isNotBlank()) {
                Text(
                    text = helper,
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/**
 * Empty state card matching Guidelines §4.1 & §8: "No entries in this period."
 */
@Composable
fun ReportEmptyStateCard(
    message: String = tr("No entries in this period.", "इस अवधि में कोई प्रविष्टि नहीं है।")
) {
    Surface(
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_empty_state_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                fontSize = 16.sp,
                color = KwTextSecondary
            )
        }
    }
}

/**
 * Fixed bottom export bar matching Guidelines §4.1, §4.2, §6, §8:
 * - Card background, 1px top border, respects system navigation bar insets
 * - Secondary left button ("Excel / CSV" or "Share"), Primary green right button ("PDF")
 * - Visible but disabled at 40% alpha when empty
 * - Progress indicator + both buttons disabled while file is generating
 */
@Composable
fun ReportFixedBottomExportBar(
    leftLabel: String,
    rightLabel: String = "PDF",
    enabled: Boolean,
    controller: ReportExportController,
    leftKind: ActiveExportKind = ActiveExportKind.CSV,
    rightKind: ActiveExportKind = ActiveExportKind.PDF,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit
) {
    val isBusy = controller.isBusy
    val canTap = enabled && !isBusy
    val disabledAlpha = if (!enabled && !isBusy) KwTokens.DISABLED_ALPHA else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KwBg)
    ) {
        ReportExportFeedbackBanner(controller = controller)

        Surface(
            color = KwCard,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .alpha(disabledAlpha),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onLeftClick,
                        enabled = canTap,
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        border = BorderStroke(1.dp, KwBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = KwCard,
                            contentColor = KwText,
                            disabledContainerColor = KwCard,
                            disabledContentColor = KwText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("report_bottom_left_btn")
                    ) {
                        if (controller.activeExport == leftKind) {
                            CircularProgressIndicator(
                                color = KwPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = leftLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onRightClick,
                        enabled = canTap,
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KwPrimary,
                            contentColor = KwOnPrimary,
                            disabledContainerColor = KwPrimary,
                            disabledContentColor = KwOnPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("report_bottom_right_btn")
                    ) {
                        if (controller.activeExport == rightKind) {
                            CircularProgressIndicator(
                                color = KwOnPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = rightLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
