package com.pmorales.michi.link.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Curved stadium clock pill matching native Google Maps for Wear OS 7:
 * - Floating black capsule pill (`Color.Black`, alpha 0.94) along an arc concentric with the circular watch display.
 * - Tight, snug margins matching Google Maps (only ~18dp radial thickness, ~2dp top inset, and ~9.5dp side padding).
 * - Text rendered along the circular arc with each glyph individually positioned and tilted along the radial tangent,
 *   guaranteeing crisp readability, exact letter spacing, and zero glyph overlapping or Skia path truncation.
 */
@Composable
fun CurvedClockPill(
    modifier: Modifier = Modifier,
    topInset: Float = 4f, // dp from screen top bezel (safe buffer from physical edge)
    pillHeight: Float = 18f, // dp radial thickness (hugs text with tight ~3.5dp top/bottom margins)
    fontSizeSp: Float = 13.5f,
    sidePaddingDp: Float = 9.5f, // dp arc margin from text outer edges to rounded pill cap tip (exact match to Google Maps)
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var currentTimeText by remember { mutableStateOf("") }

    LaunchedEffect(context) {
        while (true) {
            val is24Hour = DateFormat.is24HourFormat(context)
            val pattern = if (is24Hour) "HH:mm" else "h:mm"
            currentTimeText = DateFormat.format(pattern, Date()).toString()
            delay(1_000L)
        }
    }

    val cappedFontScale = density.fontScale.coerceAtMost(1.15f)
    val topInsetPx = with(density) { topInset.dp.toPx() }
    val fontSizePx = with(density) { (fontSizeSp * cappedFontScale).dp.toPx() }
    val pillHeightPx = maxOf(with(density) { pillHeight.dp.toPx() }, fontSizePx * 1.38f)
    val charSpacingPx = with(density) { 1.0.dp.toPx() }
    val sidePaddingPx = with(density) { sidePaddingDp.dp.toPx() }

    val textPaint = remember(fontSizePx) {
        Paint().apply {
            isAntiAlias = true
            color = AndroidColor.WHITE
            textSize = fontSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val screenRadiusPx = minOf(size.width, size.height) / 2f

        val rOuter = (screenRadiusPx - topInsetPx).coerceAtLeast(10f)
        val rInner = (rOuter - pillHeightPx).coerceAtLeast(1f)
        val rMid = (rOuter + rInner) / 2f
        val capR = pillHeightPx / 2f

        val textLen = currentTimeText.length
        val charWidths = FloatArray(textLen) { i ->
            textPaint.measureText(currentTimeText, i, i + 1)
        }
        val totalTextWidth = if (textLen > 0) {
            charWidths.sum() + charSpacingPx * (textLen - 1)
        } else {
            with(density) { 36.dp.toPx() }
        }

        // Calculate dynamic pill half-angle based on text width + snug side margin
        val textHalfAngleRad = (totalTextWidth / 2f) / rMid
        val textHalfAngleDeg = (textHalfAngleRad * 180.0 / Math.PI).toFloat()
        val sideMarginDeg = (sidePaddingPx / rMid * 180.0 / Math.PI).toFloat()
        val pillHalfAngleDeg = textHalfAngleDeg + sideMarginDeg

        // Round stroke cap adds an angular extension of arcsin(capR / rMid)
        val capAngleRad = asin((capR / rMid).coerceIn(0.01f, 0.99f))
        val capAngleDeg = (capAngleRad * 180.0 / Math.PI).toFloat()
        val strokeHalfAngleDeg = (pillHalfAngleDeg - capAngleDeg).coerceAtLeast(0.1f)

        // 1. Draw solid dark capsule along the circular arc rMid with rounded caps
        drawArc(
            color = Color.Black.copy(alpha = 0.94f),
            startAngle = 270f - strokeHalfAngleDeg,
            sweepAngle = 2f * strokeHalfAngleDeg,
            useCenter = false,
            topLeft = Offset(cx - rMid, cy - rMid),
            size = Size(rMid * 2f, rMid * 2f),
            style = Stroke(width = pillHeightPx, cap = StrokeCap.Round),
        )

        // 2. Draw curved oblique time text along the exact same circular arc
        if (currentTimeText.isNotEmpty()) {
            val fm = textPaint.fontMetrics
            val vOffset = -(fm.ascent + fm.descent) / 2f

            val canvas = drawContext.canvas.nativeCanvas
            var currentOffset = -totalTextWidth / 2f

            for (i in 0 until textLen) {
                val charW = charWidths[i]
                val charCenterOffset = currentOffset + charW / 2f
                currentOffset += charW + charSpacingPx

                // Angle along circular arc in radians & degrees
                val angleRad = charCenterOffset / rMid
                val angleDeg = (angleRad * 180.0 / Math.PI).toFloat()

                // Screen coordinates on the circular arc (top is 270 degrees)
                val screenAngleRad = (270.0 + angleDeg) * Math.PI / 180.0
                val px = (cx + rMid * cos(screenAngleRad)).toFloat()
                val py = (cy + rMid * sin(screenAngleRad)).toFloat()

                canvas.save()
                canvas.translate(px, py)
                canvas.rotate(angleDeg)
                canvas.drawText(
                    currentTimeText,
                    i,
                    i + 1,
                    0f,
                    vOffset,
                    textPaint,
                )
                canvas.restore()
            }
        }
    }
}
