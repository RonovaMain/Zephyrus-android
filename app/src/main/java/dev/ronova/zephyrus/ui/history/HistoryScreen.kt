/*
 * Copyright (c) 2026 Ronova
 * HistoryScreen.kt is part of Zephyrus.
 *
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dev.ronova.zephyrus.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.container
import dev.ronova.zephyrus.data.HistoryItem
import dev.ronova.zephyrus.engine.DlJob
import dev.ronova.zephyrus.engine.FileStore
import dev.ronova.zephyrus.engine.formatDate
import dev.ronova.zephyrus.ui.components.Pill
import dev.ronova.zephyrus.ui.components.ZTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HistoryScreen(onGoDownload: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val cs = MaterialTheme.colorScheme
    val history by c.db.history.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val filtered = remember(history, query) {
        if (query.isBlank()) history
        else history.filter { it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true) }
    }
    // проверяем, на месте ли файлы (пользователь мог удалить их в «Файлах»)
    val presence by produceState(initialValue = emptyMap<Long, Boolean>(), history, tick) {
        value = withContext(Dispatchers.IO) { history.associate { it.id to FileStore.exists(context, it.path) } }
    }
    val missing = filtered.count { presence[it.id] == false }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ZTopBar(
                title = stringResource(R.string.nav_history),
                actions = {
                    IconButton(onClick = { confirmClear = true }, enabled = history.isNotEmpty()) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_clear_title))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, shape = MaterialTheme.shapes.small,
                        placeholder = { Text(stringResource(R.string.history_search)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear)) }
                        },
                    )
                    Text(
                        if (missing > 0) stringResource(R.string.history_count_missing, filtered.size, missing)
                        else stringResource(R.string.history_count, filtered.size),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    )
                }
            }
            if (history.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.history_empty),
                        style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 32.dp),
                    )
                }
            }
            items(filtered, key = { it.id }) { item ->
                val exists = presence[item.id] ?: true
                HistoryCard(
                    item = item, exists = exists,
                    onOpen = {
                        try {
                            context.startActivity(FileStore.openIntent(context, item.path))
                        } catch (e: Exception) {
                            // нет приложения для этого типа файла
                        }
                    },
                    onRedo = {
                        c.downloads.enqueue(
                            DlJob(
                                url = item.url, mode = item.mode, quality = item.quality, historyId = item.id,
                                label = if (item.quality.startsWith("fmt:")) item.format else "",
                                title = item.title,
                            )
                        )
                        onGoDownload()
                    },
                    onDelete = { c.db.deleteHistory(item.id) },
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_text)) },
            confirmButton = {
                TextButton(onClick = {
                    c.db.clearHistory()
                    confirmClear = false
                }) { Text(stringResource(R.string.clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Карточка записи. Действие одно и зависит от состояния: файл на месте — «Открыть»,
 * файл удалён — «Скачать повторно». Убрать запись из списка — значок корзины справа.
 */
@Composable
private fun HistoryCard(item: HistoryItem, exists: Boolean, onOpen: () -> Unit, onRedo: () -> Unit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().alpha(if (exists) 1f else 0.6f),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
        border = BorderStroke(1.dp, cs.outlineVariant),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                item.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(item.format)
                Text(formatDate(item.createdAt), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
            Text(
                item.url, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (exists) {
                    FilledTonalButton(onClick = onOpen, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.open)) }
                } else {
                    OutlinedButton(onClick = onRedo, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.history_redo)) }
                }
                Box(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_delete_entry), tint = cs.onSurfaceVariant)
                }
            }
        }
    }
}
