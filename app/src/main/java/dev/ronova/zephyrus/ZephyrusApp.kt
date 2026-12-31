/*
 * Copyright (c) 2026 Ronova
 * ZephyrusApp.kt is part of Zephyrus.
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

package dev.ronova.zephyrus

import android.app.Application
import android.content.Context
import dev.ronova.zephyrus.data.Database
import dev.ronova.zephyrus.data.SessionStore
import dev.ronova.zephyrus.data.SettingsStore
import dev.ronova.zephyrus.engine.DownloadCenter
import dev.ronova.zephyrus.engine.Engine
import dev.ronova.zephyrus.engine.Notifications
import dev.ronova.zephyrus.engine.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** Сведения о приложении. Ссылку на репозиторий при желании поменяйте здесь. */
object AppInfo {
    const val AUTHOR = "Ronova"
    const val GITHUB_URL = "https://github.com/RonovaMain/Zephyrus-android"
    const val BOOSTY_URL = "https://boosty.to/ronovamain/donate"
    const val LICENSE = "GPL-3.0"
}

/** Все сервисы приложения в одном месте. Живёт, пока жив процесс. */
class AppContainer(val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsStore(app)
    val db = Database(app)
    val sessions = SessionStore(app, db)
    val engine = Engine(app, scope, settings)
    val downloads = DownloadCenter(app, scope, settings, engine, sessions, db)

    /** Ссылка, пришедшая через «Поделиться». */
    val sharedUrl = MutableStateFlow<String?>(null)

    fun start() {
        Notifications.ensureChannels(app)
        db.refresh()
        // во время загрузки yt-dlp обновлять нельзя
        engine.isBusy = { !downloads.state.value.idle }
        engine.start()
        // фоновая проверка обновлений примерно раз в 2 дня
        UpdateScheduler.sync(app, settings.state.value.autoUpdate)
    }
}

class ZephyrusApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        // Android 10–12: применяем язык, выбранный в настройках приложения
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}

val Context.container: AppContainer
    get() = (applicationContext as ZephyrusApp).container
