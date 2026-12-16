package com.example.upi

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

/**
 * GPay-style QR renderer & image-only share engine (KhataWise UPI QR Guidelines v1.0 §3 & §6).
 *
 * - Always pure black (#000000) on pure white (#FFFFFF) in both Dark & Light themes.
 * - Round-dot data modules (~90% module diameter).
 * - Rounded-square finder & alignment patterns.
 * - 4-module quiet zone around the matrix inside the QR bounds.
 * - White circular center pad (~24% of QR width) with crisp vector UPI mark (~19% of QR width).
 * - Image-only sharing: 1024×1024 PNG via FileProvider with ZERO text/captions/metadata.
 */
object UpiQrRenderer {
    const val SHARE_PNG_SIZE_PX: Int = 1024

    /**
     * Draws a GPay-style scannable QR code onto an Android Canvas (pure black on pure white).
     */
    fun drawGPayStyleQrOnAndroidCanvas(
        canvas: android.graphics.Canvas,
        matrix: QrMatrixData,
        totalSizePx: Int,
        logoDrawable: Drawable? = null
    ) {
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            style = Paint.Style.FILL
        }

        // Pure white full background (never transparent, never dark)
        canvas.drawRect(0f, 0f, totalSizePx.toFloat(), totalSizePx.toFloat(), whitePaint)

        val quiet = UpiQrLogic.QUIET_ZONE_MODULES
        val totalModules = matrix.size + (quiet * 2)
        val moduleSize = totalSizePx.toFloat() / totalModules.toFloat()
        val origin = quiet * moduleSize
        val qrPixelWidth = matrix.size * moduleSize

        // 1. Rounded-square finder patterns (3 corners, 7x7 each)
        val finderCorners = listOf(
            0 to 0,
            (matrix.size - 7) to 0,
            0 to (matrix.size - 7)
        )
        for ((fx, fy) in finderCorners) {
            drawRoundedFinderAndroid(
                canvas = canvas,
                left = origin + fx * moduleSize,
                top = origin + fy * moduleSize,
                moduleSize = moduleSize,
                blackPaint = blackPaint,
                whitePaint = whitePaint
            )
        }

        // 2. Rounded-square alignment patterns (5x5 each, skipping any inside center pad)
        for ((cx, cy) in matrix.alignmentCenters) {
            if (UpiQrLogic.isVisibleAlignmentCenter(cx, cy, matrix.size)) {
                drawRoundedAlignmentAndroid(
                    canvas = canvas,
                    left = origin + (cx - 2) * moduleSize,
                    top = origin + (cy - 2) * moduleSize,
                    moduleSize = moduleSize,
                    blackPaint = blackPaint,
                    whitePaint = whitePaint
                )
            }
        }

        // 3. Round-dot data modules (~90% diameter), skipping finder, visible alignment & center logo pad
        val dotRadius = (moduleSize * UpiQrLogic.MODULE_DOT_DIAMETER_FRACTION) / 2f
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (!matrix.isDark(x, y)) continue
                if (UpiQrLogic.isFinderPatternModule(x, y, matrix.size)) continue
                if (UpiQrLogic.isAlignmentPatternModule(x, y, matrix.alignmentCenters, matrix.size)) continue
                if (UpiQrLogic.isInsideCenterLogoPad(x, y, matrix.size)) continue
                val cx = origin + (x + 0.5f) * moduleSize
                val cy = origin + (y + 0.5f) * moduleSize
                canvas.drawCircle(cx, cy, dotRadius, blackPaint)
            }
        }

        // 4. White circular pad (~24% of QR width) + centered vector UPI mark (~19% width)
        val centerX = totalSizePx / 2f
        val centerY = totalSizePx / 2f
        val padRadius = (qrPixelWidth * UpiQrLogic.CENTER_PAD_DIAMETER_FRACTION) / 2f
        canvas.drawCircle(centerX, centerY, padRadius, whitePaint)

        if (logoDrawable != null) {
            val logoWidth = (qrPixelWidth * UpiQrLogic.CENTER_LOGO_DIAMETER_FRACTION).toInt().coerceAtLeast(16)
            val intrinsicW = logoDrawable.intrinsicWidth.takeIf { it > 0 } ?: 96
            val intrinsicH = logoDrawable.intrinsicHeight.takeIf { it > 0 } ?: 48
            val logoHeight = ((logoWidth.toFloat() * intrinsicH) / intrinsicW).toInt().coerceAtLeast(8)
            val left = (centerX - logoWidth / 2f).toInt()
            val top = (centerY - logoHeight / 2f).toInt()
            logoDrawable.setBounds(left, top, left + logoWidth, top + logoHeight)
            logoDrawable.draw(canvas)
        }
    }

    private fun drawRoundedFinderAndroid(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        moduleSize: Float,
        blackPaint: Paint,
        whitePaint: Paint
    ) {
        val outerSize = 7f * moduleSize
        val outerRadius = outerSize * 0.30f
        canvas.drawRoundRect(
            RectF(left, top, left + outerSize, top + outerSize),
            outerRadius,
            outerRadius,
            blackPaint
        )

        val gapInset = moduleSize
        val gapSize = 5f * moduleSize
        val gapRadius = gapSize * 0.26f
        canvas.drawRoundRect(
            RectF(left + gapInset, top + gapInset, left + gapInset + gapSize, top + gapInset + gapSize),
            gapRadius,
            gapRadius,
            whitePaint
        )

        val coreInset = 2f * moduleSize
        val coreSize = 3f * moduleSize
        val coreRadius = coreSize * 0.28f
        canvas.drawRoundRect(
            RectF(left + coreInset, top + coreInset, left + coreInset + coreSize, top + coreInset + coreSize),
            coreRadius,
            coreRadius,
            blackPaint
        )
    }

    private fun drawRoundedAlignmentAndroid(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        moduleSize: Float,
        blackPaint: Paint,
        whitePaint: Paint
    ) {
        val outerSize = 5f * moduleSize
        val outerRadius = outerSize * 0.28f
        canvas.drawRoundRect(
            RectF(left, top, left + outerSize, top + outerSize),
            outerRadius,
            outerRadius,
            blackPaint
        )

        val gapInset = moduleSize
        val gapSize = 3f * moduleSize
        val gapRadius = gapSize * 0.24f
        canvas.drawRoundRect(
            RectF(left + gapInset, top + gapInset, left + gapInset + gapSize, top + gapInset + gapSize),
            gapRadius,
            gapRadius,
            whitePaint
        )

        val centerCx = left + 2.5f * moduleSize
        val centerCy = top + 2.5f * moduleSize
        canvas.drawCircle(centerCx, centerCy, moduleSize * 0.48f, blackPaint)
    }

    /**
     * Renders a 1024×1024 white-background PNG Bitmap containing ONLY the styled QR + quiet zone + UPI mark.
     */
    fun renderUpiQrPngBitmap(
        context: Context,
        upiLink: String,
        sizePx: Int = SHARE_PNG_SIZE_PX
    ): Bitmap {
        val matrix = UpiQrLogic.encodeQrMatrix(upiLink)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val logoDrawable = runCatching {
            ContextCompat.getDrawable(context, R.drawable.ic_upi_mark)?.mutate()
        }.getOrNull()
        drawGPayStyleQrOnAndroidCanvas(
            canvas = canvas,
            matrix = matrix,
            totalSizePx = sizePx,
            logoDrawable = logoDrawable
        )
        return bitmap
    }

    /**
     * Saves the 1024×1024 image-only PNG into `cacheDir/upi_qr/UPI-QR_<amount>.png`
     * after clearing files older than 24 hours.
     */
    fun saveUpiQrPngToCache(
        context: Context,
        upiLink: String,
        amount: BigDecimal?,
        sizePx: Int = SHARE_PNG_SIZE_PX
    ): File {
        UpiDevicePrefs.cleanupOldQrCacheFiles(context)
        val dir = UpiDevicePrefs.getQrCacheDir(context)
        val fileName = UpiQrLogic.buildShareFileName(amount)
        val outFile = File(dir, fileName)
        val bitmap = renderUpiQrPngBitmap(context, upiLink, sizePx)
        try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
        } finally {
            bitmap.recycle()
        }
        return outFile
    }

    /**
     * Builds an image-only Android share Intent via FileProvider.
     * STRICT (§6): NO EXTRA_TEXT, NO EXTRA_SUBJECT, NO caption — image only!
     */
    fun buildImageOnlyShareIntent(context: Context, pngFile: File): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, pngFile)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("UPI QR", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Renders, saves, and opens the Android share sheet with the QR PNG image only.
     */
    fun shareUpiQrImageOnly(
        context: Context,
        upiLink: String,
        amount: BigDecimal?
    ): Result<File> = runCatching {
        val file = saveUpiQrPngToCache(context, upiLink, amount)
        val sendIntent = buildImageOnlyShareIntent(context, file)
        val chooser = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
        file
    }
}

/**
 * Reusable GPay-style UPI QR White Card Composable (Guidelines §3 & §7).
 *
 * - White card: 280 × 280 dp default, radius 18 dp, padding 16 dp, 1 dp KwBorderStrong.
 * - Always pure black (#000000) on pure white (#FFFFFF) in both Dark & Light themes.
 * - 4-module quiet zone inside the 248 dp QR area (card padding does NOT count toward quiet zone).
 * - TalkBack label: `"UPI QR code for ₹1,450 to Shop UPI"`.
 * - Error fallback: `"Couldn't make the QR. Try again."` with **Retry**.
 */
@Composable
fun GPayStyledQrCard(
    upiLink: String,
    amount: BigDecimal?,
    accountLabel: String,
    modifier: Modifier = Modifier,
    cardSize: Dp = 280.dp,
    cardPadding: Dp = 16.dp
) {
    var retryNonce by remember { mutableIntStateOf(0) }
    val matrixResult = remember(upiLink, retryNonce) {
        runCatching { UpiQrLogic.encodeQrMatrix(upiLink) }
    }
    val talkBackDesc = remember(amount, accountLabel) {
        UpiQrLogic.formatQrTalkBackLabel(amount, accountLabel)
    }

    Surface(
        modifier = modifier
            .size(cardSize)
            .semantics(mergeDescendants = true) {
                contentDescription = talkBackDesc
            },
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = Color.White,
        border = BorderStroke(1.dp, KwBorderStrong),
        shadowElevation = 0.dp
    ) {
        val matrix = matrixResult.getOrNull()
        if (matrix == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(cardPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Couldn't make the QR. Try again.",
                    color = Color(0xFF141F1A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { retryNonce++ },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    border = BorderStroke(1.dp, KwPrimary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KwPrimary),
                    modifier = Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 44.dp)
                ) {
                    Text(
                        text = "Retry",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            val qrAreaDp = (cardSize - cardPadding * 2).coerceAtLeast(160.dp)
            val totalModules = matrix.size + (UpiQrLogic.QUIET_ZONE_MODULES * 2)
            val qrMatrixFraction = matrix.size.toFloat() / totalModules.toFloat()
            val padDiameterDp = qrAreaDp * qrMatrixFraction * UpiQrLogic.CENTER_PAD_DIAMETER_FRACTION
            val logoWidthDp = qrAreaDp * qrMatrixFraction * UpiQrLogic.CENTER_LOGO_DIAMETER_FRACTION

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(cardPadding)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val side = size.minDimension
                    val moduleSize = side / totalModules.toFloat()
                    val originX = (size.width - side) / 2f + UpiQrLogic.QUIET_ZONE_MODULES * moduleSize
                    val originY = (size.height - side) / 2f + UpiQrLogic.QUIET_ZONE_MODULES * moduleSize

                    // Pure white background inside canvas
                    drawRect(color = Color.White, size = size)

                    // 1. Rounded-square finder patterns (3 corners)
                    val finderCorners = listOf(
                        0 to 0,
                        (matrix.size - 7) to 0,
                        0 to (matrix.size - 7)
                    )
                    for ((fx, fy) in finderCorners) {
                        val left = originX + fx * moduleSize
                        val top = originY + fy * moduleSize

                        val outerSize = 7f * moduleSize
                        val outerR = outerSize * 0.30f
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(left, top),
                            size = Size(outerSize, outerSize),
                            cornerRadius = CornerRadius(outerR, outerR)
                        )

                        val gapSize = 5f * moduleSize
                        val gapR = gapSize * 0.26f
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(left + moduleSize, top + moduleSize),
                            size = Size(gapSize, gapSize),
                            cornerRadius = CornerRadius(gapR, gapR)
                        )

                        val coreSize = 3f * moduleSize
                        val coreR = coreSize * 0.28f
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(left + 2f * moduleSize, top + 2f * moduleSize),
                            size = Size(coreSize, coreSize),
                            cornerRadius = CornerRadius(coreR, coreR)
                        )
                    }

                    // 2. Rounded-square alignment patterns (5x5 each)
                    for ((cx, cy) in matrix.alignmentCenters) {
                        if (!UpiQrLogic.isVisibleAlignmentCenter(cx, cy, matrix.size)) continue
                        val left = originX + (cx - 2) * moduleSize
                        val top = originY + (cy - 2) * moduleSize

                        val outerSize = 5f * moduleSize
                        val outerR = outerSize * 0.28f
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(left, top),
                            size = Size(outerSize, outerSize),
                            cornerRadius = CornerRadius(outerR, outerR)
                        )

                        val gapSize = 3f * moduleSize
                        val gapR = gapSize * 0.24f
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(left + moduleSize, top + moduleSize),
                            size = Size(gapSize, gapSize),
                            cornerRadius = CornerRadius(gapR, gapR)
                        )

                        drawCircle(
                            color = Color.Black,
                            radius = moduleSize * 0.48f,
                            center = Offset(left + 2.5f * moduleSize, top + 2.5f * moduleSize)
                        )
                    }

                    // 3. Round-dot data modules (~90% diameter)
                    val dotRadius = (moduleSize * UpiQrLogic.MODULE_DOT_DIAMETER_FRACTION) / 2f
                    for (y in 0 until matrix.size) {
                        for (x in 0 until matrix.size) {
                            if (!matrix.isDark(x, y)) continue
                            if (UpiQrLogic.isFinderPatternModule(x, y, matrix.size)) continue
                            if (UpiQrLogic.isAlignmentPatternModule(x, y, matrix.alignmentCenters, matrix.size)) continue
                            if (UpiQrLogic.isInsideCenterLogoPad(x, y, matrix.size)) continue
                            drawCircle(
                                color = Color.Black,
                                radius = dotRadius,
                                center = Offset(
                                    originX + (x + 0.5f) * moduleSize,
                                    originY + (y + 0.5f) * moduleSize
                                )
                            )
                        }
                    }
                }

                // 4. White circular pad (~24% width) + crisp vector UPI mark (~19% width)
                Box(
                    modifier = Modifier
                        .size(padDiameterDp)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_upi_mark),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = logoWidthDp, height = logoWidthDp * 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * Empty placeholder card used on Quick QR when no amount is entered (§4.3).
 */
@Composable
fun EmptyAmountQrCard(
    message: String = "Enter an amount",
    modifier: Modifier = Modifier,
    cardSize: Dp = 280.dp
) {
    Surface(
        modifier = modifier.size(cardSize),
        shape = RoundedCornerShape(26.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE6ECE9)),
        shadowElevation = 6.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                color = KwTextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Framed QR Card matching the modern UPI QR design:
 * - Soft-shadow elevated pure white rounded card (26 dp radius)
 * - Header line: "Scan to pay with any UPI app" + authentic GPay & UPI chevron vector drawables
 * - 4 rounded grey L-shaped scanner corner brackets framing the QR matrix
 * - Pure black (#000000) round-dot QR with rounded-square finders & center white UPI mark on pure white (#FFFFFF)
 */
@Composable
fun FramedUpiQrCard(
    upiLink: String,
    amount: BigDecimal?,
    accountLabel: String,
    modifier: Modifier = Modifier,
    headerText: String = "Scan to pay with any UPI app",
    cardWidth: Dp = 276.dp
) {
    var retryNonce by remember { mutableIntStateOf(0) }
    val matrixResult = remember(upiLink, retryNonce) {
        runCatching { UpiQrLogic.encodeQrMatrix(upiLink) }
    }
    val talkBackDesc = remember(amount, accountLabel) {
        UpiQrLogic.formatQrTalkBackLabel(amount, accountLabel)
    }

    Surface(
        modifier = modifier
            .size(width = cardWidth, height = cardWidth + 24.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = talkBackDesc
            },
        shape = RoundedCornerShape(26.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECE9)),
        shadowElevation = 8.dp
    ) {
        val matrix = matrixResult.getOrNull()
        if (matrix == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Couldn't make the QR. Try again.",
                    color = Color(0xFF141F1A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { retryNonce++ },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    border = BorderStroke(1.dp, KwPrimary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KwPrimary),
                    modifier = Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 44.dp)
                ) {
                    Text(
                        text = "Retry",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            val qrFrameSize = (cardWidth - 28.dp).coerceAtLeast(164.dp)
            val totalModules = matrix.size + (UpiQrLogic.QUIET_ZONE_MODULES * 2)
            val qrMatrixFraction = matrix.size.toFloat() / totalModules.toFloat()
            val innerQrSide = (qrFrameSize - 10.dp).coerceAtLeast(154.dp)
            val padDiameterDp = innerQrSide * qrMatrixFraction * UpiQrLogic.CENTER_PAD_DIAMETER_FRACTION
            val logoWidthDp = innerQrSide * qrMatrixFraction * UpiQrLogic.CENTER_LOGO_DIAMETER_FRACTION

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .padding(top = 12.dp, bottom = 10.dp, start = 14.dp, end = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header: "Scan to pay with any UPI app" + crisp vector GPay & UPI chevrons
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = headerText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF52605B),
                        maxLines = 1
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_gpay_mark),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(15.dp)
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_upi_chevrons),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 10.dp, height = 12.dp)
                    )
                }

                // QR + 4 rounded grey L-shaped corner scanner brackets
                Box(
                    modifier = Modifier
                        .size(qrFrameSize)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 2.4.dp.toPx()
                        val arm = 22.dp.toPx()
                        val cornerR = 12.dp.toPx()
                        val inset = stroke / 2f + 1.dp.toPx()
                        val bracketColor = Color(0xFF96A1A1)
                        val w = size.width
                        val h = size.height

                        val strokeStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = stroke,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )

                        val tlPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(inset, inset + arm)
                            lineTo(inset, inset + cornerR)
                            quadraticTo(inset, inset, inset + cornerR, inset)
                            lineTo(inset + arm, inset)
                        }
                        drawPath(tlPath, color = bracketColor, style = strokeStyle)

                        val trPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(w - inset - arm, inset)
                            lineTo(w - inset - cornerR, inset)
                            quadraticTo(w - inset, inset, w - inset, inset + cornerR)
                            lineTo(w - inset, inset + arm)
                        }
                        drawPath(trPath, color = bracketColor, style = strokeStyle)

                        val blPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(inset, h - inset - arm)
                            lineTo(inset, h - inset - cornerR)
                            quadraticTo(inset, h - inset, inset + cornerR, h - inset)
                            lineTo(inset + arm, h - inset)
                        }
                        drawPath(blPath, color = bracketColor, style = strokeStyle)

                        val brPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(w - inset - arm, h - inset)
                            lineTo(w - inset - cornerR, h - inset)
                            quadraticTo(w - inset, h - inset, w - inset, h - inset - cornerR)
                            lineTo(w - inset, h - inset - arm)
                        }
                        drawPath(brPath, color = bracketColor, style = strokeStyle)
                    }

                    // Crisp pure black on pure white QR code inside brackets
                    Box(
                        modifier = Modifier
                            .size(innerQrSide)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val side = size.minDimension
                            val moduleSize = side / totalModules.toFloat()
                            val originX = (size.width - side) / 2f + UpiQrLogic.QUIET_ZONE_MODULES * moduleSize
                            val originY = (size.height - side) / 2f + UpiQrLogic.QUIET_ZONE_MODULES * moduleSize

                            drawRect(color = Color.White, size = size)

                            val finderCorners = listOf(
                                0 to 0,
                                (matrix.size - 7) to 0,
                                0 to (matrix.size - 7)
                            )
                            for ((fx, fy) in finderCorners) {
                                val left = originX + fx * moduleSize
                                val top = originY + fy * moduleSize

                                val outerSize = 7f * moduleSize
                                val outerR = outerSize * 0.30f
                                drawRoundRect(
                                    color = Color.Black,
                                    topLeft = Offset(left, top),
                                    size = Size(outerSize, outerSize),
                                    cornerRadius = CornerRadius(outerR, outerR)
                                )

                                val gapSize = 5f * moduleSize
                                val gapR = gapSize * 0.26f
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(left + moduleSize, top + moduleSize),
                                    size = Size(gapSize, gapSize),
                                    cornerRadius = CornerRadius(gapR, gapR)
                                )

                                val coreSize = 3f * moduleSize
                                val coreR = coreSize * 0.28f
                                drawRoundRect(
                                    color = Color.Black,
                                    topLeft = Offset(left + 2f * moduleSize, top + 2f * moduleSize),
                                    size = Size(coreSize, coreSize),
                                    cornerRadius = CornerRadius(coreR, coreR)
                                )
                            }

                            for ((cx, cy) in matrix.alignmentCenters) {
                                if (!UpiQrLogic.isVisibleAlignmentCenter(cx, cy, matrix.size)) continue
                                val left = originX + (cx - 2) * moduleSize
                                val top = originY + (cy - 2) * moduleSize

                                val outerSize = 5f * moduleSize
                                val outerR = outerSize * 0.28f
                                drawRoundRect(
                                    color = Color.Black,
                                    topLeft = Offset(left, top),
                                    size = Size(outerSize, outerSize),
                                    cornerRadius = CornerRadius(outerR, outerR)
                                )

                                val gapSize = 3f * moduleSize
                                val gapR = gapSize * 0.24f
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(left + moduleSize, top + moduleSize),
                                    size = Size(gapSize, gapSize),
                                    cornerRadius = CornerRadius(gapR, gapR)
                                )

                                drawCircle(
                                    color = Color.Black,
                                    radius = moduleSize * 0.48f,
                                    center = Offset(left + 2.5f * moduleSize, top + 2.5f * moduleSize)
                                )
                            }

                            val dotRadius = (moduleSize * UpiQrLogic.MODULE_DOT_DIAMETER_FRACTION) / 2f
                            for (y in 0 until matrix.size) {
                                for (x in 0 until matrix.size) {
                                    if (!matrix.isDark(x, y)) continue
                                    if (UpiQrLogic.isFinderPatternModule(x, y, matrix.size)) continue
                                    if (UpiQrLogic.isAlignmentPatternModule(x, y, matrix.alignmentCenters, matrix.size)) continue
                                    if (UpiQrLogic.isInsideCenterLogoPad(x, y, matrix.size)) continue
                                    drawCircle(
                                        color = Color.Black,
                                        radius = dotRadius,
                                        center = Offset(
                                            originX + (x + 0.5f) * moduleSize,
                                            originY + (y + 0.5f) * moduleSize
                                        )
                                    )
                                }
                            }
                        }

                        // Circular white pad + crisp UPI mark
                        Box(
                            modifier = Modifier
                                .size(padDiameterDp)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_upi_mark),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = logoWidthDp, height = logoWidthDp * 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean horizontal payment-app trust strip inside the UPI account card using crisp VectorDrawables:
 * BHIM▸   [GPay]   [PhonePe]   Paytm (NO UPI icon per user preference)
 */
@Composable
fun UpiAppsTrustStrip(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_bhim_logo_wordmark),
            contentDescription = "BHIM",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(16.dp)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_gpay_mark),
            contentDescription = "Google Pay",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(19.dp)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_phonepe_mark),
            contentDescription = "PhonePe",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(20.dp)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_paytm_mark),
            contentDescription = "Paytm",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(15.dp)
        )
    }
}

/**
 * Centered trust footer below the primary CTA:
 * [Shield Check] Powered by [UPI▸] • [NPCI▸] secure
 */
@Composable
fun PoweredByUpiNpciFooter(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(width = 12.dp, height = 14.dp)) {
            val w = size.width
            val h = size.height
            val shield = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.5f, 0f)
                lineTo(w * 0.96f, h * 0.18f)
                lineTo(w * 0.96f, h * 0.54f)
                quadraticTo(w * 0.96f, h * 0.84f, w * 0.5f, h)
                quadraticTo(w * 0.04f, h * 0.84f, w * 0.04f, h * 0.54f)
                lineTo(w * 0.04f, h * 0.18f)
                close()
            }
            drawPath(shield, color = Color(0xFF5A6B78))
            val check = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.28f, h * 0.50f)
                lineTo(w * 0.45f, h * 0.67f)
                lineTo(w * 0.74f, h * 0.35f)
            }
            drawPath(
                path = check,
                color = Color.White,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.5.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }
        Spacer(modifier = Modifier.size(5.dp))
        Text(
            text = "Powered by ",
            fontSize = 11.5.sp,
            color = Color(0xFF5F6E69)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_upi_logo_wordmark),
            contentDescription = "UPI",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(12.dp)
        )
        Text(
            text = "  •  ",
            fontSize = 11.5.sp,
            color = Color(0xFF8C9A95)
        )
        Image(
            painter = painterResource(id = R.drawable.ic_npci_wordmark),
            contentDescription = "NPCI",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(11.dp)
        )
        Text(
            text = " secure",
            fontSize = 11.5.sp,
            color = Color(0xFF5F6E69)
        )
    }
}


