package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KwBorderStrong
import com.example.upi.UpiQrLogic

/**
 * Genuine ISO/IEC 18004 scannable QR code Canvas renderer backed by ZXing Level H
 * with a 4-module quiet zone and pure high-contrast output.
 */
@Composable
fun QrCodeView(
    data: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    qrColor: Color = Color.Black,
    backgroundColor: Color = Color.White
) {
    val matrix = remember(data) {
        if (data.isBlank()) null else runCatching { UpiQrLogic.encodeQrMatrix(data) }.getOrNull()
    }

    Box(
        modifier = modifier
            .then(if (modifier == Modifier) Modifier.size(size) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
            .border(1.dp, KwBorderStrong, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (matrix != null) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val quiet = UpiQrLogic.QUIET_ZONE_MODULES
                val totalModules = matrix.size + (quiet * 2)
                val side = this.size.minDimension
                val moduleSize = side / totalModules.toFloat()
                val originX = (this.size.width - side) / 2f + quiet * moduleSize
                val originY = (this.size.height - side) / 2f + quiet * moduleSize

                drawRect(color = backgroundColor, size = this.size)
                for (y in 0 until matrix.size) {
                    for (x in 0 until matrix.size) {
                        if (matrix.isDark(x, y)) {
                            drawRect(
                                color = qrColor,
                                topLeft = Offset(originX + x * moduleSize, originY + y * moduleSize),
                                size = Size(moduleSize + 0.5f, moduleSize + 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}
