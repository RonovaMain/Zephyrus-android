/*
 * Copyright (c) 2026 Ronova
 * Theme.kt is part of Zephyrus.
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

package dev.ronova.zephyrus.ui.theme

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.ronova.zephyrus.R
import dev.ronova.zephyrus.data.Settings

/**
 * Палитра — это цельная тема: фон, текст и один акцентный цвет. Никаких градиентов:
 * все поверхности получаются плоским смешением фона с текстом, поэтому интерфейс остаётся строгим.
 */
class Palette(
    val key: String,
    @StringRes val nameRes: Int,
    val dark: Boolean,
    val bg: Long,
    val text: Long,
    val accent: Long,
    val onAccent: Long,
)

/** Ключ «палитры» Material You (цвета из обоев, Android 12+). */
const val THEME_SYSTEM = "system"

const val DEFAULT_THEME = "default"

/** Первая палитра — по умолчанию: тёмный пепельный фон и коралловый акцент. */
val Palettes: List<Palette> = listOf(
    Palette("default", R.string.palette_default, true, 0xFF2B2D31, 0xFFDBDEE1, 0xFFF0675B, 0xFF1E1F22),
    Palette("cream", R.string.palette_cream, false, 0xFFFAF3DD, 0xFF2B2722, 0xFFC94A33, 0xFFFFFFFF),
    Palette("sky", R.string.palette_sky, true, 0xFF24282E, 0xFFDDE3EA, 0xFF5BA7F0, 0xFF0F1A26),
    Palette("mint", R.string.palette_mint, true, 0xFF232A28, 0xFFDCE6E2, 0xFF4DBF93, 0xFF0D1F18),
    Palette("violet", R.string.palette_violet, true, 0xFF28262E, 0xFFE2DFEA, 0xFFA58CF3, 0xFF1A1428),
    Palette("amber", R.string.palette_amber, true, 0xFF2B2923, 0xFFE8E3D6, 0xFFE6AE45, 0xFF251C08),
    Palette("graphite", R.string.palette_graphite, true, 0xFF1A1A1C, 0xFFE4E4E6, 0xFFE4E4E6, 0xFF1A1A1C),
    Palette("snow", R.string.palette_snow, false, 0xFFF3F4F6, 0xFF1E2024, 0xFF2E3440, 0xFFFFFFFF),
)

fun paletteOf(key: String): Palette = Palettes.firstOrNull { it.key == key } ?: Palettes.first()

/** Собирает схему Material 3 из трёх цветов палитры. Всё остальное — плоские оттенки фона. */
fun schemeOf(p: Palette): ColorScheme {
    val bg = Color(p.bg)
    val text = Color(p.text)
    val accent = Color(p.accent)
    val onAccent = Color(p.onAccent)
    val white = Color.White
    val black = Color.Black
    val dark = p.dark

    val onVariant = lerp(bg, text, 0.72f)
    val outline = lerp(bg, text, 0.42f)
    val outlineVariant = lerp(bg, text, 0.16f)
    val surfaceVariant = lerp(bg, text, 0.10f)

    val lowest = if (dark) lerp(bg, black, 0.25f) else white
    val low = if (dark) lerp(bg, white, 0.035f) else lerp(bg, white, 0.55f)
    val mid = if (dark) lerp(bg, white, 0.06f) else lerp(bg, black, 0.035f)
    val high = if (dark) lerp(bg, white, 0.09f) else lerp(bg, black, 0.06f)
    val highest = if (dark) lerp(bg, white, 0.12f) else lerp(bg, black, 0.09f)

    val primaryContainer = lerp(bg, accent, if (dark) 0.24f else 0.20f)
    val onPrimaryContainer = if (dark) lerp(accent, white, 0.30f) else lerp(accent, black, 0.35f)
    val secondaryContainer = lerp(bg, accent, 0.16f)

    val error = if (dark) Color(0xFFFF7B72) else Color(0xFFB3261E)
    val onError = if (dark) Color(0xFF2B0000) else white
    val errorContainer = lerp(bg, error, 0.22f)

    return if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
            secondary = accent, onSecondary = onAccent,
            secondaryContainer = secondaryContainer, onSecondaryContainer = text,
            tertiary = accent, onTertiary = onAccent,
            tertiaryContainer = primaryContainer, onTertiaryContainer = onPrimaryContainer,
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = surfaceVariant, onSurfaceVariant = onVariant,
            surfaceTint = Color.Transparent,
            inverseSurface = text, inverseOnSurface = bg, inversePrimary = accent,
            error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = text,
            outline = outline, outlineVariant = outlineVariant,
            surfaceContainerLowest = lowest, surfaceContainerLow = low, surfaceContainer = mid,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
            secondary = accent, onSecondary = onAccent,
            secondaryContainer = secondaryContainer, onSecondaryContainer = text,
            tertiary = accent, onTertiary = onAccent,
            tertiaryContainer = primaryContainer, onTertiaryContainer = onPrimaryContainer,
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = surfaceVariant, onSurfaceVariant = onVariant,
            surfaceTint = Color.Transparent,
            inverseSurface = text, inverseOnSurface = bg, inversePrimary = accent,
            error = error, onError = onError, errorContainer = errorContainer, onErrorContainer = text,
            outline = outline, outlineVariant = outlineVariant,
            surfaceContainerLowest = lowest, surfaceContainerLow = low, surfaceContainer = mid,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
        )
    }
}

/** Строгие небольшие скругления: карточки 12 dp, кнопки и поля 8 dp, метки 4 dp. */
private val ZephyrusShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun ZephyrusTheme(settings: Settings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark: Boolean
    val scheme: ColorScheme
    if (settings.theme == THEME_SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // «Material You»: цвета берутся из обоев, светлая или тёмная — как в системе
        dark = systemDark
        scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val palette = paletteOf(settings.theme)
        dark = palette.dark
        scheme = schemeOf(palette)
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, shapes = ZephyrusShapes, content = content)
}
