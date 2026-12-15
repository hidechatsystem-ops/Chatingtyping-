package com.example.ui.screens

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChatMessage
import com.example.ui.theme.CrownGold
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextSecondaryLavender
import java.io.ByteArrayOutputStream

enum class AttachmentAction(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENT("Document"),
    LOCATION("Location"),
    LIVE_LOCATION("Live Location"),
    CONTACT("Contact"),
    POLL("Poll"),
    GIFT("Gift"),
    STICKER("Sticker"),
    CAMERA("Camera"),
    DRAW("Draw"),
    FILE_MANAGER("File Manager")
}

private data class AttachmentItemSpec(
    val action: AttachmentAction,
    val icon: ImageVector,
    val tint: Color = Color.White,
    val bgTint: Color? = null
)

@Composable
fun AnimatedAttachmentPopup(
    visible: Boolean,
    onActionSelected: (AttachmentAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    val gridRows = remember(palette) {
        listOf(
            listOf(
                AttachmentItemSpec(AttachmentAction.PHOTO, Icons.Filled.Image),
                AttachmentItemSpec(AttachmentAction.VIDEO, Icons.Filled.PlayArrow),
                AttachmentItemSpec(AttachmentAction.AUDIO, Icons.Filled.Headphones),
                AttachmentItemSpec(AttachmentAction.DOCUMENT, Icons.Filled.Description)
            ),
            listOf(
                AttachmentItemSpec(AttachmentAction.LOCATION, Icons.Filled.LocationOn, tint = Color(0xFF42F5B3)),
                AttachmentItemSpec(AttachmentAction.LIVE_LOCATION, Icons.Filled.MyLocation, tint = OnlineGreen),
                AttachmentItemSpec(AttachmentAction.CONTACT, Icons.Filled.Person),
                AttachmentItemSpec(AttachmentAction.POLL, Icons.Filled.BarChart, tint = Color(0xFFFFCA28))
            ),
            listOf(
                AttachmentItemSpec(AttachmentAction.GIFT, Icons.Filled.CardGiftcard, tint = Color(0xFFFF70A6)),
                AttachmentItemSpec(AttachmentAction.STICKER, Icons.Filled.SentimentSatisfiedAlt),
                AttachmentItemSpec(AttachmentAction.CAMERA, Icons.Filled.CameraAlt),
                AttachmentItemSpec(AttachmentAction.DRAW, Icons.Filled.Brush)
            )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(
            initialScale = 0.85f,
            transformOrigin = TransformOrigin(0.82f, 1f),
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        ) + slideInVertically { it / 4 },
        exit = fadeOut() + scaleOut(
            targetScale = 0.85f,
            transformOrigin = TransformOrigin(0.82f, 1f)
        ) + slideOutVertically { it / 4 },
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                color = Color(0xEC10061F),
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.secondaryNeon, palette.primaryNeon, palette.secondaryNeon)
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top glowing pill handle
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.secondaryNeon)
                    )
                    Spacer(Modifier.height(14.dp))

                    gridRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowItems.forEach { spec ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onActionSelected(spec.action) }
                                        .padding(vertical = 6.dp)
                                        .testTag("attach_${spec.action.name.lowercase()}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        palette.primaryNeon.copy(alpha = 0.55f),
                                                        Color(0xFF280E4D)
                                                    )
                                                )
                                            )
                                            .border(
                                                1.3.dp,
                                                palette.secondaryNeon.copy(alpha = 0.85f),
                                                RoundedCornerShape(18.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = spec.action.label,
                                            tint = spec.tint,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = spec.action.label,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    Spacer(Modifier.height(4.dp))
                    // Full-width File Manager pill button
                    Surface(
                        color = Color(0xFF1E0B3B),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .border(1.3.dp, palette.secondaryNeon, RoundedCornerShape(22.dp))
                            .clickable { onActionSelected(AttachmentAction.FILE_MANAGER) }
                            .testTag("attach_file_manager")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = "File Manager",
                                tint = palette.secondaryNeon,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "File Manager",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Glowing curved pointer arrow toward the attachment icon
            Canvas(
                modifier = Modifier
                    .padding(end = 56.dp)
                    .offset(y = (-2).dp)
                    .size(width = 48.dp, height = 22.dp)
            ) {
                val path = Path().apply {
                    moveTo(size.width * 0.85f, 2f)
                    quadraticTo(size.width * 0.92f, size.height * 0.72f, size.width * 0.28f, size.height * 0.88f)
                }
                drawPath(path, Color.White, style = Stroke(width = 5f, cap = StrokeCap.Round))
                drawPath(path, palette.secondaryNeon, style = Stroke(width = 3f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun PollCreatorDialog(
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16092B),
        titleContentColor = Color.White,
        textContentColor = TextSecondaryLavender,
        title = { Text("Create Neon Poll 📊", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Question") })
                OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Option 1") })
                OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Option 2") })
                OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Option 3 (optional)") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val options = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotEmpty() }
                    val finalOpts = if (options.size >= 2) options else listOf("Yes 💜", "Absolutely ✨")
                    onCreate(question.trim().ifBlank { "Who's joining tonight?" }, finalOpts)
                }
            ) { Text("Send Poll") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun GiftPickerDialog(
    onDismiss: () -> Unit,
    onSelectGift: (String, String) -> Unit
) {
    val gifts = listOf(
        Triple("👑", "Royal Neon Crown", "Sent with golden love"),
        Triple("🌹", "Glowing Neon Rose", "Radiant purple bloom"),
        Triple("💎", "Starlight Diamond", "Sparkling forever"),
        Triple("🎁", "Surprise Love Box", "Open your special gift")
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16092B),
        titleContentColor = Color.White,
        title = { Text("Send 3D Neon Gift 🎁", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                gifts.forEach { (emoji, title, subtitle) ->
                    Surface(
                        color = Color(0xFF28124D),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectGift("$emoji $title", subtitle) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(emoji, fontSize = 28.sp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(title, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(subtitle, color = TextSecondaryLavender, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun StickerPickerDialog(
    onDismiss: () -> Unit,
    onSelectSticker: (String) -> Unit
) {
    val stickers = listOf("💜", "😍", "😘", "👑", "🔥", "✨", "🥰", "🫶", "🎉", "🦋", "💫", "🌹")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16092B),
        titleContentColor = Color.White,
        title = { Text("3D Neon Stickers", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stickers.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { sticker ->
                            Surface(
                                color = Color(0xFF28124D),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clickable { onSelectSticker(sticker) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(sticker, fontSize = 28.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun LiveLocationDialog(
    onDismiss: () -> Unit,
    onShare: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16092B),
        titleContentColor = Color.White,
        textContentColor = TextSecondaryLavender,
        title = { Text("Share Live Location 🟢", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Choose how long to broadcast your real-time GPS coordinates:")
                listOf(15 to "15 Minutes", 60 to "1 Hour", 480 to "8 Hours").forEach { (mins, label) ->
                    Button(
                        onClick = { onShare(mins) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28124D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, color = Color.White)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun DrawingPadDialog(
    onDismiss: () -> Unit,
    onSendDrawing: (String) -> Unit
) {
    val palette = LocalChatPalette.current
    val strokes = remember { mutableStateListOf<Pair<Color, List<Offset>>>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeColor by remember { mutableStateOf(palette.secondaryNeon) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF140826),
        titleContentColor = Color.White,
        title = { Text("Neon Glow Sketchpad 🎨", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Color(0xFFD54DFF), Color(0xFF38E8FF), Color(0xFFFF4081), Color(0xFF34E84A), Color.White).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (activeColor == c) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .clickable { activeColor = c }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF07020F))
                        .border(1.5.dp, palette.secondaryNeon, RoundedCornerShape(18.dp))
                        .pointerInput(activeColor) {
                            detectDragGestures(
                                onDragStart = { start -> currentPoints = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPoints = currentPoints + change.position
                                },
                                onDragEnd = {
                                    if (currentPoints.isNotEmpty()) {
                                        strokes.add(activeColor to currentPoints)
                                    }
                                    currentPoints = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val allStrokes = strokes.toList() + if (currentPoints.isNotEmpty()) listOf(activeColor to currentPoints) else emptyList()
                        allStrokes.forEach { (color, pts) ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, color.copy(alpha = 0.3f), style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                drawPath(path, color, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = Bitmap.createBitmap(320, 220, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    canvas.drawColor(0xFF07020F.toInt())
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 6f
                        strokeCap = android.graphics.Paint.Cap.ROUND
                    }
                    strokes.forEach { (col, pts) ->
                        if (pts.size >= 2) {
                            paint.color = col.toArgb()
                            val p = android.graphics.Path()
                            p.moveTo(pts.first().x * 0.45f, pts.first().y * 0.45f)
                            pts.drop(1).forEach { p.lineTo(it.x * 0.45f, it.y * 0.45f) }
                            canvas.drawPath(p, paint)
                        }
                    }
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 85, baos)
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    onSendDrawing(b64)
                }
            ) { Text("Send Art") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear() }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun MessageActionSheet(
    message: ChatMessage,
    isMine: Boolean,
    isPinned: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onReply: () -> Unit,
    onPinToggle: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onSelectMultiple: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val palette = LocalChatPalette.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(message.id) { visible = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.88f
                ) + fadeIn(),
                exit = scaleOut(targetScale = 0.9f) + fadeOut()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    if (!message.deleted) {
                        // Quick Emoji Reaction Pill
                        Surface(
                            color = Color(0xF5150D22),
                            shape = RoundedCornerShape(28.dp),
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    palette.secondaryNeon.copy(alpha = 0.45f),
                                    RoundedCornerShape(28.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("❤️", "😍", "😂", "🔥", "👍", "💜").forEach { emoji ->
                                    Text(
                                        text = emoji,
                                        fontSize = 23.sp,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onReact(emoji) }
                                            .padding(6.dp)
                                            .testTag("react_$emoji")
                                    )
                                }
                            }
                        }
                    }

                    // Floating Black + Neon Purple Context Menu Card
                    Surface(
                        color = Color(0xFA140D1E),
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.2.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        palette.secondaryNeon.copy(alpha = 0.65f),
                                        palette.primaryNeon.copy(alpha = 0.28f)
                                    )
                                ),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("message_context_menu")
                    ) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            if (!message.deleted) {
                                ContextMenuRow(
                                    icon = Icons.Outlined.ContentCopy,
                                    label = "Copy",
                                    tint = palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_copy",
                                    onClick = onCopy
                                )
                            }

                            if (isMine && !message.deleted) {
                                ContextMenuRow(
                                    icon = Icons.Outlined.Edit,
                                    label = "Edit",
                                    tint = palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_edit",
                                    onClick = onEdit
                                )
                            }

                            if (!message.deleted) {
                                ContextMenuRow(
                                    icon = Icons.AutoMirrored.Outlined.Reply,
                                    label = "Reply",
                                    tint = palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_reply",
                                    onClick = onReply
                                )

                                ContextMenuRow(
                                    icon = Icons.Outlined.PushPin,
                                    label = if (isPinned) "Unpin" else "Pin",
                                    tint = palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_pin",
                                    onClick = onPinToggle
                                )

                                ContextMenuRow(
                                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    label = if (isFavorite) "Remove Favorite" else "Favorite",
                                    tint = if (isFavorite) CrownGold else palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_favorite",
                                    onClick = onFavoriteToggle
                                )

                                ContextMenuRow(
                                    icon = Icons.Outlined.CheckBox,
                                    label = "Select Multiple",
                                    tint = palette.secondaryNeon,
                                    textColor = Color.White,
                                    testTag = "menu_select_multiple",
                                    onClick = onSelectMultiple
                                )
                            }

                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.12f),
                                thickness = 1.dp,
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 14.dp)
                            )

                            ContextMenuRow(
                                icon = Icons.Outlined.Delete,
                                label = "Delete for Me",
                                tint = palette.secondaryNeon,
                                textColor = Color.White,
                                testTag = "menu_delete_for_me",
                                onClick = onDeleteForMe
                            )

                            if (isMine && !message.deleted) {
                                ContextMenuRow(
                                    icon = Icons.Outlined.Delete,
                                    label = "Delete for Everyone",
                                    tint = Color(0xFFEF5350),
                                    textColor = Color.White,
                                    testTag = "menu_delete_for_everyone",
                                    onClick = onDeleteForEveryone
                                )
                            }

                            if (isMine) {
                                ContextMenuRow(
                                    icon = Icons.Filled.DeleteForever,
                                    label = "Delete Forever",
                                    tint = Color(0xFFFF5252),
                                    textColor = Color(0xFFFF8A80),
                                    testTag = "menu_delete_forever",
                                    onClick = onDeleteForever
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
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    textColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

