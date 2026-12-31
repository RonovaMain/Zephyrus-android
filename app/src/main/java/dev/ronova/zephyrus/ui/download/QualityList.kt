/*
 * Copyright (c) 2026 Ronova
 * QualityList.kt is part of Zephyrus.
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

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.engine.InfoSummary
import dev.ronova.zephyrus.engine.QualityInfo
import dev.ronova.zephyrus.engine.YtDlpArgs

/** Качества, доступные именно у этого видео, с примерным весом. */
@Composable
fun QualityList(
    qualities: List<QualityInfo>,
    selected: String,
    manualLabel: String?,
    manualSelected: Boolean,
    onSelect: (String) -> Unit,
    onManual: () -> Unit,
) {
    val unknown = stringResource(R.string.size_unknown)
    Column {
        Text(stringResource(R.string.quality_available), style = MaterialTheme.typography.titleSmall)
        QualityRow(stringResource(R.string.qmode_best), YtDlpArgs.sizeText(qualities.first().bytes).ifEmpty { unknown }, selected == "best") { onSelect("best") }
        qualities.forEach { q ->
            val name = "${q.res}p" + (if (q.fps > 30) "${q.fps}" else "") + when (q.res) {
                2160 -> " · 4K"; 1440 -> " · 2K"; 1080 -> " · Full HD"; 720 -> " · HD"; else -> ""
            }
            QualityRow(name, YtDlpArgs.sizeText(q.bytes).ifEmpty { unknown }, selected == "${q.res}") { onSelect("${q.res}") }
        }
        if (manualLabel != null) QualityRow(manualLabel, "", manualSelected, onManual)
    }
}

@Composable
private fun QualityRow(name: String, size: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, Modifier.weight(1f).padding(start = 12.dp))
        Text(size, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Примерный вес аудиофайла после извлечения/конвертации. */
fun audioSize(info: InfoSummary?, format: String, quality: String): String {
    val duration = info?.durationSec ?: return ""
    if (info.isPlaylist) return ""
    val source = when (format) { "m4a" -> info.aacBytes; "opus" -> info.opusBytes; else -> null }
    val estimate = when (format) {
        "wav" -> duration * 192_000
        "flac" -> duration * 110_000
        else -> duration * 125 * (quality.toLongOrNull()?.takeIf { it > 0 } ?: if (format == "mp3") 245L else 160L)
    }
    return YtDlpArgs.sizeText(source ?: estimate)
}
