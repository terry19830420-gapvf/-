package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.ai.ensureAndReadDebugAppCheckToken
import com.example.data.ai.firebaseInitDiagnostic
import com.example.data.ai.firebaseProjectIdOrNull
import com.example.data.ai.readDebugAppCheckToken
import com.example.data.model.AppSettings
import com.example.data.model.DisplayScale
import com.example.data.model.OfflineModelStatus
import com.example.data.model.PackStatus
import com.example.data.model.VietnameseDialect
import com.example.data.model.VoiceDiagnostics
import com.example.data.translator.VietnameseDialectConverter
import com.example.ui.components.PackStatusRow
import com.example.ui.theme.TaiVietTokens
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: AppSettings,
    modelStatus: OfflineModelStatus,
    lastAiStatus: String = "尚未呼叫 AI 翻譯",
    zhSpeechStatus: PackStatus,
    viSpeechStatus: PackStatus,
    isInstallingAll: Boolean,
    diagnostics: VoiceDiagnostics,
    onRefreshStatus: () -> Unit,
    onDownloadModels: () -> Unit,
    onInstallAllPacks: () -> Unit,
    onDeleteModels: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenTtsInstaller: () -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetContinuousMode: (Boolean) -> Unit,
    onSetUseTaiwanTerms: (Boolean) -> Unit,
    onSetRequireWifi: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetDisplayScale: (DisplayScale) -> Unit,
    onSetVietnameseDialect: (VietnameseDialect) -> Unit,
    onSetPreferredViVoice: (String) -> Unit,
    onClearHistory: () -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var debugTokenPreview by remember(lastAiStatus) {
        mutableStateOf(if (BuildConfig.DEBUG) readDebugAppCheckToken(context) else null)
    }
    var isFetchingDebugToken by remember { mutableStateOf(false) }
    val showDebugTokenHelper = BuildConfig.DEBUG &&
        firebaseInitDiagnostic == null &&
        lastAiStatus.contains("403")

    LaunchedEffect(showDebugTokenHelper) {
        if (showDebugTokenHelper && debugTokenPreview.isNullOrBlank()) {
            debugTokenPreview = ensureAndReadDebugAppCheckToken(context)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "離線與設定",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Cài đặt ngoại tuyến & giọng nói",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onRefreshStatus,
                modifier = Modifier.testTag("refresh_status_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新整理離線狀態")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
        ) {
            // 1. Offline Translation Backup Model Card
            item {
                SettingsSectionCard(title = "智慧雙引擎（AI 優先＋離線備援）") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = when (modelStatus) {
                                OfflineModelStatus.Ready -> Icons.Rounded.CloudDone
                                OfflineModelStatus.Downloading -> Icons.Rounded.CloudDownload
                                else -> Icons.Rounded.CloudDownload
                            },
                            contentDescription = null,
                            tint = when (modelStatus) {
                                OfflineModelStatus.Ready -> ext.readyGreen
                                else -> ext.warningAmber
                            },
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (modelStatus) {
                                    OfflineModelStatus.Ready -> "已安裝（完全離線可用）"
                                    OfflineModelStatus.Downloading -> "正在下載語言模型…"
                                    OfflineModelStatus.Checking -> "檢查安裝狀態中…"
                                    is OfflineModelStatus.Error -> "狀態異常"
                                    is OfflineModelStatus.NotDownloaded -> "尚未安裝完整離線模型"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when (modelStatus) {
                                    is OfflineModelStatus.Error -> modelStatus.message
                                    else -> "有網路時自動使用 Firebase AI（Gemini）翻譯；無網路時自動改用 ML Kit（約 60 MB）與常用語備援。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "AI 狀態：$lastAiStatus",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("settings_ai_status_text"),
                            )
                            if (showDebugTokenHelper) {
                                val projectId = remember(lastAiStatus) { firebaseProjectIdOrNull(context) }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = buildString {
                                        append("僅限開發測試版（正式版自動驗證，一般用戶不會看到）：")
                                        if (!projectId.isNullOrBlank()) {
                                            append("請將 Token 貼至 Firebase 專案「$projectId」的 App Check 白名單")
                                        } else {
                                            append("請將 Token 貼至 Firebase Console → App Check 白名單")
                                        }
                                        if (!debugTokenPreview.isNullOrBlank()) {
                                            append("（${debugTokenPreview!!.take(8)}…${debugTokenPreview!!.takeLast(6)}）。")
                                        } else {
                                            append("。")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (modelStatus == OfflineModelStatus.Downloading) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        }
                    }

                    if (showDebugTokenHelper) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                if (isFetchingDebugToken) return@OutlinedButton
                                isFetchingDebugToken = true
                                scope.launch {
                                    val token = ensureAndReadDebugAppCheckToken(context)
                                    isFetchingDebugToken = false
                                    debugTokenPreview = token
                                    if (!token.isNullOrBlank()) {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("App Check Debug Token", token),
                                        )
                                        onNotify("已複製開發測試 Token")
                                    } else {
                                        onNotify("無法讀取 Token，請確認 google-services.json 已打包")
                                    }
                                }
                            },
                            enabled = !isFetchingDebugToken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_copy_debug_token_button"),
                        ) {
                            if (isFetchingDebugToken) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("讀取中…")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "複製開發測試 Token",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("複製開發測試 Token（App Check）")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (modelStatus != OfflineModelStatus.Ready) {
                            Button(
                                onClick = onDownloadModels,
                                enabled = modelStatus != OfflineModelStatus.Downloading,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_download_model_button"),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("下載離線翻譯包")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDeleteModels,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_delete_model_button"),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("刪除模型釋放空間")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "僅限 Wi-Fi 下載模型",
                        subtitle = "避免消耗行動網路流量",
                        checked = settings.requireWifiForDownload,
                        onCheckedChange = onSetRequireWifi,
                    )
                }
            }

            // 2. Device Offline Speech & TTS Packs + One-Tap Installer
            item {
                SettingsSectionCard(title = "離線語音辨識與朗讀套件") {
                    Text(
                        text = "Android 14+ 可由下方一鍵下載「台灣國語」與「越南語」離線辨識包；朗讀（TTS）套件因系統安全限制需開啟一次系統安裝頁。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onInstallAllPacks,
                        enabled = !isInstallingAll && modelStatus !is OfflineModelStatus.Downloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_install_all_button"),
                    ) {
                        if (isInstallingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在啟動離線套件安裝…")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("一鍵安裝全部離線套件（翻譯＋雙語辨識）")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PackStatusRow(label = "台灣國語離線辨識（zh-TW）", status = zhSpeechStatus)
                    PackStatusRow(label = "越南語離線辨識（vi-VN）", status = viSpeechStatus)
                    if (
                        zhSpeechStatus is PackStatus.Failed ||
                        zhSpeechStatus is PackStatus.Unsupported ||
                        zhSpeechStatus is PackStatus.NotInstalled ||
                        viSpeechStatus is PackStatus.Failed ||
                        viSpeechStatus is PackStatus.Unsupported ||
                        viSpeechStatus is PackStatus.NotInstalled
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.warningAmberContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("speech_pack_manual_guide"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "台灣國語（zh-TW）若顯示「需手動下載」",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "部分手機（如三星 Galaxy）由 Google 語音服務統一管理，無法從 App 內一鍵下載；不影響有網路時的即時辨識與 AI 翻譯。若要完全離線使用：\n1. 點下方「語音輸入設定」\n2. 確認預設為 Google → 進入「離線語音辨識」\n3. 下載「中文（台灣）」，完成後按右上角重新整理",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                    DiagnosticRow(
                        label = "系統語音辨識服務",
                        ok = diagnostics.speechRecognitionAvailable,
                        okText = "可用",
                        missingText = "未偵測到",
                    )
                    DiagnosticRow(
                        label = "台灣國語朗讀（zh-TW）",
                        ok = diagnostics.zhTwTtsAvailable,
                        okText = if (diagnostics.zhTwTtsInstalledOffline) "已安裝離線" else "可用（建議安裝離線）",
                        missingText = "尚未安裝",
                    )
                    DiagnosticRow(
                        label = "越南語朗讀（vi-VN）",
                        ok = diagnostics.viVnTtsAvailable,
                        okText = if (diagnostics.viVnTtsInstalledOffline) "已安裝離線" else "可用（建議安裝離線）",
                        missingText = "尚未安裝",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenVoiceSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_voice_input_settings"),
                        ) {
                            Icon(Icons.Rounded.SettingsVoice, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("語音輸入設定")
                        }
                        OutlinedButton(
                            onClick = onOpenTtsInstaller,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_tts_settings"),
                        ) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("安裝朗讀語音")
                        }
                    }
                }
            }

            // 2.5. Northern / Southern Vietnamese Dialect Selection & Glossary Preview
            item {
                var showGlossary by remember { mutableStateOf(false) }
                SettingsSectionCard(title = "越南語地區用語（北越 / 南越）") {
                    Text(
                        text = "離線翻譯與常用語會依您的選擇轉換南北越慣用詞彙；聽取南越口語時也會自動對應至標準語以提升準確度。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VietnameseDialect.entries.forEach { dialect ->
                            val selected = settings.vietnameseDialect == dialect
                            FilterChip(
                                selected = selected,
                                onClick = { onSetVietnameseDialect(dialect) },
                                label = {
                                    Text(
                                        text = "${dialect.shortLabel}（${dialect.regionHint.removeSuffix("用語")}）",
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_dialect_${dialect.key}"),
                            )
                        }
                    }

                    if (diagnostics.availableViVoices.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "越南語朗讀聲線（裝置內已安裝 ${diagnostics.availableViVoices.size} 組）",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = settings.preferredViVoiceName.isBlank(),
                                onClick = { onSetPreferredViVoice("") },
                                label = { Text("自動（優先使用離線聲線）") },
                            )
                            diagnostics.availableViVoices.forEach { voiceOpt ->
                                FilterChip(
                                    selected = settings.preferredViVoiceName == voiceOpt.name,
                                    onClick = { onSetPreferredViVoice(voiceOpt.name) },
                                    label = { Text(voiceOpt.displayLabel) },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = { showGlossary = !showGlossary },
                        modifier = Modifier.testTag("toggle_dialect_glossary_button"),
                    ) {
                        Text(if (showGlossary) "收起南北越常用詞對照表" else "查看南北越常用詞對照表（12 組）")
                    }

                    if (showGlossary) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = "台灣國語",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.zhAccent,
                                modifier = Modifier.weight(0.9f),
                            )
                            Text(
                                text = "北越 Miền Bắc",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1.1f),
                            )
                            Text(
                                text = "南越 Miền Nam",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.viAccent,
                                modifier = Modifier.weight(1.1f),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        VietnameseDialectConverter.glossaryPreview.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.zhTw,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(0.9f),
                                )
                                Text(
                                    text = item.northern,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.vietnameseDialect == VietnameseDialect.NORTHERN) {
                                        ext.zhAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1.1f),
                                )
                                Text(
                                    text = item.southern,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.vietnameseDialect == VietnameseDialect.SOUTHERN) {
                                        ext.viAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1.1f),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }

            // 3. Interpreter Behavior Preferences
            item {
                SettingsSectionCard(title = "口譯偏好設定") {
                    SettingsToggleRow(
                        title = "自動朗讀譯文",
                        subtitle = "翻譯完成後立即念出對方語言",
                        checked = settings.autoSpeak,
                        onCheckedChange = onSetAutoSpeak,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "連續對談模式",
                        subtitle = "朗讀完畢後自動開啟對方麥克風",
                        checked = settings.continuousMode,
                        onCheckedChange = onSetContinuousMode,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "台灣用語自動轉換",
                        subtitle = "內建繁體與台灣詞彙：捷運、計程車、軟體、品質、結帳",
                        checked = settings.useTaiwanTerms,
                        onCheckedChange = onSetUseTaiwanTerms,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("朗讀語速", style = MaterialTheme.typography.titleSmall)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.zhContainer,
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", settings.speechRate)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.zhOnContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Slider(
                            value = settings.speechRate,
                            onValueChange = onSetSpeechRate,
                            valueRange = 0.75f..1.25f,
                            steps = 3,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Text("譯文字體大小", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DisplayScale.entries.forEach { scale ->
                                FilterChip(
                                    selected = settings.displayScale == scale,
                                    onClick = { onSetDisplayScale(scale) },
                                    label = { Text(scale.label) },
                                )
                            }
                        }
                    }
                }
            }

            // 4. Data & History
            item {
                SettingsSectionCard(title = "紀錄管理") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("清除口譯對話紀錄", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "不會影響已收藏與內建的常用語口袋書",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { showClearDialog = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier.testTag("clear_history_button"),
                        ) {
                            Text("清除")
                        }
                    }
                }
            }

            // 5. About & Developers
            item {
                SettingsSectionCard(title = "關於與開發團隊") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "台越口譯",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.zhContainer,
                        ) {
                            Text(
                                text = "v1.0",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.zhOnContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "開發者：Terry Tai · Denis Do",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("developer_credits_text"),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "台灣國語與越南語雙向口譯・AI 優先＋離線備援（預設南越用語）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清除對話紀錄") },
            text = { Text("確定要清除所有即時口譯對話紀錄嗎？") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("確定清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = TaiVietTokens.colors.zhAccent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    ok: Boolean,
    okText: String,
    missingText: String,
) {
    val ext = TaiVietTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                contentDescription = null,
                tint = if (ok) ext.readyGreen else ext.warningAmber,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (ok) okText else missingText,
                style = MaterialTheme.typography.labelMedium,
                color = if (ok) ext.readyGreen else ext.warningAmber,
            )
        }
    }
}
