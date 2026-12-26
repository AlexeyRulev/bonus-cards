package ru.alexeyrulev.bonuscards.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Светлые или тёмные значки системных панелей в зависимости от открытого экрана. */
@Composable
fun SetSystemBars(lightIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = lightIcons
            controller.isAppearanceLightNavigationBars = lightIcons
        }
    }
}

/** Не даём экрану погаснуть, пока открыт штрихкод или сканер. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

/**
 * Разрешает поворот экрана, пока открыт полноэкранный просмотр карты (удобно поднести
 * штрихкод к сканеру под любым углом). При закрытии возвращает портретную ориентацию.
 */
@Composable
fun AllowScreenRotation() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = view.context.findActivity()
        try {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        } catch (_: Exception) {
            // Прошивка не дала сменить ориентацию — остаёмся в портрете.
        }
        onDispose {
            try {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } catch (_: Exception) {
                // Активность уже закрыта.
            }
        }
    }
}

/**
 * На время показа карты поднимает яркость окна до максимума и возвращает прежнюю
 * при закрытии — сканеру проще прочитать штрихкод. Системная яркость не меняется,
 * поэтому разрешение WRITE_SETTINGS не нужно.
 */
@Composable
fun KeepScreenBright() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val previousBrightness = window?.attributes?.screenBrightness
        if (window != null) {
            val attrs = window.attributes
            attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            window.attributes = attrs
        }
        onDispose {
            if (window != null && previousBrightness != null) {
                val attrs = window.attributes
                attrs.screenBrightness = previousBrightness
                window.attributes = attrs
            }
        }
    }
}
