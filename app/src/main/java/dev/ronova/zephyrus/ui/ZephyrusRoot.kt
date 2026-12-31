/*
 * Copyright (c) 2026 Ronova
 * ZephyrusRoot.kt is part of Zephyrus.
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

package dev.ronova.zephyrus.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.container
import dev.ronova.zephyrus.ui.components.ZIcons
import dev.ronova.zephyrus.ui.download.DownloadScreen
import dev.ronova.zephyrus.ui.history.HistoryScreen
import dev.ronova.zephyrus.ui.sessions.SessionsScreen
import dev.ronova.zephyrus.ui.settings.SettingsScreen

private data class Tab(val title: String, val icon: ImageVector)

@Composable
fun ZephyrusRoot() {
    val c = LocalContext.current.container
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val shared by c.sharedUrl.collectAsStateWithLifecycle()
    // ссылка из «Поделиться» всегда открывает вкладку «Загрузка»
    LaunchedEffect(shared) { if (shared != null) tab = 0 }

    // порядок по частоте использования: загрузка и история — каждый день, сессии — редко
    val tabs = listOf(
        Tab(stringResource(R.string.nav_download), ZIcons.Download),
        Tab(stringResource(R.string.nav_history), ZIcons.History),
        Tab(stringResource(R.string.nav_sessions), ZIcons.Key),
        Tab(stringResource(R.string.nav_settings), Icons.Filled.Settings),
    )
    val cs = MaterialTheme.colorScheme

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = cs.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                HorizontalDivider(color = cs.outlineVariant)
                NavigationBar(containerColor = cs.background, tonalElevation = 0.dp) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = t.title) },
                            label = { Text(t.title) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = cs.primary,
                                selectedTextColor = cs.primary,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = cs.onSurfaceVariant,
                                unselectedTextColor = cs.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Crossfade(targetState = tab, label = "tabs") { current ->
                when (current) {
                    0 -> DownloadScreen()
                    1 -> HistoryScreen(onGoDownload = { tab = 0 })
                    2 -> SessionsScreen()
                    else -> SettingsScreen()
                }
            }
        }
    }
}
