// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import io.github.alexschmitz222.routequest.core.AppLanguages
import java.util.Locale

/** The locale of everything the app shows (see [AppLanguages.locale]); asks the system itself, not a context the app may have changed. */
fun appLocale(chosen: String?): Locale {
    val system = Resources.getSystem().configuration.locales
    return AppLanguages.locale(chosen, List(system.size()) { system[it] })
}

/** This context with the texts, dates and numbers of the app language. Services and notifications need it too. */
fun Context.inAppLanguage(): Context {
    val locale = appLocale(app.settings.language)
    if (resources.configuration.locales[0] == locale) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
}
