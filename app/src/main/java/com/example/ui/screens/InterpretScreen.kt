package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConversationMessageEntity
import com.example.data.model.AppSettings
import com.example.data.model.InterpretLanguage
import com.example.data.model.OfflineModelStatus
import com.example.data.model.SpeechState
import com.example.data.model.TranslationSource
import com.example.ui.components.AnimatedWaveformBar
import com.example.ui.components.OfflineModelBadge
import com.example.ui.theme.TaiVietTokens

@Composable
fun InterpretScreen(
    messages: List<ConversationMessageEntity>,
    settings: AppSettings,
    modelStatus: OfflineModelStatus,
    speechState: SpeechState,
    speakingUtteranceId: String?,
    onMicClick: (InterpretLanguage) -> Unit,
    onCancelListening: () -> Unit,
    onClearError: () -> Unit,
    onTextSubmit: (InterpretLanguage, String) -> Unit,
    onSpeak: (String, InterpretLanguage, String) -> Unit,
    onSpeakSlow: (String, InterpretLanguage, String) -> Unit = { t, l, k -> onSpeak(t, l, k) },
    onToggleStar: (ConversationMessageEntity) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onShowFullscreen: (String, String, InterpretLanguage) -> Unit,
    onOpenModelDialog: () -> Unit,
    onOpenFaceToFace: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onDownloadSpeechPack: (InterpretLanguage) -> Unit,
    onToggleContinuousMode: () -> Unit,
    onToggleDialect: () -> Unit,
    onNotify: (String) -> Unit,
    isOnline: Boolean = false,
    speechPacksMissing: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var showKeyboardInput by rememberSaveable { mutableStateOf(false) }
    var textInputLanguage by rememberSaveable { mutableStateOf(InterpretLanguage.ZH_TW) }
    var draftText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "台越口譯",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OfflineModelBadge(
                    status = modelStatus,
                    isOnline = isOnline,
                    speechPacksMissing = speechPacksMissing,
                    onClick = onOpenModelDialog,
                )
            }
            FilledTonalButton(
                onClick = onOpenFaceToFace,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("face_to_face_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = "面對面分屏模式",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("面對面", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Subtle offline backup prompt only when device is offline AND models aren't ready
        // (Never asks the user to turn on internet/network.)
        AnimatedVisibility(
            visible = !isOnline && modelStatus is OfflineModelStatus.NotDownloaded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Surface(
                onClick = onOpenModelDialog,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("offline_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "離線備援模型尚未安裝",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "目前仍可使用內建常用語與精準直譯表。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "管理",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.zhAccent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Conversation Stream or Empty Welcome State
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (messages.isEmpty()) {
                EmptyInterpretState(
                    onQuickPhrase = { lang, text ->
                        onTextSubmit(lang, text)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .align(Alignment.Center),
                ) {
                    items(
                        items = messages,
                        key = { it.id },
                    ) { msg ->
                        ConversationBubbleCard(
                            message = msg,
                            scaleFactor = settings.displayScale.factor,
                            isSpeaking = speakingUtteranceId == "msg_${msg.id}",
                            isSpeakingSlow = speakingUtteranceId == "msg_slow_${msg.id}",
                            onReplay = {
                                val targetLang = if (msg.targetLangCode == InterpretLanguage.ZH_TW.code) {
                                    InterpretLanguage.ZH_TW
                                } else {
                                    InterpretLanguage.VI_VN
                                }
                                onSpeak(msg.translatedText, targetLang, "msg_${msg.id}")
                            },
                            onReplaySlow = {
                                val targetLang = if (msg.targetLangCode == InterpretLanguage.ZH_TW.code) {
                                    InterpretLanguage.ZH_TW
                                } else {
                                    InterpretLanguage.VI_VN
                                }
                                onSpeakSlow(msg.translatedText, targetLang, "msg_slow_${msg.id}")
                            },
                            onCopy = {
                                clipboard.setText(AnnotatedString(msg.translatedText))
                                onNotify("已複製譯文 · Đã sao chép")
                            },
                            onToggleStar = { onToggleStar(msg) },
                            onFullscreen = {
                                val targetLang = if (msg.targetLangCode == InterpretLanguage.ZH_TW.code) {
                                    InterpretLanguage.ZH_TW
                                } else {
                                    InterpretLanguage.VI_VN
                                }
                                onShowFullscreen(msg.translatedText, msg.sourceText, targetLang)
                            },
                            onDelete = { onDeleteMessage(msg.id) },
                        )
                    }
                }
            }
        }

        // Live Listening / Translating / Error Banner
        AnimatedVisibility(
            visible = speechState !is SpeechState.Idle,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            when (speechState) {
                is SpeechState.Listening -> {
                    val accent = ext.accentFor(speechState.language)
                    val container = ext.containerFor(speechState.language)
                    Surface(
                        color = container,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = buildString {
                                        append(
                                            if (speechState.language == InterpretLanguage.ZH_TW) {
                                                "正在聆聽台灣國語…"
                                            } else {
                                                "Đang nghe tiếng Việt…"
                                            }
                                        )
                                        if (speechState.usingOnlineFallback) {
                                            append("（連線辨識 · Online）")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent,
                                )
                                IconButton(
                                    onClick = onCancelListening,
                                    modifier = Modifier.testTag("cancel_listening_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "取消聆聽",
                                        tint = accent,
                                    )
                                }
                            }
                            AnimatedWaveformBar(
                                rmsLevel = speechState.rmsLevel,
                                color = accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                            )
                            if (speechState.partialText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = speechState.partialText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.onContainerFor(speechState.language),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                is SpeechState.Translating -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "翻譯中… · Đang dịch…",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = speechState.sourceText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = onCancelListening,
                                modifier = Modifier.testTag("cancel_translating_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "取消翻譯 · Huỷ",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                is SpeechState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = speechState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                if (speechState.canDownloadSpeechPack && speechState.language != null || speechState.canOpenVoiceSettings) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (speechState.canDownloadSpeechPack && speechState.language != null) {
                                            TextButton(
                                                onClick = {
                                                    val lang = speechState.language
                                                    onClearError()
                                                    onDownloadSpeechPack(lang)
                                                },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier.testTag("banner_download_speech_pack"),
                                            ) {
                                                Text("安裝離線語音 · Tải gói giọng", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (speechState.canOpenVoiceSettings) {
                                            TextButton(
                                                onClick = {
                                                    onClearError()
                                                    onOpenVoiceSettings()
                                                },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            ) {
                                                Text("系統設定 · Cài đặt")
                                            }
                                        }
                                    }
                                }
                            }
                            IconButton(onClick = onClearError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "關閉提示 · Đóng",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
                SpeechState.Idle -> Unit
            }
        }

        // Expandable Keyboard Text Input Bar
        AnimatedVisibility(
            visible = showKeyboardInput,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = { textInputLanguage = textInputLanguage.opposite() },
                            shape = RoundedCornerShape(50),
                            color = ext.containerFor(textInputLanguage),
                            modifier = Modifier.testTag("text_input_lang_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = textInputLanguage.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.onContainerFor(textInputLanguage),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "切換輸入語言",
                                    tint = ext.onContainerFor(textInputLanguage),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = textInputLanguage.opposite().shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.onContainerFor(textInputLanguage),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { showKeyboardInput = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "收起鍵盤輸入")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            placeholder = {
                                Text(
                                    if (textInputLanguage == InterpretLanguage.ZH_TW) {
                                        "輸入台灣國語文字…"
                                    } else {
                                        "Nhập tiếng Việt…"
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ext.accentFor(textInputLanguage),
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (draftText.isNotBlank()) {
                                        onTextSubmit(textInputLanguage, draftText)
                                        draftText = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("translate_text_input"),
                        )
                        Surface(
                            onClick = {
                                if (draftText.isNotBlank()) {
                                    onTextSubmit(textInputLanguage, draftText)
                                    draftText = ""
                                }
                            },
                            shape = CircleShape,
                            color = ext.accentFor(textInputLanguage),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("translate_send_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "送出翻譯",
                                    tint = ext.onAccentFor(textInputLanguage),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Dual-Speaker Voice Dock
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Utility quick toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        onClick = onToggleContinuousMode,
                        shape = RoundedCornerShape(50),
                        color = if (settings.continuousMode) {
                            ext.zhContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.testTag("continuous_mode_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = if (settings.continuousMode) ext.zhAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = if (settings.continuousMode) "連續：開" else "連續：關",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (settings.continuousMode) ext.zhOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleDialect,
                        shape = RoundedCornerShape(50),
                        color = ext.viContainer,
                        modifier = Modifier.testTag("dialect_toggle_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "切換北越或南越用語",
                                tint = ext.viAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = settings.vietnameseDialect.labelZh,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.viOnContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Surface(
                        onClick = { showKeyboardInput = !showKeyboardInput },
                        shape = RoundedCornerShape(50),
                        color = if (showKeyboardInput) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.testTag("toggle_keyboard_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Keyboard,
                                contentDescription = "切換文字輸入",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "打字",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Dual Big Speaker Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val listeningZh = speechState is SpeechState.Listening && speechState.language == InterpretLanguage.ZH_TW
                    val listeningVi = speechState is SpeechState.Listening && speechState.language == InterpretLanguage.VI_VN
                    val dialectShort = settings.vietnameseDialect.shortLabel

                    SpeakerMicButton(
                        title = if (listeningZh) "停止聆聽" else "說中文",
                        subtitle = if (listeningZh) "點擊完成" else "台國語 → $dialectShort",
                        isListening = listeningZh,
                        containerColor = if (listeningZh) MaterialTheme.colorScheme.error else ext.zhAccent,
                        contentColor = if (listeningZh) MaterialTheme.colorScheme.onError else ext.zhOnAccent,
                        onClick = { onMicClick(InterpretLanguage.ZH_TW) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mic_zh_button"),
                    )

                    SpeakerMicButton(
                        title = if (listeningVi) "Dừng nghe" else "Nói tiếng Việt",
                        subtitle = if (listeningVi) "Nhấn để dịch" else "$dialectShort → 台國語",
                        isListening = listeningVi,
                        containerColor = if (listeningVi) MaterialTheme.colorScheme.error else ext.viAccent,
                        contentColor = if (listeningVi) MaterialTheme.colorScheme.onError else ext.viOnAccent,
                        onClick = { onMicClick(InterpretLanguage.VI_VN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mic_vi_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakerMicButton(
    title: String,
    subtitle: String,
    isListening: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        tonalElevation = if (isListening) 6.dp else 2.dp,
        shadowElevation = if (isListening) 4.dp else 1.dp,
        modifier = modifier.height(74.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.88f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ConversationBubbleCard(
    message: ConversationMessageEntity,
    scaleFactor: Float,
    isSpeaking: Boolean,
    isSpeakingSlow: Boolean,
    onReplay: () -> Unit,
    onReplaySlow: () -> Unit,
    onCopy: () -> Unit,
    onToggleStar: () -> Unit,
    onFullscreen: () -> Unit,
    onDelete: () -> Unit,
) {
    val ext = TaiVietTokens.colors
    val sourceLang = if (message.sourceLangCode == InterpretLanguage.ZH_TW.code) {
        InterpretLanguage.ZH_TW
    } else {
        InterpretLanguage.VI_VN
    }
    val targetLang = sourceLang.opposite()
    val sourceAccent = ext.accentFor(sourceLang)
    val targetAccent = ext.accentFor(targetLang)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conversation_card_${message.id}"),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left color stripe identifying speaker language
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(140.dp)
                    .background(sourceAccent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.containerFor(sourceLang),
                    ) {
                        Text(
                            text = "${sourceLang.shortLabel} → ${targetLang.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onContainerFor(sourceLang),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "刪除此筆紀錄 · Xoá",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = message.sourceText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (14 * scaleFactor).sp,
                        lineHeight = (20 * scaleFactor).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.translatedText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = (20 * scaleFactor).sp,
                        lineHeight = (28 * scaleFactor).sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = targetAccent,
                )

                val txSource = TranslationSource.fromKey(message.translationSource)
                val sourceColor = if (txSource == TranslationSource.AI) {
                    ext.zhAccent.copy(alpha = 0.9f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translation_source_${message.id}"),
                ) {
                    Icon(
                        imageVector = if (txSource == TranslationSource.AI) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.OfflinePin
                        },
                        contentDescription = null,
                        tint = if (txSource == TranslationSource.AI) {
                            ext.zhAccent.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = txSource.bilingualLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sourceColor,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    IconButton(
                        onClick = onReplay,
                        modifier = Modifier.testTag("replay_button_${message.id}"),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "播放譯文語音 · Phát âm",
                            tint = targetAccent,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    TextButton(
                        onClick = onReplaySlow,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("replay_slow_button_${message.id}"),
                    ) {
                        Icon(
                            imageVector = if (isSpeakingSlow) Icons.Rounded.Stop else Icons.Rounded.SlowMotionVideo,
                            contentDescription = "慢速朗讀 0.75x · Đọc chậm",
                            tint = targetAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isSpeakingSlow) "停止" else "慢速",
                            style = MaterialTheme.typography.labelSmall,
                            color = targetAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "複製譯文 · Sao chép",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            imageVector = if (message.isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "收藏至常用語 · Lưu",
                            tint = if (message.isStarred) ext.warningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(onClick = onFullscreen) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "放大顯示給對方看 · Phóng to",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInterpretState(
    onQuickPhrase: (InterpretLanguage, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_interpret)
    } else {
        null
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = R.drawable.img_empty_interpret,
            contentDescription = "台灣與越南雙向茶杯聲波插圖",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(28.dp)),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "點擊下方麥克風開始對話",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Chạm micro bên dưới để bắt đầu hội thoại",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { onQuickPhrase(InterpretLanguage.ZH_TW, "你好，請問這個多少錢？") },
                label = { Text("試試：多少錢？") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                modifier = Modifier.testTag("starter_zh_chip"),
            )
            AssistChip(
                onClick = { onQuickPhrase(InterpretLanguage.VI_VN, "Xin chào, bạn khỏe không?") },
                label = { Text("Xin chào") },
                modifier = Modifier.testTag("starter_vi_chip"),
            )
        }
    }
}
