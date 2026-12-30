package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.OfflineModelStatus
import com.example.data.model.PackStatus
import com.example.ui.theme.TaiVietTokens

@Composable
fun OfflineModelBadge(
    status: OfflineModelStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOnline: Boolean = false,
    speechPacksMissing: Boolean = false,
) {
    val ext = TaiVietTokens.colors
    val (bg, fg, label, dotColor) = when {
        isOnline -> Quad(
            ext.zhContainer,
            ext.zhAccent,
            "AI 自動",
            ext.zhAccent,
        )
        status == OfflineModelStatus.Ready && speechPacksMissing -> Quad(
            ext.warningAmberContainer,
            ext.warningAmber,
            "離線翻譯",
            ext.warningAmber,
        )
        status == OfflineModelStatus.Ready -> Quad(
            ext.readyGreenContainer,
            ext.readyGreen,
            "離線就緒",
            ext.readyGreen,
        )
        status == OfflineModelStatus.Downloading -> Quad(
            ext.warningAmberContainer,
            ext.warningAmber,
            "下載中",
            ext.warningAmber,
        )
        status == OfflineModelStatus.Checking -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "檢查中",
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        status is OfflineModelStatus.NotDownloaded -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "離線備援",
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            "備援異常",
            MaterialTheme.colorScheme.error,
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = modifier.testTag("offline_model_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (status == OfflineModelStatus.Downloading || status == OfflineModelStatus.Checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 2.dp,
                    color = fg,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun OfflineModelDialog(
    status: OfflineModelStatus,
    zhSpeechStatus: PackStatus,
    viSpeechStatus: PackStatus,
    isInstallingAll: Boolean,
    requireWifi: Boolean,
    onInstallAll: () -> Unit,
    onOpenTtsInstaller: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = TaiVietTokens.colors
    val allReady = status is OfflineModelStatus.Ready &&
        zhSpeechStatus is PackStatus.Installed &&
        viSpeechStatus is PackStatus.Installed

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (allReady) Icons.Rounded.CloudDone else Icons.Rounded.DownloadForOffline,
                contentDescription = null,
                tint = if (allReady) ext.readyGreen else ext.zhAccent,
            )
        },
        title = {
            Text(
                text = if (allReady) "全部離線套件已就緒" else "一鍵安裝離線套件",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (requireWifi) {
                        "有網路時自動使用 AI 翻譯；預先安裝離線套件後，沒網路也會自動無縫切換為離線翻譯與常用語（目前僅限 Wi-Fi 下載）。"
                    } else {
                        "有網路時自動使用 AI 翻譯；點擊下方可一次安裝離線備援翻譯模型與雙語辨識包，沒網路也能順暢使用。朗讀（TTS）套件因系統限制需開一次系統安裝頁。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                PackStatusRow(
                    label = "離線翻譯引擎（中 ↔ 越）",
                    status = when (status) {
                        OfflineModelStatus.Ready -> PackStatus.Installed
                        OfflineModelStatus.Downloading -> PackStatus.Downloading()
                        OfflineModelStatus.Checking -> PackStatus.Checking
                        is OfflineModelStatus.Error -> PackStatus.Failed(status.message)
                        is OfflineModelStatus.NotDownloaded -> PackStatus.NotInstalled
                    },
                )
                PackStatusRow(
                    label = "台灣國語離線語音（zh-TW）",
                    status = zhSpeechStatus,
                )
                PackStatusRow(
                    label = "越南語離線語音（vi-VN）",
                    status = viSpeechStatus,
                )

                val needsManualSpeechGuide = zhSpeechStatus is PackStatus.Failed ||
                    zhSpeechStatus is PackStatus.Unsupported ||
                    viSpeechStatus is PackStatus.Failed ||
                    viSpeechStatus is PackStatus.Unsupported
                if (needsManualSpeechGuide) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.warningAmberContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "部分手機（如三星）需在「系統設定 → Google 語音 → 離線語音辨識」手動下載「中文（台灣）」，完成後即會顯示已安裝。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenTtsInstaller()
                        },
                        modifier = Modifier.testTag("dialog_open_tts_installer"),
                    ) {
                        Text("安裝朗讀語音（TTS）")
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenVoiceSettings()
                        },
                        modifier = Modifier.testTag("dialog_open_voice_settings"),
                    ) {
                        Text("系統設定")
                    }
                }
            }
        },
        confirmButton = {
            if (!allReady) {
                Button(
                    onClick = onInstallAll,
                    enabled = !isInstallingAll && status !is OfflineModelStatus.Downloading,
                    modifier = Modifier.testTag("dialog_install_all_button"),
                ) {
                    if (isInstallingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("安裝中…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("一鍵安裝全部")
                    }
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_ok_button"),
                ) {
                    Text("完成")
                }
            }
        },
        dismissButton = {
            if (!allReady) {
                TextButton(onClick = onDismiss) {
                    Text("稍後")
                }
            }
        },
    )
}

@Composable
fun PackStatusRow(
    label: String,
    status: PackStatus,
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        when (status) {
            PackStatus.Installed -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ext.readyGreen,
                    modifier = Modifier.size(15.dp),
                )
                Text("已安裝", style = MaterialTheme.typography.labelSmall, color = ext.readyGreen)
            }
            is PackStatus.Downloading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                val pct = status.percent?.let { " $it%" } ?: ""
                Text("下載中$pct", style = MaterialTheme.typography.labelSmall, color = ext.zhAccent)
            }
            PackStatus.Scheduled -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = ext.warningAmber,
                    modifier = Modifier.size(15.dp),
                )
                Text("背景下載中", style = MaterialTheme.typography.labelSmall, color = ext.warningAmber)
            }
            PackStatus.Checking -> Text(
                "檢查中…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is PackStatus.Failed -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = ext.warningAmber,
                    modifier = Modifier.size(15.dp),
                )
                Text("需手動下載", style = MaterialTheme.typography.labelSmall, color = ext.warningAmber)
            }
            PackStatus.Unsupported -> Text(
                "需手動下載",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PackStatus.NotInstalled -> Text(
                "尚未安裝",
                style = MaterialTheme.typography.labelSmall,
                color = ext.warningAmber,
            )
            PackStatus.Unknown -> Text(
                "未偵測",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
