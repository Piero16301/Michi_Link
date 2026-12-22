package com.pmorales.michi.link.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.caverock.androidsvg.SVG
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.pmorales.michi.link.data.model.CatBreed
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Builds circular SVG map markers matching `HomeMarkerBuilder.createSvgMarker` in `michi_link_mobile`:
 * - Outer soft drop shadow
 * - Colored border ring (`primary` for cat, `secondary` for base station)
 * - Surface container inner circle (`surfaceContainerHigh`)
 * - Clipped circular viewport with the cat's breed SVG (`assets/cats/<breed>.svg`) or `HugeIcons.strokeRoundedRadioTower`
 */
object WearMarkerBuilder {
    private val markerCache = mutableMapOf<String, BitmapDescriptor>()

    fun createCatMarker(
        context: Context,
        breed: CatBreed,
        borderColor: Color,
        bgColor: Color,
        density: Float,
    ): BitmapDescriptor? {
        val cacheKey =
            "cat_${breed.name}_${borderColor.toArgb()}_${bgColor.toArgb()}_$density"
        markerCache[cacheKey]?.let { return it }

        return try {
            val svg =
                context.assets.open(breed.assetPath).use { inputStream ->
                    SVG.getFromInputStream(inputStream)
                }
            val descriptor =
                renderSvgMarker(
                    svg = svg,
                    borderColor = borderColor,
                    bgColor = bgColor,
                    markerSizeDp = 42f,
                    contentSizeDp = 26f,
                    borderWidthDp = 2.2f,
                    density = density,
                )
            if (descriptor != null) {
                markerCache[cacheKey] = descriptor
            }
            descriptor
        } catch (_: Exception) {
            null
        }
    }

    fun createBaseStationMarker(
        borderColor: Color,
        bgColor: Color,
        iconColor: Color,
        density: Float,
    ): BitmapDescriptor? {
        val cacheKey =
            "base_${borderColor.toArgb()}_${bgColor.toArgb()}_${iconColor.toArgb()}_$density"
        markerCache[cacheKey]?.let { return it }

        return try {
            val hexColor = String.format("#%06X", 0xFFFFFF and iconColor.toArgb())
            val radioTowerSvgString = buildRadioTowerSvg(hexColor)
            val svg = SVG.getFromString(radioTowerSvgString)
            val descriptor =
                renderSvgMarker(
                    svg = svg,
                    borderColor = borderColor,
                    bgColor = bgColor,
                    markerSizeDp = 48f,
                    contentSizeDp = 28f,
                    borderWidthDp = 2.6f,
                    density = density,
                )
            if (descriptor != null) {
                markerCache[cacheKey] = descriptor
            }
            descriptor
        } catch (_: Exception) {
            null
        }
    }

    private fun renderSvgMarker(
        svg: SVG,
        borderColor: Color,
        bgColor: Color,
        markerSizeDp: Float,
        contentSizeDp: Float,
        borderWidthDp: Float,
        density: Float,
    ): BitmapDescriptor? {
        val targetSizePx = (markerSizeDp * density).roundToInt().coerceAtLeast(32)
        val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)

        val center = markerSizeDp / 2f
        val radius = (markerSizeDp / 2f) - 4f

        val shadowPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(72, 0, 0, 0)
                maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL)
            }

        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor.toArgb()
                style = Paint.Style.FILL
            }

        val bgPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor.toArgb()
                style = Paint.Style.FILL
            }

        // Draw shadow, outer border circle, and inner background circle
        canvas.drawCircle(center, center + 1.8f, radius, shadowPaint)
        canvas.drawCircle(center, center, radius, borderPaint)
        canvas.drawCircle(center, center, radius - borderWidthDp, bgPaint)

        // Clip to inner circle and render centered SVG
        val innerRadius = radius - borderWidthDp
        val clipPath =
            Path().apply {
                addOval(
                    RectF(
                        center - innerRadius,
                        center - innerRadius,
                        center + innerRadius,
                        center + innerRadius,
                    ),
                    Path.Direction.CW,
                )
            }

        val picture = svg.renderToPicture()
        val srcWidth =
            if (picture.width > 0) {
                picture.width.toFloat()
            } else {
                svg.documentWidth.takeIf { it > 0 } ?: 24f
            }
        val srcHeight =
            if (picture.height > 0) {
                picture.height.toFloat()
            } else {
                svg.documentHeight.takeIf { it > 0 } ?: 24f
            }
        val scale = contentSizeDp / max(srcWidth, srcHeight)
        val dx = center - (srcWidth * scale) / 2f
        val dy = center - (srcHeight * scale) / 2f

        canvas.save()
        canvas.clipPath(clipPath)
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.drawPicture(picture)
        canvas.restore()

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    /**
     * Exact SVG paths from `HugeIcons.strokeRoundedRadioTower` used in `michi_link_mobile`.
     */
    private fun buildRadioTowerSvg(hexColor: String): String =
        """
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
            <circle cx="11.9922" cy="8.65723" r="2" stroke="$hexColor" stroke-width="2.0"/>
            <path d="M15.5277 12.1931C17.4803 10.2405 17.4803 7.07469 15.5277 5.12207M8.45665 12.1931C6.50403 10.2405 6.50403 7.07469 8.45665 5.12207" stroke="$hexColor" stroke-width="2.0" stroke-linecap="round"/>
            <path d="M17.649 14.3137C20.7732 11.1895 20.7732 6.12419 17.649 3M6.33533 14.3137C3.21114 11.1895 3.21114 6.12419 6.33533 3" stroke="$hexColor" stroke-width="2.0" stroke-linecap="round"/>
            <path d="M11.9922 11V21M8.49219 21H15.4922" stroke="$hexColor" stroke-width="2.0" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
        """.trimIndent()
}
