/*
 * Copyright (c) 2026 Ronova
 * YtDlpArgs.kt is part of Zephyrus.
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

import android.content.Context
import androidx.annotation.StringRes
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.data.Settings
import org.json.JSONArray
import org.json.JSONObject

/** Одна опция командной строки yt-dlp: флаг и (необязательно) значение. */
data class Opt(val flag: String, val value: String? = null)

data class FormatOption(val id: String, val label: String, val height: Int = 0, val muxed: Boolean = false)

data class InfoSummary(
    val title: String,
    val uploader: String,
    val durationSec: Long?,
    val thumbnail: String,
    val isPlaylist: Boolean,
    val count: Int,
    val videos: List<FormatOption>,
    val audios: List<FormatOption>,
    /** Доступные разрешения для каждого контейнера (mp4/mkv/webm), по убыванию. */
    val qualities: Map<String, List<QualityInfo>> = emptyMap(),
    val aacBytes: Long? = null,
    val opusBytes: Long? = null,
)

/** res — меньшая сторона кадра (как в yt-dlp), bytes — примерный вес видео вместе со звуком. */
data class QualityInfo(val res: Int, val fps: Int, val bytes: Long?)

data class ProgressUi(
    val percent: Float = 0f,
    val indeterminate: Boolean = true,
    val speed: Double? = null,
    val eta: Double? = null,
    val size: Double? = null,
    @StringRes val statusRes: Int = R.string.status_preparing,
    val item: Int = 1,
    val itemCount: Int = 1,
)

/** Разбор вывода yt-dlp регулярными выражениями и расчёт общего прогресса 0..100. */
class ProgressParser(private val mode: String) {
    private var percent = 0f
    private var indeterminate = true
    private var speed: Double? = null
    private var eta: Double? = null
    private var size: Double? = null
    private var statusRes = R.string.status_preparing
    private var item = 1
    private var itemCount = 1
    private var streamsDone = 0
    private var expectedStreams: Int? = null
    var lastError: String = ""
        private set

    fun snapshot() = ProgressUi(percent, indeterminate, speed, eta, size, statusRes, item, itemCount)

    /** Возвращает true, если строку стоит показать в журнале. */
    fun feed(raw: String): Boolean {
        val line = raw.trim()
        if (line.isEmpty()) return false

        PROG_RE.find(line)?.let {
            onProgress(it.groupValues)
            return false
        }
        PP_RE.find(line)?.let { m ->
            val name = PP_NAMES[m.groupValues[1]]
            if (name != null) {
                indeterminate = true
                statusRes = name
                speed = null
                eta = null
            }
            return true
        }
        ITEM_RE.find(line)?.let {
            item = it.groupValues[1].toInt()
            itemCount = maxOf(1, it.groupValues[2].toInt())
            streamsDone = 0
            expectedStreams = null
            indeterminate = false
            percent = overall(0.0)
        }
        ERROR_RE.find(line)?.let { lastError = it.groupValues[1] }
        if (line.contains("has already been downloaded")) statusRes = R.string.status_already
        return true
    }

    private fun onProgress(g: List<String>) {
        indeterminate = false
        val done = g[1].toDoubleOrNull() ?: 0.0
        val total = g[2].toDoubleOrNull() ?: g[3].toDoubleOrNull()
        val fi = g[6].toDoubleOrNull()
        val fc = g[7].toDoubleOrNull()
        var frac: Double? = when {
            total != null && total > 0 -> minOf(1.0, done / total)
            fc != null && fc > 0 -> minOf(1.0, (fi ?: 0.0) / fc)
            else -> null
        }
        size = (if (total != null && total > 0) total else if (done > 0) done else null)
        speed = g[4].toDoubleOrNull()
        eta = g[5].toDoubleOrNull()

        val hasV = hasCodec(g[9])
        val hasA = hasCodec(g[10])
        if (expectedStreams == null) expectedStreams = if (mode == "audio" || (hasV && hasA)) 1 else 2
        statusRes = when {
            mode == "audio" || (hasA && !hasV) -> R.string.status_downloading_audio
            hasV && !hasA -> R.string.status_downloading_video
            else -> R.string.status_downloading
        }
        val finished = g[8] == "finished"
        if (finished) frac = 1.0
        if (frac == null) {
            indeterminate = true
        } else {
            percent = overall(frac)
        }
        if (finished) streamsDone += 1
    }

    private fun overall(streamFrac: Double): Float {
        val expected = expectedStreams ?: if (mode == "audio") 1 else 2
        val itemFrac = (minOf(streamsDone, expected - 1) + streamFrac) / expected
        // последние ~2% оставляем на постобработку
        val value = ((item - 1) + itemFrac) / itemCount * 100.0
        return value.coerceIn(0.0, 98.0).toFloat()
    }

    private fun hasCodec(c: String) = c.isNotEmpty() && c != "none" && c != "NA"

    companion object {
        private val PROG_RE = Regex(
            """^ZPROG\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)\|([^|]*)"""
        )
        private val PP_RE = Regex("""^\[(\w+)]""")
        private val ITEM_RE = Regex("""Downloading (?:item|video) (\d+) of (\d+)""")
        private val ERROR_RE = Regex("""^ERROR: (.+)$""")

        private val PP_NAMES = mapOf(
            "Merger" to R.string.pp_merge,
            "ExtractAudio" to R.string.pp_extract_audio,
            "VideoConvertor" to R.string.pp_convert_video,
            "VideoRemuxer" to R.string.pp_remux,
            "EmbedThumbnail" to R.string.pp_embed_thumb,
            "ThumbnailsConvertor" to R.string.pp_thumb_prepare,
            "Metadata" to R.string.pp_metadata,
            "FFmpegMetadata" to R.string.pp_metadata,
            "EmbedSubtitle" to R.string.pp_embed_subs,
            "ModifyChapters" to R.string.pp_sponsorblock,
            "MoveFiles" to R.string.pp_finalize,
        )
    }
}

object YtDlpArgs {
    const val DEFAULT_TEMPLATE = "%(title).150B [%(id)s].%(ext)s"

    private const val PROGRESS_TEMPLATE =
        "download:ZPROG|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|%(progress.total_bytes_estimate)s" +
            "|%(progress.speed)s|%(progress.eta)s|%(progress.fragment_index)s|%(progress.fragment_count)s" +
            "|%(progress.status)s|%(info.vcodec)s|%(info.acodec)s"

    /** Значения качества; подписи к ним строит интерфейс (см. QualityOptions.kt), чтобы они переводились. */
    val VIDEO_QUALITY_VALUES = listOf("best", "2160", "1440", "1080", "720", "480", "360")
    val AUDIO_QUALITY_VALUES = listOf("0", "320", "256", "192", "128")
    val VIDEO_CONTAINERS = listOf("mp4", "mkv", "webm")
    val AUDIO_FORMATS = listOf("mp3", "m4a", "opus", "flac", "wav")

    /** Подпись формата для истории (сохраняется в базе на языке, выбранном в момент загрузки). */
    fun qualityLabel(context: Context, mode: String, quality: String, container: String, audioFormat: String): String {
        if (quality.startsWith("fmt:")) {
            return (if (mode == "audio") audioFormat else container).uppercase() + " · " +
                context.getString(R.string.quality_manual_short)
        }
        if (mode == "audio") {
            val q = if (quality == "0") context.getString(R.string.quality_best_short)
            else context.getString(R.string.kbps_fmt, quality)
            return audioFormat.uppercase() + " · " + q
        }
        val q = if (quality == "best") context.getString(R.string.quality_best_short) else quality + "p"
        return container.uppercase() + " · " + q
    }

    fun downloadOptions(job: DlJob, s: Settings, outDir: String, cookieFile: String?): List<Opt> {
        val o = ArrayList<Opt>()
        fun add(flag: String, value: String? = null) { o.add(Opt(flag, value)) }

        add("--ignore-config"); add("--newline"); add("--no-mtime"); add("--no-cache-dir")
        add("--windows-filenames")
        add("--progress-template", PROGRESS_TEMPLATE)
        add("--retries", "10"); add("--fragment-retries", "10"); add("--socket-timeout", "30")
        add("-P", outDir)

        if (job.playlist) {
            add("--yes-playlist")
            add("-o", "%(playlist_title|Playlist)s/%(playlist_index)03d - %(title).150B.%(ext)s")
        } else {
            add("--no-playlist")
            add("-o", s.filenameTemplate.ifBlank { DEFAULT_TEMPLATE })
        }

        val manual = if (job.quality.startsWith("fmt:")) job.quality.substring(4) else ""
        if (job.mode == "audio") {
            add("-f", if (manual.isNotEmpty()) "$manual/ba/b" else "ba/b")
            add("-x")
            add("--audio-format", s.audioFormat)
            if (manual.isEmpty() && s.audioFormat in listOf("mp3", "m4a", "opus")) {
                add("--audio-quality", if (job.quality == "0") "0" else "${job.quality}K")
            }
            if (s.embedThumbnail && s.audioFormat != "wav") {
                add("--embed-thumbnail"); add("--convert-thumbnails", "jpg")
            }
        } else {
            val merge = if (s.videoContainer == "mkv") "mkv" else "${s.videoContainer}/mkv"
            if (manual.isNotEmpty()) {
                // видео и звук выбраны вручную: yt-dlp скачает их отдельно, FFmpeg склеит
                add("-f", "$manual/bv*+ba/b")
            } else {
                val cap = if (job.quality == "best") "res" else "res:${job.quality}"
                val codecs = when (s.videoContainer) {
                    "mp4" -> ",vcodec:h264,acodec:m4a"
                    "webm" -> ",vcodec:vp9,acodec:opus"
                    else -> ""
                }
                add("-f", "bv*+ba/b")
                add("-S", cap + codecs)
            }
            add("--merge-output-format", merge)
            if (s.embedThumbnail && s.videoContainer != "webm") {
                add("--embed-thumbnail"); add("--convert-thumbnails", "jpg")
            }
            if (s.embedSubs) {
                add("--embed-subs"); add("--sub-langs", s.subsLangs.ifBlank { "ru,en" })
            }
            add("--embed-chapters")
        }

        if (s.embedMetadata) add("--embed-metadata")
        if (s.sponsorblock) add("--sponsorblock-remove", "sponsor,selfpromo,interaction")
        if (s.rateLimit.isNotBlank()) add("-r", s.rateLimit.trim())
        if (s.fragments > 1) add("-N", s.fragments.toString())
        if (s.proxy.isNotBlank()) add("--proxy", s.proxy.trim())
        if (cookieFile != null) add("--cookies", cookieFile)
        return o
    }

    fun infoOptions(playlist: Boolean, cookieFile: String?, proxy: String): List<Opt> {
        val o = ArrayList<Opt>()
        o.add(Opt("--ignore-config")); o.add(Opt("-J")); o.add(Opt("--no-warnings")); o.add(Opt("--no-cache-dir"))
        o.add(Opt("--socket-timeout", "20"))
        o.add(Opt(if (playlist) "--flat-playlist" else "--no-playlist"))
        if (proxy.isNotBlank()) o.add(Opt("--proxy", proxy.trim()))
        if (cookieFile != null) o.add(Opt("--cookies", cookieFile))
        return o
    }

    /** (спецификация формата для yt-dlp, подпись для истории) при ручном выборе. */
    fun manualSpec(
        context: Context, audioMode: Boolean, container: String, video: FormatOption?, audio: FormatOption?,
        audioPickShown: Boolean,
    ): Pair<String, String> {
        val audioId = audio?.id.orEmpty()
        val audioText = if (audioId.isNotEmpty() && audio != null) audio.label.substringBefore(" · ")
        else context.getString(R.string.audio_auto_short)
        if (audioMode) return Pair(audioId.ifEmpty { "ba" }, audioText)
        if (video == null) return Pair("bv*+ba/b", container.uppercase())
        val cont = container.uppercase()
        val vText = video.label.substringBefore(" · ")
        return when {
            video.muxed -> Pair(video.id, "$cont · $vText")
            audioPickShown && audioId.isNotEmpty() -> Pair("${video.id}+$audioId", "$cont · $vText + $audioText")
            else -> Pair("${video.id}+ba/${video.id}", "$cont · $vText + ${context.getString(R.string.audio_auto_short)}")
        }
    }

    // ------------------------------------------------------------------ информация о ссылке
    fun parseInfo(json: String): InfoSummary {
        val start = json.indexOf('{')
        require(start >= 0) { "Empty response from yt-dlp" }
        val d = JSONObject(json.substring(start))
        val entries = d.optJSONArray("entries")
        val isPlaylist = d.str("_type") == "playlist"

        var thumb = d.str("thumbnail").orEmpty()
        val thumbs = d.optJSONArray("thumbnails")
        if (thumbs != null) {
            for (i in thumbs.length() - 1 downTo 0) {
                val url = thumbs.optJSONObject(i)?.str("url").orEmpty()
                if (url.contains(".jpg")) { thumb = url; break }
            }
        }
        if (isPlaylist && thumb.isEmpty() && entries != null && entries.length() > 0) {
            val first = entries.optJSONObject(0)
            thumb = first?.str("thumbnail").orEmpty()
        }
        val (videos, audios) = if (isPlaylist) Pair(emptyList<FormatOption>(), emptyList<FormatOption>()) else summarizeFormats(d.optJSONArray("formats"), d.num("duration"))
        val formats = if (isPlaylist) null else d.optJSONArray("formats")
        val list = (0 until (formats?.length() ?: 0)).mapNotNull { formats?.optJSONObject(it) }
            .filter { it.str("protocol") != "mhtml" && it.str("format_note") != "storyboard" }
        val dur = d.num("duration")
        val aac = bestAudio(list, "mp4a")
        val opus = bestAudio(list, "opus")
        return InfoSummary(
            qualities = VIDEO_CONTAINERS.associateWith { qualities(list, it, dur, aac, opus) },
            aacBytes = aac?.takeIf { it.str("acodec").orEmpty().startsWith("mp4a") }?.let { bytes(it, dur) },
            opusBytes = opus?.takeIf { it.str("acodec") == "opus" }?.let { bytes(it, dur) },
            title = d.str("title") ?: d.str("id") ?: "",      // пустое название интерфейс заменит на «Без названия»
            uploader = d.str("uploader") ?: d.str("channel") ?: "",
            durationSec = d.num("duration")?.toLong(),
            thumbnail = thumb,
            isPlaylist = isPlaylist,
            count = d.num("playlist_count")?.toInt() ?: entries?.length() ?: 0,
            videos = videos,
            audios = audios,
        )
    }

    private class VideoCand(val opt: FormatOption, val fps: Int, val tbr: Double)
    private class AudioCand(val opt: FormatOption, val abr: Double)

    private fun hasCodec(c: String?) = !c.isNullOrEmpty() && c != "none" && c != "NA"

    private fun codecName(code: String?): String {
        val c = (code ?: "").lowercase()
        val table = listOf(
            "avc" to "H.264", "h264" to "H.264", "vp09" to "VP9", "vp9" to "VP9", "av01" to "AV1",
            "hev" to "HEVC", "hvc" to "HEVC", "h265" to "HEVC", "vp8" to "VP8", "mp4a" to "AAC",
            "opus" to "Opus", "vorbis" to "Vorbis", "ac-3" to "AC3", "ec-3" to "E-AC3", "flac" to "FLAC", "mp3" to "MP3",
        )
        for ((prefix, name) in table) if (c.startsWith(prefix)) return name
        return if (c.isNotEmpty() && c != "none") c.substringBefore('.').uppercase() else ""
    }

    private fun bytes(f: JSONObject, duration: Double?): Long? {
        val exact = f.num("filesize") ?: f.num("filesize_approx")
        if (exact != null && exact > 0) return exact.toLong()
        val tbr = f.num("tbr") ?: return null   // кбит/с
        return if (duration != null && tbr > 0) (tbr * 125 * duration).toLong() else null
    }

    fun sizeText(n: Long?): String {
        if (n == null || n <= 0) return ""
        val mb = n / 1024.0 / 1024.0
        return when {
            mb >= 1024 -> "~%.1f GB".format(mb / 1024.0)
            mb >= 10 -> "~%.0f MB".format(mb)
            else -> "~%.1f MB".format(mb)
        }
    }

    private fun bestAudio(list: List<JSONObject>, preferred: String): JSONObject? =
        list.filter { hasCodec(it.str("acodec")) && !hasCodec(it.str("vcodec")) }.maxWithOrNull(
            compareBy<JSONObject> { it.str("acodec").orEmpty().startsWith(preferred) }
                .thenBy { it.num("abr") ?: it.num("tbr") ?: 0.0 }
        )

    /** Повторяет сортировку `-S res,vcodec` из [downloadOptions], чтобы вес совпадал с тем, что скачается. */
    private fun qualities(list: List<JSONObject>, container: String, duration: Double?, aac: JSONObject?, opus: JSONObject?): List<QualityInfo> {
        fun res(f: JSONObject): Int {
            val h = f.num("height")?.toInt() ?: 0
            val w = f.num("width")?.toInt() ?: 0
            return if (w in 1 until h) w else h
        }
        fun codecRank(f: JSONObject): Int {
            val name = codecName(f.str("vcodec"))
            val wanted = when (container) { "mp4" -> "H.264"; "webm" -> "VP9"; else -> "AV1" }
            return if (name == wanted) 3 else when (name) { "VP9" -> 2; "HEVC" -> 1; else -> 0 }
        }
        val audio = if (container == "mp4") aac else opus
        return list.filter { hasCodec(it.str("vcodec")) && res(it) > 0 }
            .groupBy { res(it) }
            .map { (r, group) ->
                val pick = group.maxWithOrNull(
                    compareBy<JSONObject> { !hasCodec(it.str("acodec")) }
                        .thenBy { codecRank(it) }
                        .thenBy { it.num("fps") ?: 0.0 }
                        .thenBy { it.num("tbr") ?: 0.0 }
                )!!
                var size = bytes(pick, duration)
                if (!hasCodec(pick.str("acodec")) && audio != null) size = size?.let { it + (bytes(audio, duration) ?: 0L) }
                QualityInfo(r, Math.round(pick.num("fps") ?: 0.0).toInt(), size)
            }
            .sortedByDescending { it.res }
    }

    /** Два списка для ручного выбора: видео (отдельно) и звук (отдельно). Если сайт даёт только готовые форматы — они попадают в видео с muxed=true. */
    fun summarizeFormats(formats: JSONArray?, duration: Double? = null): Pair<List<FormatOption>, List<FormatOption>> {
        val videoOnly = LinkedHashMap<String, VideoCand>()
        val muxed = LinkedHashMap<String, VideoCand>()
        val audio = LinkedHashMap<String, AudioCand>()
        val count = formats?.length() ?: 0
        for (i in 0 until count) {
            val f = formats?.optJSONObject(i) ?: continue
            val id = f.str("format_id") ?: continue
            if (f.str("protocol") == "mhtml" || f.str("format_note") == "storyboard") continue
            val vc = f.str("vcodec")
            val ac = f.str("acodec")
            val height = f.num("height")?.toInt() ?: 0
            if (hasCodec(vc) && height > 0) {
                val fps = Math.round(f.num("fps") ?: 0.0).toInt()
                val fpsText = if (fps > 30) fps.toString() else ""
                val tbr = f.num("tbr") ?: f.num("vbr") ?: 0.0
                var label = "${height}p$fpsText · ${codecName(vc)} · ${f.str("ext").orEmpty()}"
                val size = sizeText(bytes(f, duration))
                if (size.isNotEmpty()) label += " · $size"
                val withAudio = hasCodec(ac)
                val cand = VideoCand(FormatOption(id, label, height, withAudio), fps, tbr)
                val target = if (withAudio) muxed else videoOnly
                val key = "$height|$fpsText|${codecName(vc)}|${f.str("ext")}"
                val old = target[key]
                if (old == null || tbr > old.tbr) target[key] = cand
            } else if (hasCodec(ac) && !hasCodec(vc)) {
                val abr = f.num("abr") ?: f.num("tbr") ?: 0.0
                val lang = f.str("language").orEmpty()
                val codec = codecName(ac)
                var label = if (abr > 0) "%.0f kbps · %s · %s".format(abr, codec, f.str("ext").orEmpty())
                else "$codec · ${f.str("ext").orEmpty()}"
                if (lang.isNotEmpty()) label += " · $lang"
                val size = sizeText(bytes(f, duration))
                if (size.isNotEmpty()) label += " · $size"
                val key = "${Math.round(abr / 8)}|$codec|$lang"
                val old = audio[key]
                if (old == null || abr > old.abr) audio[key] = AudioCand(FormatOption(id, label), abr)
            }
        }
        val order = compareByDescending<VideoCand> { it.opt.height }.thenByDescending { it.fps }.thenByDescending { it.tbr }
        var videos = videoOnly.values.sortedWith(order).map { it.opt }
        if (videos.isEmpty()) videos = muxed.values.sortedWith(order).map { it.opt }
        val audios = audio.values.sortedByDescending { it.abr }.take(14).map { it.opt }
        return Pair(videos, audios)
    }

    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key)

    private fun JSONObject.num(key: String): Double? =
        if (isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }
}
