package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.InkColorSuggester
import com.example.model.DoodleSerializer
import com.example.model.DoodleStroke
import com.example.model.TicketDraft
import com.example.ui.audio.TactileSoundEngine
import com.example.ui.theme.CourierPrimeFamily
import java.util.Locale

private fun hsvToColor(hue: Float, sat: Float, value: Float): Color {
    val hsv = floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun colorToHex6(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return "%02X%02X%02X".format(Locale.US, r, g, b)
}

private fun parseHexColor(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return null
    return runCatching { Color(android.graphics.Color.parseColor("#$clean")) }.getOrNull()
}

private fun colorToHsv(color: Color): Triple<Float, Float, Float> {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (color.red * 255f).toInt().coerceIn(0, 255),
        (color.green * 255f).toInt().coerceIn(0, 255),
        (color.blue * 255f).toInt().coerceIn(0, 255),
        hsv
    )
    return Triple(hsv[0], hsv[1], hsv[2])
}

/**
 * Interactive freehand doodle pad layered over the ticket back's ruled paper,
 * with smooth brush-size control, RGB hue/shade bars, and subtle curated swatches.
 */
@Composable
fun DoodlePadDialog(
    draft: TicketDraft,
    onSave: (serializedDoodles: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialStrokes = remember(draft.doodlesSerialized) {
        DoodleSerializer.deserialize(draft.doodlesSerialized)
    }
    val committedStrokes = remember {
        mutableStateListOf<DoodleStroke>().apply { addAll(initialStrokes) }
    }
    // Undo only appears for unsaved strokes drawn since opening or saving
    var savedBaselineCount by remember(draft.doodlesSerialized) { mutableIntStateOf(initialStrokes.size) }
    val activePoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    var hue by remember { mutableFloatStateOf(24f) }
    var valueShade by remember { mutableFloatStateOf(0.28f) }
    var saturation by remember { mutableFloatStateOf(0.45f) }
    var selectedHex by remember { mutableStateOf("3E2D22") }
    var brushSizeDp by remember { mutableFloatStateOf(3.0f) }

    var suggestedHexes by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(draft.id, draft.templateType, draft.colorTheme, draft.moodTag) {
        val fetched = InkColorSuggester.suggestColorsForTicket(draft)
        if (fetched.isNotEmpty()) {
            suggestedHexes = fetched
        }
    }

    val currentColor = remember(selectedHex) {
        parseHexColor(selectedHex) ?: hsvToColor(hue, saturation, valueShade)
    }
    val canUndo = committedStrokes.size > savedBaselineCount

    fun applyHsv(newHue: Float, newSat: Float, newVal: Float) {
        hue = newHue.coerceIn(0f, 360f)
        saturation = newSat.coerceIn(0f, 1f)
        valueShade = newVal.coerceIn(0f, 1f)
        selectedHex = colorToHex6(hsvToColor(hue, saturation, valueShade))
    }

    fun selectHexSwatch(hex: String) {
        val clean = hex.trim().removePrefix("#").uppercase(Locale.US)
        val parsed = parseHexColor(clean) ?: return
        val (h, s, v) = colorToHsv(parsed)
        hue = h
        saturation = s
        valueShade = v
        selectedHex = clean
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INK SKETCH · BACK",
                            fontFamily = CourierPrimeFamily,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Sign or doodle on your ticket",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close doodle pad",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Drawing Canvas matched to ruled ticket back aesthetic
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = draft.colorTheme.background,
                    border = BorderStroke(1.5.dp, draft.colorTheme.border),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.45f)
                        .testTag("doodle_pad_canvas")
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val lineCount = 6
                        val lineStepDp = maxHeight / (lineCount + 0.5f)

                        // Subtle ruled lines background
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = size.height / (lineCount + 0.5f)
                            for (i in 1..lineCount) {
                                val y = i * step
                                drawLine(
                                    color = draft.colorTheme.border.copy(alpha = 0.45f),
                                    start = Offset(16.dp.toPx(), y),
                                    end = Offset(size.width - 16.dp.toPx(), y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }

                        // Subtle existing typed back note preview behind doodles
                        if (draft.backSideNote.isNotBlank()) {
                            Text(
                                text = draft.backSideNote,
                                fontFamily = FontFamily.Serif,
                                fontSize = 13.sp,
                                lineHeight = lineStepDp.value.sp,
                                color = draft.colorTheme.ink.copy(alpha = 0.25f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = (lineStepDp * 0.18f))
                            )
                        }

                        // Freehand gesture drawing layer
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(selectedHex, brushSizeDp) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            activePoints.clear()
                                            activePoints.add(nx to ny)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val last = activePoints.lastOrNull()
                                            if (last == null || kotlin.math.hypot(nx - last.first, ny - last.second) > 0.008f) {
                                                activePoints.add(nx to ny)
                                            }
                                        },
                                        onDragEnd = {
                                            if (activePoints.size >= 2) {
                                                committedStrokes.add(
                                                    DoodleStroke(
                                                        colorHex = selectedHex,
                                                        widthDp = brushSizeDp,
                                                        points = activePoints.toList()
                                                    )
                                                )
                                            }
                                            activePoints.clear()
                                        },
                                        onDragCancel = {
                                            activePoints.clear()
                                        }
                                    )
                                }
                        ) {
                            committedStrokes.forEach { stroke ->
                                if (stroke.points.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(stroke.points[0].first * size.width, stroke.points[0].second * size.height)
                                        for (i in 1 until stroke.points.size) {
                                            lineTo(stroke.points[i].first * size.width, stroke.points[i].second * size.height)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = stroke.color.copy(alpha = 0.92f),
                                        style = Stroke(
                                            width = stroke.widthDp.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                            if (activePoints.size >= 2) {
                                val path = Path().apply {
                                    moveTo(activePoints[0].first * size.width, activePoints[0].second * size.height)
                                    for (i in 1 until activePoints.size) {
                                        lineTo(activePoints[i].first * size.width, activePoints[i].second * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = currentColor.copy(alpha = 0.92f),
                                    style = Stroke(
                                        width = brushSizeDp.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }

                        // Single-line prompt resting cleanly above rule #3 (never intersecting a line)
                        if (committedStrokes.isEmpty() && activePoints.isEmpty()) {
                            Text(
                                text = "Draw your signature or sketch here",
                                fontFamily = FontFamily.Serif,
                                fontSize = 13.sp,
                                color = draft.colorTheme.mutedInk.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = (lineStepDp * 3f) - 21.dp)
                                    .padding(horizontal = 20.dp)
                            )
                        }
                    }
                }

                // RGB Spectrum Color Bar + Shade Bar
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(currentColor)
                                .border(2.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f), CircleShape)
                        )
                        RgbHueSlider(
                            hue = hue,
                            onHueChange = { newHue ->
                                applyHsv(newHue, newSat = 0.85f.coerceAtLeast(saturation), newVal = valueShade.coerceAtLeast(0.35f))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doodle_rgb_hue_bar")
                        )
                    }

                    // Brightness / Tone slider for the picked hue (lets user get dark espresso ink, pastels, pure black, etc.)
                    RgbShadeSlider(
                        hue = hue,
                        saturation = saturation,
                        shade = valueShade,
                        onShadeChange = { newVal ->
                            applyHsv(hue, saturation, newVal)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doodle_rgb_shade_bar")
                    )

                    // Subtle recommended ink swatches (shown silently when ready, zero AI mention)
                    if (suggestedHexes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Swatches",
                                fontFamily = CourierPrimeFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            suggestedHexes.forEach { hex ->
                                val swatchColor = parseHexColor(hex) ?: return@forEach
                                val selected = selectedHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Black.copy(alpha = 0.14f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectHexSwatch(hex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected swatch",
                                            tint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Continuous Brush Size Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Brush",
                        fontFamily = CourierPrimeFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = brushSizeDp,
                        onValueChange = { brushSizeDp = it },
                        valueRange = 1.5f..12.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doodle_brush_size_slider")
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size((brushSizeDp * 1.45f).coerceIn(4f, 18f).dp)
                                .clip(CircleShape)
                                .background(currentColor)
                        )
                    }
                }

                // Action Row: Undo (only for unsaved strokes in current edit), Clear, Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canUndo) {
                        IconButton(
                            onClick = {
                                if (committedStrokes.size > savedBaselineCount) {
                                    committedStrokes.removeAt(committedStrokes.lastIndex)
                                }
                            },
                            modifier = Modifier.testTag("doodle_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo stroke",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    if (committedStrokes.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                committedStrokes.clear()
                                savedBaselineCount = 0
                            },
                            modifier = Modifier.testTag("doodle_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Clear doodle",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            savedBaselineCount = committedStrokes.size
                            TactileSoundEngine.play(context, TactileSoundEngine.Cue.STAMP_THUD)
                            onSave(DoodleSerializer.serialize(committedStrokes))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("doodle_save_button")
                    ) {
                        Text("Save Ink")
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbHueSlider(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val spectrumColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onHueChange(fraction * 360f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onHueChange(fraction * 360f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(50))
        ) {
            drawRect(brush = Brush.horizontalGradient(spectrumColors))
            val thumbX = (hue / 360f).coerceIn(0f, 1f) * size.width
            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 9.dp.toPx(),
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

@Composable
private fun RgbShadeSlider(
    hue: Float,
    saturation: Float,
    shade: Float,
    onShadeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val startColor = remember(hue, saturation) { hsvToColor(hue, saturation, 0.08f) }
    val midColor = remember(hue, saturation) { hsvToColor(hue, saturation, 0.55f) }
    val endColor = remember(hue, saturation) { hsvToColor(hue, saturation, 1.0f) }

    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                    onShadeChange(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                    onShadeChange(fraction)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
        ) {
            drawRect(brush = Brush.horizontalGradient(listOf(startColor, midColor, endColor)))
            val thumbX = shade.coerceIn(0f, 1f) * size.width
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 6.dp.toPx(),
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}
