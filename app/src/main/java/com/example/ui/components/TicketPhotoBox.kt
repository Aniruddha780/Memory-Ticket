package com.example.ui.components

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

private val MonochromeMatrix = ColorMatrix().apply { setToSaturation(0f) }

private val SubtleVintageWarmMatrix = ColorMatrix(
    floatArrayOf(
        1.03f, 0f, 0f, 0f, 6f,
        0f, 0.99f, 0f, 0f, 2f,
        0f, 0f, 0.92f, 0f, -4f,
        0f, 0f, 0f, 1f, 0f
    )
)

@Composable
fun TicketPhotoFrame(
    photoPath: String?,
    @DrawableRes fallbackRes: Int,
    monochrome: Boolean,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    contentDescription: String,
    modifier: Modifier = Modifier,
    placeholderBg: Color = Color(0xFFE7DDD0),
    enablePanZoom: Boolean = false,
    onTransform: ((newScale: Float, newOffsetX: Float, newOffsetY: Float) -> Unit)? = null
) {
    val context = LocalContext.current
    val providedFilter = LocalTicketPhotoFilter.current
    val filter = when {
        providedFilter != null && providedFilter != com.example.model.PhotoFilterStyle.ORIGINAL -> {
            ColorFilter.colorMatrix(ColorMatrix(providedFilter.colorMatrixValues()))
        }
        monochrome -> ColorFilter.colorMatrix(MonochromeMatrix)
        else -> ColorFilter.colorMatrix(SubtleVintageWarmMatrix)
    }

    val gestureMod = if (enablePanZoom && onTransform != null) {
        Modifier.pointerInput(scale, offsetX, offsetY) {
            detectTransformGestures { _, pan, zoom, _ ->
                val updatedScale = (scale * zoom).coerceIn(1f, 3.2f)
                val maxOffset = 180f * (updatedScale - 1f) + 60f
                val updatedX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                val updatedY = (offsetY + pan.y).coerceIn(-maxOffset, maxOffset)
                onTransform(updatedScale, updatedX, updatedY)
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .background(placeholderBg)
            .clipToBounds()
            .then(gestureMod)
    ) {
        val model: Any = when {
            photoPath.isNullOrBlank() -> fallbackRes
            photoPath.startsWith("content://") || photoPath.startsWith("file://") -> Uri.parse(photoPath)
            else -> File(photoPath).takeIf { it.exists() } ?: fallbackRes
        }

        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(model)
                .allowHardware(false) // Needed for clean Bitmap export rendering!
                .crossfade(false)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            colorFilter = filter,
            placeholder = painterResource(fallbackRes),
            error = painterResource(fallbackRes),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
        )
    }
}
