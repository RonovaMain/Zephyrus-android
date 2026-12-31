/*
 * Copyright (c) 2026 Ronova
 * Util.kt is part of Zephyrus.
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

package dev.ronova.zephyrus.engine

import java.text.DateFormat
import java.util.Date

private val URL_RE = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)
private val URL_IN_TEXT_RE = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

fun looksLikeUrl(text: String): Boolean = URL_RE.matches(text.trim())

/** Достаёт первую ссылку из текста (например, из «Поделиться»). */
fun extractUrl(text: String?): String? = text?.let { URL_IN_TEXT_RE.find(it)?.value?.trimEnd('.', ',', ')') }

/** Все ссылки из текста (для вставки списка): по порядку, без повторов. */
fun extractUrls(text: String?): List<String> {
    if (text == null) return emptyList()
    return URL_IN_TEXT_RE.findAll(text)
        .map { it.value.trimEnd('.', ',', ')', ';') }
        .filter { looksLikeUrl(it) }
        .distinct()
        .toList()
}

fun formatSize(bytes: Double?): String {
    if (bytes == null || bytes <= 0) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes
    var i = 0
    while (v >= 1024 && i < units.size - 1) {
        v /= 1024
        i++
    }
    return if (i == 0) "%.0f %s".format(v, units[i]) else "%.1f %s".format(v, units[i])
}

fun formatSpeed(bytesPerSec: Double?): String =
    if (bytesPerSec == null || bytesPerSec <= 0) "—" else formatSize(bytesPerSec) + "/s"

fun formatEta(seconds: Double?): String {
    if (seconds == null || seconds < 0) return "—"
    val s = seconds.toLong()
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

fun formatDuration(seconds: Long?): String = if (seconds == null || seconds <= 0) "" else formatEta(seconds.toDouble())

fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
