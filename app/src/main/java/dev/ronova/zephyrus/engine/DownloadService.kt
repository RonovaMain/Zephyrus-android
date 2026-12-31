/*
 * Copyright (c) 2026 Ronova
 * DownloadService.kt is part of Zephyrus.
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

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Служба переднего плана: пока идёт загрузка, система не убивает процесс, а в шторке виден прогресс. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false
    private var lastKey = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) container.downloads.cancelCurrent()
        // startForeground нужно вызвать сразу, иначе система остановит службу
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, build(getString(R.string.app_name), appString(R.string.status_preparing), 0, true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (!observing) {
            observing = true
            scope.launch {
                container.downloads.state.collect { st ->
                    if (st.idle) {
                        ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        render(st)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun render(st: DlState) {
        val p = st.progress
        val pct = p.percent.toInt()
        val title = st.current?.let {
            appString(if (it.mode == "audio") R.string.status_downloading_audio else R.string.status_downloading_video)
        } ?: appString(R.string.svc_queued)
        val queued = if (st.queue.isNotEmpty()) " · " + appString(R.string.svc_queue_suffix, st.queue.size) else ""
        val text = buildString {
            append(appString(p.statusRes))
            if (!p.indeterminate) append(" · ").append(pct).append('%')
            if (p.speed != null && p.speed > 0) append(" · ").append(formatSpeed(p.speed))
            append(queued)
        }
        val key = "$title|$text"
        if (key == lastKey) return
        lastKey = key
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, build(title, text, pct, p.indeterminate))
    }

    private fun build(title: String, text: String, percent: Int, indeterminate: Boolean): Notification {
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, Notifications.CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(Notifications.openAppIntent(this))
            .addAction(0, appString(R.string.cancel), cancel)
            .setProgress(100, percent, indeterminate)
            .build()
    }

    /** Строки берём из контекста приложения: он учитывает язык, выбранный в настройках (Android 10–12). */
    private fun appString(@androidx.annotation.StringRes id: Int, vararg args: Any): String =
        applicationContext.getString(id, *args)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 42
        private const val ACTION_CANCEL = "dev.ronova.zephyrus.CANCEL"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
        }
    }
}
