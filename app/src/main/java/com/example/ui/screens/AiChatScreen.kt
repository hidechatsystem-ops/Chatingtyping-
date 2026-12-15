package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AiChatMessage
import com.example.ui.components.NeonCosmicBackground
import com.example.ui.theme.BubbleIncomingDark
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadTickCyan
import com.example.ui.theme.TextMutedPlum
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AiChatScreen(viewModel: MainViewModel) {
    BackHandler { viewModel.navigateBack() }

    val palette = LocalChatPalette.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val streamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isAiGenerating.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val lastModelMessageId = remember(messages) {
        messages.lastOrNull { !it.isUser }?.id
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    LaunchedEffect(messages.size, streamingText.length, isGenerating) {
        val totalItems = messages.size + 1 + if (isGenerating) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    NeonCosmicBackground(showHearts = false, palette = palette) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // --- WhatsApp-Style AI Chat Header ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE0080312))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.navigateBack() },
                    modifier = Modifier.testTag("ai_chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Friends Chat",
                        tint = Color.White
                    )
                }

                Box(modifier = Modifier.size(44.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_chatingtyping_ai_avatar_1797308287690),
                        contentDescription = "chatingtypingAI Profile Picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.8.dp, palette.secondaryNeon, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-1).dp, y = (-1).dp)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(OnlineGreen)
                            .border(1.5.dp, Color(0xFF07020F), CircleShape)
                    )
                }

                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "chatingtypingAI",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified AI",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (isGenerating) "typing…" else "Online • AI Assistant – Always Ready",
                        color = if (isGenerating) palette.secondaryNeon else OnlineGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { viewModel.startNewAiConversation() },
                    modifier = Modifier.testTag("ai_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddComment,
                        contentDescription = "New AI conversation",
                        tint = palette.secondaryNeon
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.testTag("ai_more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "AI chat menu",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = Color(0xFF1A0B33)
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Conversation", color = Color.White) },
                            leadingIcon = { Icon(Icons.Filled.AddComment, contentDescription = null, tint = palette.secondaryNeon) },
                            onClick = {
                                showMenu = false
                                viewModel.startNewAiConversation()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Clear AI History", color = Color.White) },
                            leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = Color(0xFFFF6E7F)) },
                            onClick = {
                                showMenu = false
                                viewModel.clearAiHistory()
                            }
                        )
                    }
                }
            }

            // --- Messages Timeline ---
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item(key = "ai_welcome_banner") {
                    AiWelcomeBanner(
                        palette = palette,
                        showQuickPrompts = messages.isEmpty() && !isGenerating,
                        onPromptSelected = { prompt ->
                            viewModel.sendAiMessage(prompt)
                        }
                    )
                }

                items(messages, key = { it.id }) { msg ->
                    AiMessageRow(
                        message = msg,
                        palette = palette,
                        isLatestModelReply = !msg.isUser && msg.id == lastModelMessageId && !isGenerating,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(msg.text))
                            viewModel.showToast("Copied to clipboard")
                        },
                        onRegenerate = { viewModel.regenerateLastAiResponse() },
                        onRetry = { viewModel.retryAiMessage(msg) },
                        onOpenSource = { url ->
                            runCatching { uriHandler.openUri(url) }
                                .onFailure { viewModel.showToast("Unable to open link") }
                        }
                    )
                }

                if (isGenerating) {
                    item(key = "ai_streaming_bubble") {
                        AiStreamingBubble(
                            streamingText = streamingText,
                            palette = palette
                        )
                    }
                }
            }

            // --- Friendly Inline Error Strip ---
            AnimatedVisibility(
                visible = aiError != null && !isGenerating,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    color = Color(0x33FF1744),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = aiError.orEmpty(),
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // --- Bottom Input Bar ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE007020F))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xCC120724))
                        .border(
                            1.5.dp,
                            Brush.horizontalGradient(listOf(palette.primaryNeon, palette.secondaryNeon)),
                            RoundedCornerShape(26.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Ask in Hindi, English, Hinglish, Bhojpuri, Maithili…",
                                color = TextMutedPlum,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(palette.secondaryNeon),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_chat_input")
                        )
                    }

                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF28124D))
                            .border(1.dp, palette.secondaryNeon.copy(alpha = 0.65f), CircleShape)
                            .clickable {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to chatingtypingAI…")
                                }
                                runCatching { voiceLauncher.launch(intent) }
                                    .onFailure { viewModel.showToast("Voice input unavailable on this device") }
                            }
                            .testTag("ai_voice_input_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Voice input",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isGenerating) Brush.linearGradient(listOf(Color(0xFF3E2268), Color(0xFF28124D)))
                            else Brush.linearGradient(listOf(palette.secondaryNeon, palette.primaryNeon))
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .clickable(enabled = !isGenerating) {
                            val prompt = inputText.trim()
                            if (prompt.isEmpty()) {
                                viewModel.showToast("Please type a question first")
                            } else {
                                inputText = ""
                                viewModel.sendAiMessage(prompt)
                            }
                        }
                        .testTag("ai_chat_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = palette.secondaryNeon,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send to chatingtypingAI",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiWelcomeBanner(
    palette: ChatThemePalette,
    showQuickPrompts: Boolean,
    onPromptSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = Color(0xCC16092B),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.secondaryNeon.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = palette.secondaryNeon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "chatingtypingAI • Personal Assistant",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ask anything in English, Hindi, Hinglish, Bhojpuri, or Maithili — India & Bihar knowledge, live web search, and ChatingTyping app help.",
                    color = TextSecondaryLavender,
                    fontSize = 12.sp
                )
            }
        }

        if (showQuickPrompts) {
            Spacer(Modifier.height(12.dp))
            val starterPrompts = remember {
                listOf(
                    "Bihar ke Darbhanga & Madhubani ke baare me batao",
                    "Sakri aur Mithilanchal ki culture kya hai?",
                    "How to make a Group Video Call in ChatingTyping?",
                    "Today's top India news"
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                starterPrompts.forEach { prompt ->
                    Surface(
                        color = Color(0xCC1D0D38),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(1.dp, palette.primaryNeon.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .clickable { onPromptSelected(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageRow(
    message: AiChatMessage,
    palette: ChatThemePalette,
    isLatestModelReply: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val isUser = message.isUser
    val timeStr = remember(message.createdAt) {
        val d = message.createdAt?.toDate()
        if (d != null) SimpleDateFormat("h:mm a", Locale.getDefault()).format(d) else "Now"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Image(
                painter = painterResource(id = R.drawable.img_chatingtyping_ai_avatar_1797308287690),
                contentDescription = "chatingtypingAI",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.secondaryNeon, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 305.dp)
        ) {
            val bubbleShape = if (isUser) {
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
            }

            val bubbleModifier = if (isUser) {
                Modifier
                    .clip(bubbleShape)
                    .background(Brush.horizontalGradient(listOf(palette.outgoingStart, palette.outgoingEnd)))
                    .border(1.dp, palette.secondaryNeon.copy(alpha = 0.75f), bubbleShape)
            } else {
                val borderColor = if (message.failed) MaterialTheme.colorScheme.error else palette.incomingBorder
                Modifier
                    .clip(bubbleShape)
                    .background(BubbleIncomingDark)
                    .border(1.2.dp, borderColor, bubbleShape)
            }

            Column(modifier = bubbleModifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                SelectionContainer {
                    Text(
                        text = message.text,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp
                    )
                }

                if (!isUser && message.sources.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sources",
                        color = palette.secondaryNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { src ->
                            Surface(
                                color = Color(0xFF241145),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, palette.secondaryNeon.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { onOpenSource(src.url) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = null,
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = src.title,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isUser) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!message.failed) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onCopy)
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy response",
                                        tint = TextSecondaryLavender,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text("Copy", color = TextSecondaryLavender, fontSize = 11.sp)
                                }
                            }
                            if (isLatestModelReply && !message.failed) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onRegenerate)
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("ai_regenerate_button"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Regenerate response",
                                        tint = palette.secondaryNeon,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text("Regenerate", color = palette.secondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (message.failed) {
                                Surface(
                                    color = Color(0x44FF1744),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(10.dp))
                                        .clickable(onClick = onRetry)
                                        .testTag("ai_retry_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Retry request",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Retry", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timeStr,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                        if (isUser) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Delivered",
                                tint = ReadTickCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(
    streamingText: String,
    palette: ChatThemePalette
) {
    val transition = rememberInfiniteTransition(label = "ai_typing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150, easing = LinearEasing), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300, easing = LinearEasing), RepeatMode.Reverse),
        label = "d3"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_chatingtyping_ai_avatar_1797308287690),
            contentDescription = "chatingtypingAI typing",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .border(1.5.dp, palette.secondaryNeon, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        val bubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        Surface(
            color = BubbleIncomingDark,
            shape = bubbleShape,
            modifier = Modifier
                .widthIn(max = 305.dp)
                .border(1.2.dp, palette.secondaryNeon.copy(alpha = 0.8f), bubbleShape)
        ) {
            if (streamingText.isBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(dot1, dot2, dot3).forEach { alpha ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(alpha)
                                .clip(CircleShape)
                                .background(palette.secondaryNeon)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Thinking…", color = TextSecondaryLavender, fontSize = 12.sp)
                }
            } else {
                Text(
                    text = streamingText,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
