package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.PhrasebookEntity
import com.example.data.model.InterpretLanguage
import com.example.data.model.PhraseCategory
import com.example.data.model.VietnameseDialect
import com.example.data.translator.VietnameseDialectConverter
import com.example.ui.theme.TaiVietTokens

@Composable
fun PhrasebookScreen(
    phrases: List<PhrasebookEntity>,
    vietnameseDialect: VietnameseDialect,
    speakingUtteranceId: String?,
    onSpeak: (String, InterpretLanguage, String) -> Unit,
    onToggleStar: (PhrasebookEntity) -> Unit,
    onToggleDialect: () -> Unit,
    onAddPhrase: (String, String, String, String) -> Unit,
    onDeletePhrase: (Long) -> Unit,
    onShowFullscreen: (String, String, InterpretLanguage) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = TaiVietTokens.colors
    val clipboard = LocalClipboardManager.current

    var selectedCategory by rememberSaveable { mutableStateOf(PhraseCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    val filteredPhrases by remember(phrases, selectedCategory, searchQuery) {
        derivedStateOf {
            phrases.filter { item ->
                val matchCat = when (selectedCategory) {
                    PhraseCategory.ALL -> true
                    PhraseCategory.STARRED -> item.isStarred
                    else -> item.categoryKey == selectedCategory.key
                }
                val q = searchQuery.trim().lowercase()
                val matchQuery = q.isEmpty() ||
                    item.zhTwText.lowercase().contains(q) ||
                    item.viText.lowercase().contains(q) ||
                    item.note.lowercase().contains(q)
                matchCat && matchQuery
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "常用語口袋書",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "內建 100% 離線可用 • ${vietnameseDialect.labelVi}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    onClick = onToggleDialect,
                    shape = RoundedCornerShape(50),
                    color = ext.viContainer,
                    modifier = Modifier.testTag("phrasebook_dialect_toggle"),
                ) {
                    Text(
                        text = vietnameseDialect.labelZh,
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.viOnContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜尋中文或越南語… · Tìm kiếm") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除搜尋")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("phrasebook_search_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(PhraseCategory.entries) { category ->
                    val selected = selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = category },
                        label = { Text(category.labelZh) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.zhContainer,
                            selectedLabelColor = ext.zhOnContainer,
                        ),
                        modifier = Modifier.testTag("category_chip_${category.key}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filteredPhrases.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (selectedCategory == PhraseCategory.STARRED) {
                                "尚未收藏任何常用語 · Chưa có câu đã lưu"
                            } else {
                                "找不到符合的句子 · Không tìm thấy"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "可點右下角「+」新增自己的雙語常用句。· Chạm + để thêm câu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally),
                ) {
                    items(filteredPhrases, key = { it.id }) { phrase ->
                        val localizedVi = remember(phrase.viText, vietnameseDialect) {
                            VietnameseDialectConverter.localize(phrase.viText, vietnameseDialect)
                        }
                        PhrasebookCard(
                            phrase = phrase,
                            displayedViText = localizedVi,
                            isSpeakingZh = speakingUtteranceId == "phrase_zh_${phrase.id}",
                            isSpeakingVi = speakingUtteranceId == "phrase_vi_${phrase.id}",
                            onSpeakZh = {
                                onSpeak(phrase.zhTwText, InterpretLanguage.ZH_TW, "phrase_zh_${phrase.id}")
                            },
                            onSpeakVi = {
                                onSpeak(localizedVi, InterpretLanguage.VI_VN, "phrase_vi_${phrase.id}")
                            },
                            onToggleStar = { onToggleStar(phrase) },
                            onCopy = {
                                clipboard.setText(AnnotatedString("${phrase.zhTwText}\n$localizedVi"))
                                onNotify("已複製雙語句子 · Đã sao chép")
                            },
                            onFullscreen = {
                                onShowFullscreen(localizedVi, phrase.zhTwText, InterpretLanguage.VI_VN)
                            },
                            onDelete = if (phrase.isCustom) {
                                { onDeletePhrase(phrase.id) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ext.zhAccent,
            contentColor = ext.zhOnAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_phrase_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "新增常用語")
        }
    }

    if (showAddDialog) {
        AddPhraseDialog(
            onAdd = { catKey, zh, vi, note ->
                onAddPhrase(catKey, zh, vi, note)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun PhrasebookCard(
    phrase: PhrasebookEntity,
    displayedViText: String,
    isSpeakingZh: Boolean,
    isSpeakingVi: Boolean,
    onSpeakZh: () -> Unit,
    onSpeakVi: () -> Unit,
    onToggleStar: () -> Unit,
    onCopy: () -> Unit,
    onFullscreen: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val ext = TaiVietTokens.colors
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = phrase.zhTwText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ext.zhAccent,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = displayedViText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ext.viAccent,
                    )
                    if (phrase.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = phrase.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (phrase.isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "收藏",
                        tint = if (phrase.isStarred) ext.warningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = onSpeakZh,
                    shape = RoundedCornerShape(50),
                    color = ext.zhContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isSpeakingZh) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "播放中文",
                            tint = ext.zhAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "念中文",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.zhOnContainer,
                        )
                    }
                }

                Surface(
                    onClick = onSpeakVi,
                    shape = RoundedCornerShape(50),
                    color = ext.viContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isSpeakingVi) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "播放越語",
                            tint = ext.viAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Đọc tiếng Việt",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.viOnContainer,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "複製",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onFullscreen) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "放大顯示",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "刪除自訂句",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPhraseDialog(
    onAdd: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var zhText by remember { mutableStateOf("") }
    var viText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(PhraseCategory.DAILY) }

    val selectableCategories = listOf(
        PhraseCategory.GREETING,
        PhraseCategory.TRANSIT,
        PhraseCategory.DINING,
        PhraseCategory.WORK,
        PhraseCategory.MEDICAL,
        PhraseCategory.DAILY,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增雙語常用語") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = zhText,
                    onValueChange = { zhText = it },
                    label = { Text("台灣國語（繁體）") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = viText,
                    onValueChange = { viText = it },
                    label = { Text("Tiếng Việt（越南語）") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("備註（選填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(selectableCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelZh) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(category.key, zhText, viText, noteText) },
                enabled = zhText.isNotBlank() && viText.isNotBlank(),
            ) {
                Text("儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
