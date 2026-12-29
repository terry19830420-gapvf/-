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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.ui.theme.TaiVietTokens

@Composable
fun OfflineModelBadge(
    status: OfflineModelStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    val (bg, fg, label, dotColor) = when (status) {
        OfflineModelStatus.Ready -> Quad(
            ext.readyGreenContainer,
            ext.readyGreen,
            "離線就緒",
            ext.readyGreen,
        )
        OfflineModelStatus.Downloading -> Quad(
            ext.warningAmberContainer,
            ext.warningAmber,
            "下載中",
            ext.warningAmber,
        )
        OfflineModelStatus.Checking -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "檢查中",
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is OfflineModelStatus.NotDownloaded -> Quad(
            ext.warningAmberContainer,
            ext.warningAmber,
            "需下載",
            ext.warningAmber,
        )
        is OfflineModelStatus.Error -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            "離線異常",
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
    requireWifi: Boolean,
    onDownload: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = TaiVietTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = when (status) {
                    OfflineModelStatus.Ready -> Icons.Rounded.CloudDone
                    OfflineModelStatus.Downloading -> Icons.Rounded.CloudDownload
                    is OfflineModelStatus.Error -> Icons.Rounded.ErrorOutline
                    else -> Icons.Rounded.CloudOff
                },
                contentDescription = null,
                tint = when (status) {
                    OfflineModelStatus.Ready -> ext.readyGreen
                    is OfflineModelStatus.Error -> MaterialTheme.colorScheme.error
                    else -> ext.warningAmber
                },
            )
        },
        title = {
            Text(
                text = when (status) {
                    OfflineModelStatus.Ready -> "離線翻譯已就緒"
                    OfflineModelStatus.Downloading -> "正在下載離線語言包"
                    is OfflineModelStatus.Error -> "無法連線或下載失敗"
                    else -> "下載離線台越翻譯包"
                },
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when (status) {
                        OfflineModelStatus.Ready -> "已安裝中文與越南語離線翻譯模型，沒有網路也能即時翻譯。台灣用語轉換功能已內建於本機。"
                        OfflineModelStatus.Downloading -> "正在本機安裝 ML Kit 離線模型（中文 + 越南語約 60 MB），請稍候並保持連線。"
                        is OfflineModelStatus.Error -> status.message
                        else -> "首次翻譯前需下載中文與越南語離線模型（約 60 MB），完成後即可完全離線使用。" +
                            if (requireWifi) "\n（目前設定為僅限 Wi-Fi 下載）" else ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (status == OfflineModelStatus.Downloading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("下載中，完成後自動啟用…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenVoiceSettings()
                    },
                    modifier = Modifier.testTag("dialog_open_voice_settings"),
                ) {
                    Text("檢查系統離線語音輸入包（zh-TW / vi-VN）")
                }
            }
        },
        confirmButton = {
            if (status != OfflineModelStatus.Ready && status != OfflineModelStatus.Downloading) {
                Button(
                    onClick = onDownload,
                    modifier = Modifier.testTag("dialog_download_model_button"),
                ) {
                    Text("立即下載")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_ok_button"),
                ) {
                    Text("關閉")
                }
            }
        },
        dismissButton = {
            if (status != OfflineModelStatus.Ready && status != OfflineModelStatus.Downloading) {
                TextButton(onClick = onDismiss) {
                    Text("稍後")
                }
            }
        },
    )
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
