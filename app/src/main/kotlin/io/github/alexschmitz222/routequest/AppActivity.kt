// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The app's only screen. After a change of the language call `recreate()`. */
class AppActivity : ComponentActivity() {
    /** The page a notification asked for, until it is open. */
    private var requested by mutableStateOf<Page?>(null)

    override fun attachBaseContext(base: Context) {
        val localized = base.inAppLanguage()
        Locale.setDefault(localized.resources.configuration.locales[0])
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requested = pageOf(intent)
        setContent {
            val settings = app.settings
            // The clock and the other symbols of the system follow the theme of the app, not the one of the system.
            val dark = isDark(settings.theme)
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            RouteQuestTheme(settings.theme, settings.dynamicColors) { MainScreen(requested) { requested = null } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested = pageOf(intent)
    }

    override fun onStart() {
        super.onStart()
        app.visible = true
    }

    override fun onStop() {
        app.visible = false
        super.onStop()
    }

    // The activity is exported: anything but the name of a page is ignored.
    private fun pageOf(intent: Intent): Page? =
        intent.getStringExtra(EXTRA_PAGE)?.let { name -> Page.entries.firstOrNull { it.name == name } }

    companion object {
        const val EXTRA_PAGE = "page"
    }
}
