package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DmSansFamily

data class GlassNavItem(
    val route: String,
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
    val testTag: String,
    val isCenterAction: Boolean = false
)

data class GlassSelectionMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isDestructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

data class GlassSelectionAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isDestructive: Boolean = false,
    val enabled: Boolean = true,
    val menuItems: List<GlassSelectionMenuItem> = emptyList(),
    val onClick: () -> Unit
)

/**
 * Floating iOS-style Liquid Glass dynamic bottom navigation bar with rounded pill silhouette,
 * multi-layer optical specular refraction, dual-tone hairline rim, spring-sliding active liquid lens,
 * and glossy elevated center '+' action orb.
 * When [selectionActions] is non-empty, swaps the original tabs out for those action icons inside
 * the exact same pill.
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<GlassNavItem>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    selectionActions: List<GlassSelectionAction>? = null,
    applyNavBarPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    val pillShape = RoundedCornerShape(34.dp)

    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.takeIf { it >= 0 } ?: 0
    val activeItem = items[selectedIndex]
    val showSlidingLens = !activeItem.isCenterAction

    val outerShadowAmbient = if (isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF4B372B).copy(alpha = 0.22f)
    val outerShadowSpot = if (isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF604A3D).copy(alpha = 0.26f)

    // Translucent liquid glass body gradient
    val glassFill = if (isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF4C3E35).copy(alpha = 0.78f),
                0.45f to Color(0xFF342923).copy(alpha = 0.72f),
                1.0f to Color(0xFF281F1A).copy(alpha = 0.80f)
            )
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFFFFFFF).copy(alpha = 0.80f),
                0.42f to Color(0xFFFAF5EE).copy(alpha = 0.72f),
                1.0f to Color(0xFFEEE4D7).copy(alpha = 0.82f)
            )
        )
    }

    // Specular diagonal liquid-glass border rim
    val glassRim = if (isDark) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFFFF3E4).copy(alpha = 0.42f),
                0.35f to Color(0xFFFFE9D2).copy(alpha = 0.14f),
                0.70f to Color(0xFF8C7260).copy(alpha = 0.18f),
                1.0f to Color(0xFFE7CEB3).copy(alpha = 0.34f)
            )
        )
    } else {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.95f),
                0.38f to Color.White.copy(alpha = 0.55f),
                0.68f to Color(0xFFC9B8A7).copy(alpha = 0.42f),
                1.0f to Color.White.copy(alpha = 0.88f)
            )
        )
    }

    // Sliding active lens fill & rim
    val lensFill = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFFFFF1E0).copy(alpha = 0.22f),
                Color(0xFFCFA983).copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFFF0E4D5).copy(alpha = 0.68f)
            )
        )
    }
    val lensBorder = if (isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFFFFF5E8).copy(alpha = 0.40f),
                Color(0xFFCFA983).copy(alpha = 0.16f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFD6C4B2).copy(alpha = 0.55f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavBarPadding) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = pillShape,
                    clip = false,
                    ambientColor = outerShadowAmbient,
                    spotColor = outerShadowSpot
                )
                .clip(pillShape)
                .background(glassFill)
                .border(width = 1.15.dp, brush = glassRim, shape = pillShape)
        ) {
            val totalWidth = maxWidth
            val horizontalInset = 6.dp
            val slotWidth = (totalWidth - horizontalInset * 2) / items.size

            // Top specular sheen + subtle inner bottom bounce inside the pill
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Crisp top curved liquid reflection
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.62f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f
                    ),
                    topLeft = Offset(size.width * 0.04f, 1.5f),
                    size = Size(size.width * 0.92f, size.height * 0.42f),
                    cornerRadius = CornerRadius(size.height * 0.45f, size.height * 0.45f)
                )
                // Soft warm refraction bounce along the bottom inside curve
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            if (isDark) Color(0xFFCFA983).copy(alpha = 0.08f) else Color(0xFFD9C7B3).copy(alpha = 0.24f)
                        ),
                        startY = size.height * 0.62f,
                        endY = size.height
                    ),
                    topLeft = Offset(size.width * 0.06f, size.height * 0.65f),
                    size = Size(size.width * 0.88f, size.height * 0.32f),
                    cornerRadius = CornerRadius(size.height * 0.4f, size.height * 0.4f)
                )
            }

            val inSelectionMode = !selectionActions.isNullOrEmpty()

            // Spring-animated sliding liquid glass capsule behind active tab (hidden during selection mode)
            val lensOffsetX by animateDpAsState(
                targetValue = horizontalInset + slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "liquid_lens_x"
            )
            val lensAlpha by animateFloatAsState(
                targetValue = if (showSlidingLens && !inSelectionMode) 1f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "liquid_lens_alpha"
            )

            if (lensAlpha > 0.01f) {
                val lensShape = RoundedCornerShape(28.dp)
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (lensOffsetX + 2.dp).roundToPx(),
                                y = 6.dp.roundToPx()
                            )
                        }
                        .width(slotWidth - 4.dp)
                        .height(56.dp)
                        .graphicsLayer { alpha = lensAlpha }
                        .shadow(
                            elevation = if (isDark) 4.dp else 6.dp,
                            shape = lensShape,
                            clip = false,
                            ambientColor = outerShadowAmbient,
                            spotColor = outerShadowSpot
                        )
                        .clip(lensShape)
                        .background(lensFill)
                        .border(1.dp, lensBorder, lensShape)
                ) {
                    // Inner micro specular highlight inside active lens
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.14f else 0.75f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.5f
                            ),
                            topLeft = Offset(size.width * 0.12f, 2f),
                            size = Size(size.width * 0.76f, size.height * 0.36f),
                            cornerRadius = CornerRadius(size.height * 0.35f, size.height * 0.35f)
                        )
                    }
                }
            }

            // Crossfade between normal navigation tabs and multi-select action icons inside the same pill
            AnimatedContent(
                targetState = inSelectionMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "bottom_bar_content_mode",
                modifier = Modifier.fillMaxSize()
            ) { selecting ->
                if (selecting && !selectionActions.isNullOrEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = horizontalInset),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        selectionActions.forEach { action ->
                            GlassSelectionActionSlot(
                                action = action,
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = horizontalInset),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { item ->
                            val selected = currentRoute == item.route
                            if (item.isCenterAction) {
                                CenterGlassAddOrb(
                                    selected = selected,
                                    isDark = isDark,
                                    testTag = item.testTag,
                                    onClick = { onSelectRoute(item.route) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                GlassNavTabSlot(
                                    item = item,
                                    selected = selected,
                                    isDark = isDark,
                                    onClick = { onSelectRoute(item.route) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSelectionActionSlot(
    action: GlassSelectionAction,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "selection_action_scale"
    )
    val baseTint = when {
        !action.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        action.isDestructive -> MaterialTheme.colorScheme.error
        isDark -> Color(0xFFFFEFE0)
        else -> MaterialTheme.colorScheme.primary
    }

    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(28.dp))
                .testTag(action.testTag)
                .clickable(
                    enabled = action.enabled,
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(
                        bounded = true,
                        color = baseTint.copy(alpha = 0.16f)
                    ),
                    onClick = {
                        if (action.menuItems.isNotEmpty()) {
                            menuExpanded = true
                        } else {
                            action.onClick()
                        }
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                tint = baseTint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = action.label,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                letterSpacing = 0.1.sp,
                color = baseTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (action.menuItems.isNotEmpty()) {
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                action.menuItems.forEach { item ->
                    val itemTint = when {
                        !item.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        item.isDestructive -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    DropdownMenuItem(
                        text = { Text(item.label, color = itemTint) },
                        leadingIcon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = itemTint
                            )
                        },
                        enabled = item.enabled,
                        onClick = {
                            menuExpanded = false
                            item.onClick()
                        },
                        modifier = Modifier.testTag(item.testTag)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassNavTabSlot(
    item: GlassNavItem,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.89f
            selected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "glass_tab_scale"
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            isDark -> Color(0xFFD6C3B2).copy(alpha = 0.82f)
            else -> Color(0xFF816B5D).copy(alpha = 0.85f)
        },
        animationSpec = tween(180),
        label = "glass_tab_tint"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(28.dp))
            .testTag(item.testTag)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    bounded = true,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ),
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) item.iconFilled else item.iconOutlined,
            contentDescription = item.label,
            tint = contentTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.label,
            fontFamily = DmSansFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.1.sp,
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CenterGlassAddOrb(
    selected: Boolean,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.88f
            selected -> 1.07f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "orb_scale"
    )

    val orbGradient = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF3E2CF),
                Color(0xFFCFA983)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF7B6151),
                Color(0xFF4D392D)
            )
        )
    }
    val orbRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.85f else 0.65f),
            Color.White.copy(alpha = 0.15f),
            Color(0xFFD4B696).copy(alpha = 0.55f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (selected) 10.dp else 7.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0xFF3E2D22).copy(alpha = 0.35f),
                    spotColor = Color(0xFF3E2D22).copy(alpha = 0.40f)
                )
                .clip(CircleShape)
                .background(orbGradient)
                .border(
                    width = if (selected) 1.8.dp else 1.2.dp,
                    brush = orbRim,
                    shape = CircleShape
                )
                .testTag(testTag)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(
                        color = MaterialTheme.colorScheme.onPrimary
                    ),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            // Glossy curved inner crescent highlight at top of the liquid orb
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.52f else 0.32f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.52f
                    ),
                    topLeft = Offset(size.width * 0.16f, size.height * 0.08f),
                    size = Size(size.width * 0.68f, size.height * 0.40f)
                )
            }
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Upload or take a photo",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(27.dp)
            )
        }
    }
}
