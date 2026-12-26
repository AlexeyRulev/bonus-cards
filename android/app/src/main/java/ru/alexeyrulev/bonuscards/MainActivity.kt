package ru.alexeyrulev.bonuscards

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import ru.alexeyrulev.bonuscards.core.resolveDarkTheme
import ru.alexeyrulev.bonuscards.ui.BonusCardsApp
import ru.alexeyrulev.bonuscards.ui.BonusCardsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CardsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleShareIntent(intent)
        setContent {
            val darkTheme = resolveDarkTheme(viewModel.themeMode, isSystemInDarkTheme())
            BonusCardsTheme(darkTheme = darkTheme) {
                BonusCardsApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /** Приём резервной копии JSON, присланной через системное меню «Поделиться». */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val text = extractSharedText(this, intent) ?: return
        viewModel.importShared(text)
        // Не обрабатываем одно и то же вложение повторно после пересоздания активности.
        intent.action = null
        intent.removeExtra(Intent.EXTRA_TEXT)
        intent.removeExtra(Intent.EXTRA_STREAM)
    }
}
