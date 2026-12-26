// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import java.util.Locale

/** The app's only screen. After a change of the language call `recreate()`. */
class AppActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        val localized = base.inAppLanguage()
        Locale.setDefault(localized.resources.configuration.locales[0])
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings = app.settings
            // The clock and the other symbols of the system follow the theme of the app, not the one of the system.
            val dark = isDark(settings.theme)
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            RouteQuestTheme(settings.theme, settings.dynamicColors) { MainScreen() }
        }
    }
}
