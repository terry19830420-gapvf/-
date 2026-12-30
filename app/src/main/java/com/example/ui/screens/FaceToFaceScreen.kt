package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ConversationMessageEntity
import com.example.data.model.InterpretLanguage
import com.example.data.model.SpeechState
import com.example.data.model.TranslationSource
import com.example.ui.components.AnimatedWaveformBar
import com.example.ui.theme.TaiVietTokens

@Composable
fun FaceToFaceScreen(
    lastFromZh: ConversationMessageEntity?,
    lastFromVi: ConversationMessageEntity?,
    speechState: SpeechState,
    onMicClick: (InterpretLanguage) -> Unit,
    onSpeak: (String, InterpretLanguage, String) -> Unit,
    onSpeakSlow: (String, InterpretLanguage, String) -> Unit = { t, l, k -> onSpeak(t, l, k) },
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        // Top half: rotated 180° for the Vietnamese speaker across the table
        FaceToFaceHalfPane(
            language = InterpretLanguage.VI_VN,
            displayedTranslation = lastFromZh?.translatedText.orEmpty(),
            displayedOriginal = lastFromZh?.sourceText.orEmpty(),
            translationSourceLabel = lastFromZh?.let {
                TranslationSource.fromKey(it.translationSource).bilingualLabel
            },
            emptyHint = "Chạm micro để nói tiếng Việt",
            micLabel = "Nói tiếng Việt",
            stopLabel = "Dừng nghe",
            speechState = speechState,
            onMicClick = { onMicClick(InterpretLanguage.VI_VN) },
            onReplay = {
                lastFromZh?.let {
                    onSpeak(it.translatedText, InterpretLanguage.VI_VN, "ftf_vi_${it.id}")
                }
            },
            onReplaySlow = {
                lastFromZh?.let {
                    onSpeakSlow(it.translatedText, InterpretLanguage.VI_VN, "ftf_vi_slow_${it.id}")
                }
            },
            slowLabel = "Chậm",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer { rotationZ = 180f },
        )

        // Center divider bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "面對面模式 • Đối diện",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalIconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("exit_face_to_face_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "退出面對面模式",
                    )
                }
            }
        }

        // Bottom half: right-side up for the Taiwanese speaker
        FaceToFaceHalfPane(
            language = InterpretLanguage.ZH_TW,
            displayedTranslation = lastFromVi?.translatedText.orEmpty(),
            displayedOriginal = lastFromVi?.sourceText.orEmpty(),
            translationSourceLabel = lastFromVi?.let {
                TranslationSource.fromKey(it.translationSource).bilingualLabel
            },
            emptyHint = "點擊麥克風說台灣國語",
            micLabel = "說中文",
            stopLabel = "停止聆聽",
            speechState = speechState,
            onMicClick = { onMicClick(InterpretLanguage.ZH_TW) },
            onReplay = {
                lastFromVi?.let {
                    onSpeak(it.translatedText, InterpretLanguage.ZH_TW, "ftf_zh_${it.id}")
                }
            },
            onReplaySlow = {
                lastFromVi?.let {
                    onSpeakSlow(it.translatedText, InterpretLanguage.ZH_TW, "ftf_zh_slow_${it.id}")
                }
            },
            slowLabel = "慢速",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun FaceToFaceHalfPane(
    language: InterpretLanguage,
    displayedTranslation: String,
    displayedOriginal: String,
    translationSourceLabel: String?,
    emptyHint: String,
    micLabel: String,
    stopLabel: String,
    speechState: SpeechState,
    onMicClick: () -> Unit,
    onReplay: () -> Unit,
    onReplaySlow: () -> Unit,
    slowLabel: String,
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    val accent = ext.accentFor(language)
    val onAccent = ext.onAccentFor(language)
    val container = ext.containerFor(language)
    val onContainer = ext.onContainerFor(language)
    val isListening = speechState is SpeechState.Listening && speechState.language == language

    Column(
        modifier = modifier
            .background(container)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.14f),
            ) {
                Text(
                    text = language.nativeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            if (displayedTranslation.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onReplaySlow,
                        modifier = Modifier.testTag("ftf_slow_${language.code}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SlowMotionVideo,
                            contentDescription = "慢速朗讀 0.75x · Đọc chậm",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = slowLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                        )
                    }
                    FilledTonalIconButton(onClick = onReplay) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "播放語音 · Phát âm",
                            tint = accent,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isListening) {
                AnimatedWaveformBar(
                    rmsLevel = (speechState as SpeechState.Listening).rmsLevel,
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(44.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = speechState.partialText.ifBlank {
                        if (language == InterpretLanguage.ZH_TW) "請說話…" else "Hãy nói…"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = onContainer,
                    textAlign = TextAlign.Center,
                )
            } else if (displayedTranslation.isNotBlank()) {
                Text(
                    text = displayedTranslation,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    textAlign = TextAlign.Center,
                )
                if (displayedOriginal.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = displayedOriginal,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainer.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                }
                if (!translationSourceLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = translationSourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = onContainer.copy(alpha = 0.56f),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.titleLarge,
                    color = onContainer.copy(alpha = 0.55f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        Button(
            onClick = onMicClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isListening) MaterialTheme.colorScheme.error else accent,
                contentColor = if (isListening) MaterialTheme.colorScheme.onError else onAccent,
            ),
            modifier = Modifier
                .height(60.dp)
                .fillMaxWidth(0.72f),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(onAccent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isListening) stopLabel else micLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
