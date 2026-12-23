package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LocationGeocoderCache
import com.example.model.TicketDraft
import com.example.model.TicketMoodTag
import com.example.ui.theme.CourierPrimeFamily
import kotlin.math.hypot

private data class MapPin(
    val ticket: TicketDraft,
    val lat: Double,
    val lon: Double
)

// Simplified equirectangular continent silhouettes (lon, lat) for warm vintage atlas styling
private val ContinentPolygons: List<List<Pair<Float, Float>>> = listOf(
    // North America
    listOf(-168f to 66f, -140f to 70f, -95f to 70f, -64f to 60f, -55f to 48f, -72f to 40f, -81f to 25f, -97f to 22f, -83f to 9f, -92f to 14f, -110f to 24f, -124f to 40f, -135f to 58f),
    // South America
    listOf(-78f to 10f, -60f to 8f, -35f to -6f, -40f to -22f, -58f to -38f, -68f to -54f, -74f to -45f, -71f to -18f, -81f to -5f),
    // Europe
    listOf(-9f to 37f, -9f to 43f, -2f to 48f, 6f to 54f, 15f to 68f, 30f to 70f, 36f to 58f, 30f to 46f, 23f to 37f, 12f to 42f, 2f to 41f),
    // Africa
    listOf(-17f to 15f, -6f to 36f, 11f to 37f, 32f to 31f, 44f to 12f, 51f to 11f, 40f to -15f, 30f to -33f, 18f to -34f, 12f to -16f, 8f to 4f, -12f to 6f),
    // Asia
    listOf(28f to 41f, 40f to 68f, 100f to 74f, 170f to 66f, 142f to 54f, 130f to 36f, 122f to 24f, 109f to 12f, 102f to 2f, 92f to 18f, 77f to 8f, 68f to 23f, 56f to 25f, 40f to 16f, 34f to 32f),
    // Japan / UK / Iceland dots
    listOf(130f to 31f, 135f to 34f, 141f to 39f, 144f to 44f, 139f to 40f, 133f to 33f),
    // Australia
    listOf(114f to -22f, 129f to -12f, 142f to -11f, 153f to -27f, 148f to -38f, 132f to -32f, 115f to -34f)
)

/**
 * Pan-and-zoom vintage parchment atlas showing saved tickets pinned by location.
 */
@Composable
fun MemoriesPinMapView(
    tickets: List<TicketDraft>,
    onOpenTicket: (TicketDraft) -> Unit,
    onCacheCoordinates: (Long, Double, Double) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedCoords = remember { mutableStateMapOf<Long, Pair<Double, Double>>() }
    var selectedTicket by remember { mutableStateOf<TicketDraft?>(null) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    // Seed from cached coordinates and resolve missing ones gently on-device
    LaunchedEffect(tickets) {
        tickets.forEach { t ->
            if (t.latitude != null && t.longitude != null) {
                resolvedCoords[t.id] = t.latitude to t.longitude
            } else if (t.id !in resolvedCoords && t.location.isNotBlank()) {
                val coords = LocationGeocoderCache.resolve(context, t.location)
                if (coords != null) {
                    resolvedCoords[t.id] = coords
                    onCacheCoordinates(t.id, coords.first, coords.second)
                }
            }
        }
    }

    val pins = remember(tickets, resolvedCoords.size) {
        tickets.mapNotNull { t ->
            val ll = resolvedCoords[t.id] ?: return@mapNotNull null
            MapPin(t, ll.first, ll.second)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Atlas info header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Explore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${pins.size} PINNED · ${tickets.size - pins.size} UNMAPPED",
                    fontFamily = CourierPrimeFamily,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Pinch & drag",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Vintage Parchment Atlas Canvas
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFFE9DEC9),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .testTag("memories_pin_map")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4.2f)
                                zoom = nextZoom
                                val maxOffsetX = size.width * (nextZoom - 1f) * 0.55f
                                val maxOffsetY = size.height * (nextZoom - 1f) * 0.55f
                                panX = (panX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                panY = (panY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                            }
                        }
                        .pointerInput(pins, zoom, panX, panY) {
                            detectTapGestures { tapOffset ->
                                val mapW = size.width * zoom
                                val mapH = size.height * zoom
                                val originX = (size.width - mapW) / 2f + panX
                                val originY = (size.height - mapH) / 2f + panY
                                var closest: TicketDraft? = null
                                var bestDist = 42.dp.toPx()
                                pins.forEach { pin ->
                                    val px = originX + ((pin.lon.toFloat() + 180f) / 360f) * mapW
                                    val py = originY + ((90f - pin.lat.toFloat()) / 180f) * mapH
                                    val d = hypot(tapOffset.x - px, tapOffset.y - py)
                                    if (d < bestDist) {
                                        bestDist = d
                                        closest = pin.ticket
                                    }
                                }
                                selectedTicket = closest
                            }
                        }
                ) {
                    // Warm ocean gradient backdrop
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFF2E8D4), Color(0xFFE1D2B6), Color(0xFFD2BFA0)),
                            center = Offset(size.width * 0.5f, size.height * 0.48f),
                            radius = size.maxDimension * 0.78f
                        )
                    )

                    val mapW = size.width * zoom
                    val mapH = size.height * zoom
                    val originX = (size.width - mapW) / 2f + panX
                    val originY = (size.height - mapH) / 2f + panY

                    // Graticule (lat/lon gridlines)
                    val gridColor = Color(0xFF9F8769).copy(alpha = 0.24f)
                    for (lon in -150..150 step 30) {
                        val x = originX + ((lon + 180f) / 360f) * mapW
                        drawLine(gridColor, Offset(x, originY), Offset(x, originY + mapH), strokeWidth = 1f)
                    }
                    for (lat in -60..60 step 30) {
                        val y = originY + ((90f - lat) / 180f) * mapH
                        drawLine(
                            color = if (lat == 0) Color(0xFF8C6247).copy(alpha = 0.35f) else gridColor,
                            start = Offset(originX, y),
                            end = Offset(originX + mapW, y),
                            strokeWidth = if (lat == 0) 1.5f else 1f
                        )
                    }

                    // Continents
                    val landColor = Color(0xFFCBB593)
                    val coastColor = Color(0xFF7D6247).copy(alpha = 0.55f)
                    ContinentPolygons.forEach { poly ->
                        val path = Path()
                        poly.forEachIndexed { idx, (lon, lat) ->
                            val x = originX + ((lon + 180f) / 360f) * mapW
                            val y = originY + ((90f - lat) / 180f) * mapH
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        drawPath(path, color = landColor)
                        drawPath(path, color = coastColor, style = Stroke(width = 1.2.dp.toPx()))
                    }

                    // Subtle compass rose in bottom-left
                    val roseX = 36.dp.toPx()
                    val roseY = size.height - 36.dp.toPx()
                    val roseR = 16.dp.toPx()
                    drawCircle(Color(0xFF7D6247).copy(alpha = 0.35f), roseR, Offset(roseX, roseY), style = Stroke(1.2.dp.toPx()))
                    drawLine(Color(0xFF8E2E2B).copy(alpha = 0.7f), Offset(roseX, roseY - roseR * 1.15f), Offset(roseX, roseY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color(0xFF7D6247).copy(alpha = 0.55f), Offset(roseX - roseR, roseY), Offset(roseX + roseR, roseY), strokeWidth = 1.2.dp.toPx())

                    // Draw Ticket Pins
                    pins.forEach { pin ->
                        val px = originX + ((pin.lon.toFloat() + 180f) / 360f) * mapW
                        val py = originY + ((90f - pin.lat.toFloat()) / 180f) * mapH
                        val isSelected = selectedTicket?.id == pin.ticket.id
                        val pinColor = if (pin.ticket.moodTag != TicketMoodTag.NONE) pin.ticket.moodTag.color else Color(0xFFA84236)
                        val pinR = if (isSelected) 11.dp.toPx() else 7.5.dp.toPx()

                        if (isSelected) {
                            drawCircle(pinColor.copy(alpha = 0.25f), pinR * 1.9f, Offset(px, py))
                        }
                        drawCircle(Color.Black.copy(alpha = 0.2f), pinR, Offset(px + 1.dp.toPx(), py + 2.dp.toPx()))
                        drawCircle(pinColor, pinR, Offset(px, py))
                        drawCircle(Color(0xFFFAF6F0), pinR * 0.4f, Offset(px, py))
                        drawCircle(Color(0xFF4B372B), pinR, Offset(px, py), style = Stroke(1.3.dp.toPx()))
                    }
                }

                // Reset Zoom Button
                if (zoom > 1.05f || panX != 0f || panY != 0f) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                zoom = 1f
                                panX = 0f
                                panY = 0f
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "Reset map view",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (pins.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Add city names to tickets to see them pinned here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Selected Pin Mini Preview Card
        selectedTicket?.let { ticket ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenTicket(ticket) }
                    .testTag("map_selected_ticket_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(84.dp)) {
                        ScaledTicketPreview(draft = ticket, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = ticket.location.ifBlank { "Pinned Memory" }.uppercase(),
                            fontFamily = CourierPrimeFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ticket.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ticket.dateText} · Tap to open",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
