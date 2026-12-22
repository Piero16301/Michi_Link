package com.pmorales.michi.link.ui.components

import android.graphics.Picture
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG
import com.pmorales.michi.link.data.model.CatBreed
import kotlin.math.max

private val svgPictureCache = mutableMapOf<CatBreed, Picture>()

@Composable
fun CatBreedSvgImage(
    breed: CatBreed,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val context = LocalContext.current
    val picture =
        remember(breed) {
            svgPictureCache[breed] ?: run {
                try {
                    context.assets.open(breed.assetPath).use { stream ->
                        val svg = SVG.getFromInputStream(stream)
                        svg.renderToPicture().also { svgPictureCache[breed] = it }
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }

    Canvas(modifier = modifier.size(size)) {
        val pic = picture ?: return@Canvas
        val srcW = if (pic.width > 0) pic.width.toFloat() else 128f
        val srcH = if (pic.height > 0) pic.height.toFloat() else 128f
        val scale = this.size.minDimension / max(srcW, srcH)
        val dx = (this.size.width - srcW * scale) / 2f
        val dy = (this.size.height - srcH * scale) / 2f

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.translate(dx, dy)
            native.scale(scale, scale)
            native.drawPicture(pic)
            native.restore()
        }
    }
}
