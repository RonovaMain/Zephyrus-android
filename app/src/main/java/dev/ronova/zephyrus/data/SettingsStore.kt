/*
 * Copyright (c) 2026 Ronova
 * SettingsStore.kt is part of Zephyrus.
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

package dev.ronova.zephyrus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

data class Settings(
    val theme: String = "default",             // ключ палитры (см. ui/theme/Theme.kt) или "system" — Material You
    val formatMode: String = "video",          // video | audio
    val videoQuality: String = "best",
    val audioQuality: String = "192",
    val videoContainer: String = "mp4",
    val audioFormat: String = "mp3",
    val embedThumbnail: Boolean = true,
    val embedMetadata: Boolean = true,
    val embedSubs: Boolean = false,
    val subsLangs: String = "ru,en",
    val sponsorblock: Boolean = false,
    val playlist: Boolean = false,
    val filenameTemplate: String = "%(title).150B [%(id)s].%(ext)s",
    val rateLimit: String = "",
    val fragments: Int = 4,
    val proxy: String = "",
    val wifiOnly: Boolean = false,             // загрузки ждут Wi-Fi и не используют мобильный интернет
    val notifications: Boolean = true,
    val autoUpdate: Boolean = true,            // автообновление yt-dlp: при первом запуске и ~раз в 2 дня
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val state = MutableStateFlow(load())

    fun update(block: Settings.() -> Settings) {
        val next = state.value.block()
        state.value = next
        save(next)
    }

    fun reset() {
        prefs.edit().clear().apply()
        state.value = Settings()
    }

    private fun load(): Settings {
        val d = Settings()
        fun s(key: String, def: String) = prefs.getString(key, def) ?: def
        return Settings(
            theme = s("theme", d.theme),
            formatMode = s("formatMode", d.formatMode),
            videoQuality = s("videoQuality", d.videoQuality),
            audioQuality = s("audioQuality", d.audioQuality),
            videoContainer = s("videoContainer", d.videoContainer),
            audioFormat = s("audioFormat", d.audioFormat),
            embedThumbnail = prefs.getBoolean("embedThumbnail", d.embedThumbnail),
            embedMetadata = prefs.getBoolean("embedMetadata", d.embedMetadata),
            embedSubs = prefs.getBoolean("embedSubs", d.embedSubs),
            subsLangs = s("subsLangs", d.subsLangs),
            sponsorblock = prefs.getBoolean("sponsorblock", d.sponsorblock),
            playlist = prefs.getBoolean("playlist", d.playlist),
            filenameTemplate = s("filenameTemplate", d.filenameTemplate),
            rateLimit = s("rateLimit", d.rateLimit),
            fragments = prefs.getInt("fragments", d.fragments),
            proxy = s("proxy", d.proxy),
            wifiOnly = prefs.getBoolean("wifiOnly", d.wifiOnly),
            notifications = prefs.getBoolean("notifications", d.notifications),
            autoUpdate = prefs.getBoolean("autoUpdate", d.autoUpdate),
        )
    }

    private fun save(s: Settings) {
        prefs.edit()
            .putString("theme", s.theme)
            .putString("formatMode", s.formatMode)
            .putString("videoQuality", s.videoQuality)
            .putString("audioQuality", s.audioQuality)
            .putString("videoContainer", s.videoContainer)
            .putString("audioFormat", s.audioFormat)
            .putBoolean("embedThumbnail", s.embedThumbnail)
            .putBoolean("embedMetadata", s.embedMetadata)
            .putBoolean("embedSubs", s.embedSubs)
            .putString("subsLangs", s.subsLangs)
            .putBoolean("sponsorblock", s.sponsorblock)
            .putBoolean("playlist", s.playlist)
            .putString("filenameTemplate", s.filenameTemplate)
            .putString("rateLimit", s.rateLimit)
            .putInt("fragments", s.fragments)
            .putString("proxy", s.proxy)
            .putBoolean("wifiOnly", s.wifiOnly)
            .putBoolean("notifications", s.notifications)
            .putBoolean("autoUpdate", s.autoUpdate)
            .apply()
    }
}
