/*
 * Copyright (c) 2026 Ronova
 * DownloadScreen.kt is part of Zephyrus.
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

package dev.ronova.zephyrus.ui.download

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.container
import dev.ronova.zephyrus.data.siteLabel
import dev.ronova.zephyrus.engine.DlJob
import dev.ronova.zephyrus.engine.DlState
import dev.ronova.zephyrus.engine.FileStore
import dev.ronova.zephyrus.engine.InfoSummary
import dev.ronova.zephyrus.engine.YtDlpArgs
import dev.ronova.zephyrus.engine.extractUrl
import dev.ronova.zephyrus.engine.extractUrls
import dev.ronova.zephyrus.engine.formatDuration
import dev.ronova.zephyrus.engine.formatEta
import dev.ronova.zephyrus.engine.formatSize
import dev.ronova.zephyrus.engine.formatSpeed
import dev.ronova.zephyrus.engine.looksLikeUrl
import dev.ronova.zephyrus.ui.components.DropdownField
import dev.ronova.zephyrus.ui.components.FlatProgress
import dev.ronova.zephyrus.ui.components.ImageLoader
import dev.ronova.zephyrus.ui.components.PrimaryButton
import dev.ronova.zephyrus.ui.components.SectionCard
import dev.ronova.zephyrus.ui.components.StatTile
import dev.ronova.zephyrus.ui.components.SwitchRow
import dev.ronova.zephyrus.ui.components.ZIcons
import dev.ronova.zephyrus.ui.components.ZTopBar
import dev.ronova.zephyrus.ui.components.ZephyrusLogo
import dev.ronova.zephyrus.ui.components.audioQualityOptions
import dev.ronova.zephyrus.ui.components.videoQualityOptions
import kotlinx.coroutines.delay

private sealed interface InfoUi {
    data object Idle : InfoUi
    data object Loading : InfoUi
    data class Ready(val info: InfoSummary) : InfoUi
    data class Failed(val message: String) : InfoUi
}

/** Служебное значение в списке качества: «Выбрать вручную». Не пересекается с реальными значениями качества. */
private const val MANUAL = "manual"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadScreen() {
    val context = LocalContext.current
    val c = context.container
    val cs = MaterialTheme.colorScheme
    val settings by c.settings.state.collectAsStateWithLifecycle()
    val dl by c.downloads.state.collectAsStateWithLifecycle()
    val engine by c.engine.state.collectAsStateWithLifecycle()
    val profiles by c.db.profiles.collectAsStateWithLifecycle()
    val shared by c.sharedUrl.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val infoFailedText = stringResource(R.string.info_failed)
    val urlInvalidText = stringResource(R.string.url_invalid)
    val videoQualities = videoQualityOptions()
    val audioQualities = audioQualityOptions()

    var url by rememberSaveable { mutableStateOf("") }
    var info by remember { mutableStateOf<InfoUi>(InfoUi.Idle) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var videoSel by rememberSaveable { mutableStateOf("") }
    var audioSel by rememberSaveable { mutableStateOf("") }
    var pickedRes by rememberSaveable { mutableStateOf("") }
    var session by rememberSaveable { mutableStateOf("auto") }
    var error by remember { mutableStateOf<String?>(null) }
    var showLog by remember { mutableStateOf(false) }
    var showBatch by rememberSaveable { mutableStateOf(false) }
    var batchText by rememberSaveable { mutableStateOf("") }

    // ссылка из «Поделиться»
    LaunchedEffect(shared) {
        val s = shared
        if (s != null) {
            url = s
            c.sharedUrl.value = null
        }
    }

    // анализ ссылки с задержкой, чтобы не запускать yt-dlp на каждую букву
    LaunchedEffect(url, settings.playlist, session, engine.ready) {
        error = null
        val u = url.trim()
        if (!looksLikeUrl(u) || !engine.ready) {
            info = InfoUi.Idle
            return@LaunchedEffect
        }
        info = InfoUi.Loading
        delay(700)
        val result = c.downloads.fetchInfo(u, settings.playlist, session)
        info = result.fold(
            onSuccess = { InfoUi.Ready(it) },
            onFailure = { InfoUi.Failed(it.message ?: infoFailedText) },
        )
    }

    val ready = info as? InfoUi.Ready
    val videos = ready?.info?.videos.orEmpty()
    val audios = ready?.info?.audios.orEmpty()
    val audioMode = settings.formatMode == "audio"
    val manualAvailable = if (audioMode) audios.isNotEmpty() else videos.isNotEmpty()
    val manualOn = manual && manualAvailable
    val muxedOnly = videos.isNotEmpty() && videos.first().muxed
    val showAudioPick = audioMode || (!muxedOnly && audios.isNotEmpty())

    val qualities = ready?.info?.qualities?.get(settings.videoContainer).orEmpty()
    val wanted = pickedRes.ifEmpty { settings.videoQuality }
    val selectedRes = wanted.toIntOrNull()?.let { max ->
        (qualities.firstOrNull { it.res <= max } ?: qualities.lastOrNull())?.res?.toString()
    } ?: "best"
    val showList = !audioMode && qualities.isNotEmpty()

    LaunchedEffect(url) { pickedRes = "" }

    LaunchedEffect(ready?.info) {
        videoSel = videos.firstOrNull()?.id.orEmpty()
        audioSel = ""
    }

    fun start() {
        val u = url.trim()
        if (!looksLikeUrl(u)) {
            error = urlInvalidText
            return
        }
        var quality = if (audioMode) settings.audioQuality else settings.videoQuality
        if (showList) quality = selectedRes
        var label = ""
        if (manualOn) {
            val (spec, text) = YtDlpArgs.manualSpec(
                context, audioMode, settings.videoContainer,
                videos.firstOrNull { it.id == videoSel }, audios.firstOrNull { it.id == audioSel }, showAudioPick,
            )
            quality = "fmt:$spec"
            label = text
        }
        c.downloads.enqueue(
            DlJob(
                url = u, mode = if (audioMode) "audio" else "video", quality = quality,
                playlist = settings.playlist, session = session, label = label,
                title = ready?.info?.title.orEmpty(),
            )
        )
        url = ""
        info = InfoUi.Idle
    }

    /** Список ссылок: каждая встаёт в очередь с текущими настройками (формат, лучшее качество, плейлист, сессия). */
    fun enqueueAll(urls: List<String>) {
        val quality = if (audioMode) settings.audioQuality else settings.videoQuality
        urls.forEach { u ->
            c.downloads.enqueue(
                DlJob(
                    url = u, mode = if (audioMode) "audio" else "video", quality = quality,
                    playlist = settings.playlist, session = session,
                )
            )
        }
        Toast.makeText(context, context.getString(R.string.batch_added, urls.size), Toast.LENGTH_SHORT).show()
    }

    fun openBatch() {
        // если в буфере есть ссылки — сразу подставляем их
        val clip = clipboard.getText()?.text.orEmpty()
        if (batchText.isBlank() && extractUrls(clip).isNotEmpty()) batchText = clip
        showBatch = true
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ZTopBar(
                title = stringResource(R.string.nav_download),
                leading = { ZephyrusLogo(28.dp) },
                actions = {
                    IconButton(onClick = { openBatch() }) {
                        Icon(ZIcons.Playlist, contentDescription = stringResource(R.string.batch_open))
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
            // состояние движка
            if (engine.error != null) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = cs.errorContainer, contentColor = cs.onErrorContainer),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.engine_failed), fontWeight = FontWeight.SemiBold)
                            Text(engine.error.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else if (!engine.ready || engine.updating) {
                // первый запуск: движок стартует и сразу обновляет yt-dlp; загрузки начнутся после этого
                item {
                    SectionCard {
                        Text(
                            stringResource(if (!engine.ready) R.string.engine_starting else R.string.engine_updating),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlatProgress(null)
                    }
                }
            }

            // ввод и параметры
            item {
                SectionCard {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.url_label)) },
                        placeholder = { Text(stringResource(R.string.url_hint)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        trailingIcon = {
                            if (url.isEmpty()) {
                                IconButton(onClick = {
                                    val text = clipboard.getText()?.text.orEmpty()
                                    val found = extractUrls(text)
                                    if (found.size > 1) {
                                        // в буфере целый список — предлагаем добавить всё сразу
                                        batchText = text
                                        showBatch = true
                                    } else if (text.isNotBlank()) {
                                        url = extractUrl(text) ?: text.trim()
                                    }
                                }) { Icon(ZIcons.Paste, contentDescription = stringResource(R.string.paste)) }
                            } else {
                                IconButton(onClick = { url = "" }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear)) }
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { start() }),
                        isError = error != null,
                    )
                    val err = error
                    if (err != null) Text(err, color = cs.error, style = MaterialTheme.typography.bodySmall)

                    AnimatedVisibility(visible = info !is InfoUi.Idle) { PreviewCard(info) }

                    // видео или аудио
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val modes = listOf(
                            "video" to stringResource(R.string.mode_video, settings.videoContainer.uppercase()),
                            "audio" to stringResource(R.string.mode_audio, settings.audioFormat.uppercase()),
                        )
                        modes.forEachIndexed { i, (mode, label) ->
                            SegmentedButton(
                                selected = settings.formatMode == mode,
                                onClick = { c.settings.update { copy(formatMode = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size, baseShape = MaterialTheme.shapes.small),
                            ) { Text(label) }
                        }
                    }

                    // качество: один список; пункт «Выбрать вручную» появляется, когда ссылка проанализирована
                    val manualLabel = stringResource(R.string.qmode_manual)
                    val qualityOptions = (if (audioMode) audioQualities.map { (text, v) ->
                        val size = audioSize(ready?.info, settings.audioFormat, v)
                        (if (size.isEmpty()) text else "$text · $size") to v
                    } else videoQualities) +
                        (if (manualAvailable) listOf(manualLabel to MANUAL) else emptyList())
                    if (showList) {
                        QualityList(
                            qualities = qualities,
                            selected = if (manualOn) "" else selectedRes,
                            manualLabel = manualLabel.takeIf { manualAvailable },
                            manualSelected = manualOn,
                            onSelect = { v ->
                                manual = false
                                pickedRes = v
                                if (v in YtDlpArgs.VIDEO_QUALITY_VALUES) c.settings.update { copy(videoQuality = v) }
                            },
                            onManual = { manual = true },
                        )
                    } else DropdownField(
                        label = stringResource(R.string.quality_label),
                        options = qualityOptions,
                        selected = if (manualOn) MANUAL else if (audioMode) settings.audioQuality else settings.videoQuality,
                        onSelect = { v ->
                            if (v == MANUAL) {
                                manual = true
                            } else {
                                manual = false
                                c.settings.update { if (audioMode) copy(audioQuality = v) else copy(videoQuality = v) }
                            }
                        },
                    )
                    if (manualOn) {
                        if (!audioMode) {
                            DropdownField(
                                label = stringResource(R.string.quality_video),
                                options = videos.map { it.label to it.id },
                                selected = videoSel,
                                onSelect = { videoSel = it },
                            )
                        }
                        if (showAudioPick) {
                            DropdownField(
                                label = stringResource(R.string.quality_audio),
                                options = listOf(stringResource(R.string.quality_audio_auto) to "") + audios.map { it.label to it.id },
                                selected = audioSel,
                                onSelect = { audioSel = it },
                            )
                        }
                        Text(
                            when {
                                audioMode -> stringResource(R.string.manual_note_audio, settings.audioFormat.uppercase())
                                muxedOnly -> stringResource(R.string.manual_note_muxed)
                                else -> stringResource(R.string.manual_note_merge, settings.videoContainer.uppercase())
                            },
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        )
                    }

                    // выбор сессии нужен, только если есть из чего выбирать
                    if (profiles.isNotEmpty()) {
                        DropdownField(
                            label = stringResource(R.string.session_label),
                            options = listOf(stringResource(R.string.session_auto) to "auto", stringResource(R.string.session_none) to "none") +
                                profiles.map { "${siteLabel(it.site)} · ${it.name}" to it.id },
                            selected = session,
                            onSelect = { session = it },
                        )
                    }
                    SwitchRow(
                        title = stringResource(R.string.playlist_title),
                        description = stringResource(R.string.playlist_desc),
                        checked = settings.playlist,
                        onChecked = { v -> c.settings.update { copy(playlist = v) } },
                    )
                    PrimaryButton(
                        text = stringResource(R.string.start_download),
                        onClick = { start() },
                        enabled = engine.ready,
                        icon = ZIcons.Download,
                    )
                }
            }

            // прогресс
            item {
                AnimatedVisibility(visible = dl.current != null || dl.finished) {
                    ProgressCard(dl, showLog, onToggleLog = { showLog = !showLog })
                }
            }

            // очередь
            if (dl.queue.isNotEmpty()) {
                item {
                    SectionCard(title = stringResource(R.string.queue_title, dl.queue.size)) {
                        dl.queue.forEachIndexed { index, job ->
                            QueueRow(
                                job = job,
                                canMoveUp = index > 0,
                                onMoveUp = { c.downloads.moveToFront(job.id) },
                                onRemove = { c.downloads.removeFromQueue(job.id) },
                            )
                        }
                        TextButton(onClick = { c.downloads.clearQueue() }) { Text(stringResource(R.string.queue_clear)) }
                    }
                }
            }
        }
    }

    if (showBatch) {
        val found = extractUrls(batchText)
        AlertDialog(
            onDismissRequest = { showBatch = false },
            title = { Text(stringResource(R.string.batch_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = batchText,
                        onValueChange = { batchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.batch_hint)) },
                        minLines = 4,
                        maxLines = 8,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Text(
                        stringResource(R.string.batch_found, found.size),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = found.isNotEmpty() && engine.ready,
                    onClick = {
                        enqueueAll(found)
                        batchText = ""
                        showBatch = false
                    },
                ) { Text(stringResource(R.string.batch_add, found.size)) }
            },
            dismissButton = { TextButton(onClick = { showBatch = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Строка очереди: название (или ссылка), тип и две понятные кнопки — «следующим» и «убрать». */
@Composable
private fun QueueRow(job: DlJob, canMoveUp: Boolean, onMoveUp: () -> Unit, onRemove: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                job.title.ifEmpty { job.url },
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (job.mode == "audio") stringResource(R.string.queue_audio) else stringResource(R.string.queue_video),
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
            )
        }
        if (canMoveUp) {
            IconButton(onClick = onMoveUp) { Icon(ZIcons.MoveUp, contentDescription = stringResource(R.string.queue_first)) }
        }
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.queue_remove)) }
    }
}

@Composable
private fun PreviewCard(info: InfoUi) {
    val cs = MaterialTheme.colorScheme
    when (info) {
        InfoUi.Idle -> Unit
        InfoUi.Loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.info_loading), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            FlatProgress(null)
        }
        is InfoUi.Failed -> Text(info.message, color = cs.error, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        is InfoUi.Ready -> {
            val data = info.info
            val bitmap by produceState<Bitmap?>(initialValue = null, data.thumbnail) {
                value = if (data.thumbnail.isNotEmpty()) ImageLoader.load(data.thumbnail) else null
            }
            Surface(shape = MaterialTheme.shapes.small, color = cs.surfaceContainerHigh) {
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(132.dp).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.extraSmall).background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = bitmap
                        if (bmp != null) {
                            Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            ZephyrusLogo(32.dp)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(data.title.ifEmpty { stringResource(R.string.untitled) }, maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                        val playlistMeta = stringResource(R.string.playlist_meta, data.count)
                        val meta = buildList {
                            if (data.uploader.isNotEmpty()) add(data.uploader)
                            if (data.isPlaylist) add(playlistMeta)
                            else formatDuration(data.durationSec).takeIf { it.isNotEmpty() }?.let { add(it) }
                        }.joinToString("  •  ")
                        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(dl: DlState, showLog: Boolean, onToggleLog: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val cs = MaterialTheme.colorScheme
    val p = dl.progress
    val animated by animateFloatAsState(targetValue = p.percent / 100f, label = "progress")

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (dl.finished && dl.current == null) (if (dl.ok) stringResource(R.string.done) else stringResource(R.string.result_error)) else stringResource(p.statusRes),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (p.itemCount > 1) {
                Text(stringResource(R.string.item_of, p.item, p.itemCount), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
        // что именно сейчас скачивается — особенно полезно, когда в очереди несколько загрузок
        val currentName = dl.current?.let { it.title.ifEmpty { it.url } }
        if (currentName != null) {
            Text(currentName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        if (dl.current != null && p.indeterminate) {
            FlatProgress(null)
        } else {
            FlatProgress(animated)
        }
        Row(Modifier.fillMaxWidth()) {
            StatTile(stringResource(R.string.stat_progress), if (dl.current == null && !dl.ok) "—" else "%.1f%%".format(p.percent), Modifier.weight(1f))
            StatTile(stringResource(R.string.stat_speed), formatSpeed(p.speed), Modifier.weight(1f))
            StatTile(stringResource(R.string.stat_eta), formatEta(p.eta), Modifier.weight(1f))
            StatTile(stringResource(R.string.stat_size), formatSize(p.size), Modifier.weight(1f))
        }
        val messageText = if (dl.detail.isNotEmpty()) dl.detail else if (dl.messageRes != 0) stringResource(dl.messageRes) else ""
        if (dl.finished && dl.current == null && messageText.isNotEmpty()) {
            Text(messageText, color = if (dl.ok) cs.primary else cs.error, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleLog) { Text(if (showLog) stringResource(R.string.log_hide) else stringResource(R.string.log_show)) }
            Box(Modifier.weight(1f))
            if (dl.current != null) {
                OutlinedButton(onClick = { c.downloads.cancelCurrent() }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.cancel)) }
            } else if (dl.ok && dl.lastFile != null) {
                FilledTonalButton(
                    onClick = {
                        try {
                            context.startActivity(FileStore.openIntent(context, dl.lastFile))
                        } catch (e: Exception) {
                            // нет приложения для этого типа файла
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                ) { Text(stringResource(R.string.open)) }
            }
        }
        AnimatedVisibility(visible = showLog) {
            Surface(shape = MaterialTheme.shapes.small, color = cs.surfaceContainerHighest) {
                Column(Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
                    dl.log.takeLast(60).forEach {
                        Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
