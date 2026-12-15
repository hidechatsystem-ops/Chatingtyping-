package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.CrownGold
import com.example.ui.theme.CrownGoldDeep
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.OutfitFontFamily

/**
 * Transparent 3D CHATINGTYPING logo preserving the exact purple speech bubble,
 * two glowing white eyes, bottom-right tail, and tilted golden 3-point crown.
 * Uses drawWithCache so geometry and gradients are built once per size/theme.
 */
@Composable
fun ChatingTypingLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = true,
    showGlow: Boolean = true
) {
    val palette = LocalChatPalette.current
    val pulseScale = if (animated) {
        val transition = rememberInfiniteTransition(label = "logo_anim")
        val pulse by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_pulse"
        )
        pulse
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
            }
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height

                val glowBrush = if (showGlow) {
                    Brush.radialGradient(
                        colors = listOf(
                            palette.primaryNeon.copy(alpha = 0.42f),
                            palette.secondaryNeon.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.48f, h * 0.54f),
                        radius = w * 0.62f
                    )
                } else null

                val bubbleLeft = w * 0.10f
                val bubbleTop = h * 0.22f
                val bubbleW = w * 0.72f
                val bubbleH = h * 0.60f
                val corner = w * 0.20f

                val tailPath = Path().apply {
                    moveTo(bubbleLeft + bubbleW * 0.56f, bubbleTop + bubbleH - h * 0.04f)
                    lineTo(bubbleLeft + bubbleW * 0.88f, bubbleTop + bubbleH + h * 0.12f)
                    quadraticTo(
                        bubbleLeft + bubbleW * 0.84f,
                        bubbleTop + bubbleH - h * 0.01f,
                        bubbleLeft + bubbleW * 0.82f,
                        bubbleTop + bubbleH - h * 0.10f
                    )
                    close()
                }
                val tailBrush = Brush.linearGradient(
                    colors = listOf(palette.primaryNeon, Color(0xFF5D0EC7)),
                    start = Offset(bubbleLeft, bubbleTop),
                    end = Offset(bubbleLeft + bubbleW, bubbleTop + bubbleH)
                )
                val bodyBrush = Brush.linearGradient(
                    colors = listOf(palette.secondaryNeon, palette.primaryNeon, Color(0xFF6B14E8)),
                    start = Offset(bubbleLeft, bubbleTop),
                    end = Offset(bubbleLeft + bubbleW, bubbleTop + bubbleH)
                )
                val specularBrush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.48f), Color.Transparent),
                    start = Offset(bubbleLeft, bubbleTop),
                    end = Offset(bubbleLeft + bubbleW * 0.55f, bubbleTop + bubbleH * 0.45f)
                )
                val rimStroke = Stroke(width = w * 0.022f)

                val eyeY = bubbleTop + bubbleH * 0.50f
                val leftEyeX = bubbleLeft + bubbleW * 0.36f
                val rightEyeX = bubbleLeft + bubbleW * 0.64f
                val eyeRadius = w * 0.068f

                val crownCenter = Offset(bubbleLeft + bubbleW * 0.86f, bubbleTop + h * 0.01f)
                val cw = w * 0.34f
                val ch = h * 0.24f
                val cx = crownCenter.x - cw / 2f
                val cy = crownCenter.y - ch / 2f
                val crownPath = Path().apply {
                    moveTo(cx, cy + ch * 0.88f)
                    lineTo(cx - cw * 0.05f, cy + ch * 0.22f)
                    lineTo(cx + cw * 0.26f, cy + ch * 0.55f)
                    lineTo(cx + cw * 0.50f, cy)
                    lineTo(cx + cw * 0.74f, cy + ch * 0.55f)
                    lineTo(cx + cw * 1.05f, cy + ch * 0.22f)
                    lineTo(cx + cw, cy + ch * 0.88f)
                    close()
                }
                val crownBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF176), CrownGold, CrownGoldDeep),
                    start = Offset(cx, cy),
                    end = Offset(cx + cw, cy + ch)
                )
                val jewelR = w * 0.026f

                onDrawBehind {
                    if (glowBrush != null) {
                        drawCircle(
                            brush = glowBrush,
                            radius = w * 0.62f,
                            center = Offset(w * 0.48f, h * 0.54f)
                        )
                    }

                    drawRoundRect(
                        color = Color(0x55000000),
                        topLeft = Offset(bubbleLeft + w * 0.02f, bubbleTop + h * 0.05f),
                        size = Size(bubbleW, bubbleH),
                        cornerRadius = CornerRadius(corner, corner)
                    )

                    drawPath(path = tailPath, brush = tailBrush)

                    drawRoundRect(
                        brush = bodyBrush,
                        topLeft = Offset(bubbleLeft, bubbleTop),
                        size = Size(bubbleW, bubbleH),
                        cornerRadius = CornerRadius(corner, corner)
                    )

                    drawRoundRect(
                        brush = specularBrush,
                        topLeft = Offset(bubbleLeft + w * 0.02f, bubbleTop + h * 0.02f),
                        size = Size(bubbleW * 0.88f, bubbleH * 0.42f),
                        cornerRadius = CornerRadius(corner * 0.85f, corner * 0.85f)
                    )

                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.30f),
                        topLeft = Offset(bubbleLeft, bubbleTop),
                        size = Size(bubbleW, bubbleH),
                        cornerRadius = CornerRadius(corner, corner),
                        style = rimStroke
                    )

                    drawCircle(color = Color.White.copy(alpha = 0.30f), radius = eyeRadius * 1.35f, center = Offset(leftEyeX, eyeY))
                    drawCircle(color = Color.White.copy(alpha = 0.30f), radius = eyeRadius * 1.35f, center = Offset(rightEyeX, eyeY))
                    drawCircle(color = Color.White, radius = eyeRadius, center = Offset(leftEyeX, eyeY))
                    drawCircle(color = Color.White, radius = eyeRadius, center = Offset(rightEyeX, eyeY))

                    rotate(degrees = 24f, pivot = crownCenter) {
                        drawPath(path = crownPath, brush = crownBrush)
                        drawRoundRect(
                            color = CrownGoldDeep,
                            topLeft = Offset(cx, cy + ch * 0.82f),
                            size = Size(cw, ch * 0.16f),
                            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                        )
                        drawCircle(color = Color(0xFFFFF8E1), radius = jewelR, center = Offset(cx - cw * 0.05f, cy + ch * 0.20f))
                        drawCircle(color = Color(0xFFFFF8E1), radius = jewelR * 1.15f, center = Offset(cx + cw * 0.50f, cy - h * 0.01f))
                        drawCircle(color = Color(0xFFFFF8E1), radius = jewelR, center = Offset(cx + cw * 1.05f, cy + ch * 0.20f))
                    }
                }
            }
    )
}

@Composable
fun ChatingTypingWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 19.sp
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = if (isDark) Color.White else Color(0xFF160B2B),
                    fontWeight = FontWeight.ExtraBold
                )
            ) {
                append("CHATING")
            }
            withStyle(SpanStyle(color = palette.primaryNeon, fontWeight = FontWeight.ExtraBold)) {
                append("TYPING")
            }
        },
        fontFamily = OutfitFontFamily,
        fontSize = fontSize,
        letterSpacing = 0.5.sp,
        modifier = modifier
    )
}

@Composable
fun NeonCosmicBackground(
    modifier: Modifier = Modifier,
    showHearts: Boolean = true,
    palette: ChatThemePalette = LocalChatPalette.current,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    val bgColor = if (isDark) palette.deepBackground else Color(0xFFF6F2FF)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawWithCache {
                val w = size.width
                val h = size.height

                val nebula1 = Brush.radialGradient(
                    colors = listOf(palette.primaryNeon.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.26f),
                    radius = w * 0.65f
                )
                val nebula2 = Brush.radialGradient(
                    colors = listOf(palette.secondaryNeon.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(w * 0.86f, h * 0.44f),
                    radius = w * 0.62f
                )
                val nebula3 = Brush.radialGradient(
                    colors = listOf(palette.primaryNeon.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.92f),
                    radius = w * 0.72f
                )

                val wave1 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.32f)
                    cubicTo(w * 0.25f, h * 0.24f, w * 0.70f, h * 0.42f, w * 1.1f, h * 0.28f)
                }
                val wave1Stroke = Stroke(width = w * 0.015f, cap = StrokeCap.Round)

                val wave2 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.88f)
                    cubicTo(w * 0.30f, h * 0.80f, w * 0.72f, h * 0.96f, w * 1.1f, h * 0.85f)
                }
                val wave2Stroke = Stroke(width = w * 0.012f, cap = StrokeCap.Round)

                val hearts = if (showHearts) {
                    listOf(
                        Triple(Offset(w * 0.12f, h * 0.22f), w * 0.055f, palette.secondaryNeon),
                        Triple(Offset(w * 0.68f, h * 0.16f), w * 0.068f, palette.primaryNeon),
                        Triple(Offset(w * 0.89f, h * 0.13f), w * 0.050f, palette.secondaryNeon),
                        Triple(Offset(w * 0.82f, h * 0.28f), w * 0.060f, palette.primaryNeon),
                        Triple(Offset(w * 0.11f, h * 0.82f), w * 0.072f, palette.secondaryNeon),
                        Triple(Offset(w * 0.88f, h * 0.50f), w * 0.052f, palette.primaryNeon)
                    ).map { (center, heartSize, color) ->
                        val heartPath = buildHeartPath(center, heartSize)
                        Triple(heartPath, Stroke(width = heartSize * 0.12f), color)
                    }
                } else {
                    emptyList()
                }

                onDrawBehind {
                    drawCircle(brush = nebula1, radius = w * 0.65f, center = Offset(w * 0.18f, h * 0.26f))
                    drawCircle(brush = nebula2, radius = w * 0.62f, center = Offset(w * 0.86f, h * 0.44f))
                    drawCircle(brush = nebula3, radius = w * 0.72f, center = Offset(w * 0.50f, h * 0.92f))

                    drawPath(path = wave1, color = palette.primaryNeon.copy(alpha = 0.22f), style = wave1Stroke)
                    drawPath(path = wave2, color = palette.secondaryNeon.copy(alpha = 0.32f), style = wave2Stroke)

                    hearts.forEach { (path, stroke, color) ->
                        drawPath(path = path, color = color.copy(alpha = 0.22f))
                        drawPath(path = path, color = color.copy(alpha = 0.90f), style = stroke)
                    }
                }
            }
    ) {
        content()
    }
}

private fun buildHeartPath(center: Offset, size: Float): Path = Path().apply {
    val x = center.x
    val y = center.y
    moveTo(x, y + size * 0.45f)
    cubicTo(
        x - size * 0.85f, y - size * 0.05f,
        x - size * 0.55f, y - size * 0.75f,
        x, y - size * 0.25f
    )
    cubicTo(
        x + size * 0.55f, y - size * 0.75f,
        x + size * 0.85f, y - size * 0.05f,
        x, y + size * 0.45f
    )
    close()
}

fun DrawScope.drawNeonHeart(center: Offset, size: Float, color: Color) {
    val path = buildHeartPath(center, size)
    drawPath(path = path, color = color.copy(alpha = 0.22f))
    drawPath(path = path, color = color.copy(alpha = 0.90f), style = Stroke(width = size * 0.12f))
}

@Composable
fun NeonCircleAvatar(
    name: String,
    photoUrl: String?,
    size: Dp = 44.dp,
    isOnline: Boolean = false,
    ringColor: Color = LocalChatPalette.current.secondaryNeon,
    emojiFallback: String = "",
    onClick: (() -> Unit)? = null
) {
    val baseModifier = Modifier
        .size(size)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Box(modifier = baseModifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(ringColor.copy(alpha = 0.45f), Color(0xFF1A0E33))
                    )
                )
                .border(2.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!photoUrl.isNullOrBlank()) {
                val decodedBitmap = remember(photoUrl) {
                    if (photoUrl.startsWith("data:image")) {
                        runCatching {
                            val b64 = photoUrl.substringAfter("base64,", "")
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    } else null
                }
                if (decodedBitmap != null) {
                    Image(
                        bitmap = decodedBitmap,
                        contentDescription = "$name avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "$name avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            } else if (emojiFallback.isNotBlank()) {
                Text(
                    text = emojiFallback,
                    fontSize = (size.value * 0.42f).sp
                )
            } else {
                val initials = name.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifEmpty { "CT" }
                Text(
                    text = initials,
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size((size.value * 0.26f).coerceAtLeast(10f).dp)
                    .clip(CircleShape)
                    .background(OnlineGreen)
                    .border(1.5.dp, Color(0xFF07020F), CircleShape)
            )
        }
    }
}

@Composable
fun NeonCircularIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 46.dp,
    iconTint: Color = Color.White,
    ringColor: Color = LocalChatPalette.current.primaryNeon,
    containerColor: Color = Color(0xCC16092B),
    active: Boolean = false
) {
    val effectiveContainer = if (active) ringColor else containerColor
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(buttonSize)
            .clip(CircleShape)
            .background(effectiveContainer)
            .border(1.5.dp, if (active) Color.White.copy(alpha = 0.8f) else ringColor.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(buttonSize * 0.48f)
        )
    }
}
