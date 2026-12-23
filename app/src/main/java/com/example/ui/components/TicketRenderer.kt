package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.TicketDraft
import com.example.model.TicketTemplateType
import com.example.ui.theme.TicketMemoriesTheme

@Composable
fun TicketArtwork(
    draft: TicketDraft,
    modifier: Modifier = Modifier,
    enablePhotoPanZoom: Boolean = false,
    onPhotoTransform: ((Float, Float, Float) -> Unit)? = null
) {
    val edgeShape = ticketEdgeShape(draft.edgeStyle)
    Box(modifier = modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalTicketPhotoFilter provides draft.effectivePhotoFilter) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (edgeShape != null) Modifier.clip(edgeShape) else Modifier)
            ) {
                when (draft.templateType) {
                    TicketTemplateType.CINEMA -> CinemaTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.TRAVEL -> TravelTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.FRIENDSHIP -> FriendshipTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.LOVE -> LoveTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.CONCERT -> ConcertTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.PHOTO_BOOTH -> PhotoBoothTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.BIRTHDAY -> BirthdayTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.ADVENTURE -> AdventureTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.COUPLE -> CoupleTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.FESTIVAL -> FestivalTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.FIRST_MEETING -> FirstMeetingTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.POLAROID -> PolaroidTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.RETRO_TRAIN -> RetroTrainTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.EVERYDAY -> EverydayTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                    TicketTemplateType.CUSTOM_BLANK -> CustomBlankTicketLayout(draft, enablePhotoPanZoom, onPhotoTransform)
                }
                PaperTextureOverlay(
                    texture = draft.paperTexture,
                    modifier = Modifier.matchParentSize()
                )
                FoilBorderOverlay(
                    style = draft.foilBorder,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        WashiAndStickerOverlay(
            config = draft.washiConfig,
            modifier = Modifier.matchParentSize()
        )
        if (draft.isUpcomingEvent && draft.eventDateEpochMs != null) {
            CountdownCornerBadge(
                draft = draft,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
        if (draft.moodTag != com.example.model.TicketMoodTag.NONE) {
            MoodTagPill(
                mood = draft.moodTag,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            )
        }
        if (draft.waxSeal != com.example.model.WaxSealColor.NONE) {
            WaxSealStamp(
                color = draft.waxSeal,
                emblem = draft.waxEmblem,
                initialChar = draft.names.ifBlank { draft.title },
                size = 42.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            )
        }
    }
}

/**
 * Hosts a composable ticket inside a standard Android View so we can capture a crisp,
 * chrome-free, high-resolution Bitmap directly for PNG, JPEG, and PDF exports.
 */
@Composable
fun CapturableTicketContainer(
    draft: TicketDraft,
    modifier: Modifier = Modifier,
    onViewReady: (View) -> Unit
) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            ComposeView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                onViewReady(this)
            }
        },
        update = { composeView ->
            composeView.setContent {
                TicketMemoriesTheme {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    ) {
                        TicketArtwork(draft = draft)
                    }
                }
            }
            onViewReady(composeView)
        }
    )
}

fun captureViewToHighResBitmap(view: View, scaleFactor: Float = 2f): Bitmap? {
    if (view.width <= 0 || view.height <= 0) return null
    val w = (view.width * scaleFactor).toInt().coerceAtMost(2400)
    val actualScale = w.toFloat() / view.width.toFloat()
    val h = (view.height * actualScale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.TRANSPARENT)
    canvas.scale(actualScale, actualScale)
    view.draw(canvas)
    return bitmap
}
