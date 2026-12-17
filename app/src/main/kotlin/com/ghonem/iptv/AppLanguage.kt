package com.ghonem.iptv

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import com.ghonem.iptv.data.Store
import java.util.Locale

/**
 * The language switch. There is no appcompat here, so the stored choice is applied by
 * wrapping the activity's base context: Arabic or English, for the whole app, no restart of
 * the process. Switching calls `recreate()` on the activity, which re-runs this.
 */
object AppLanguage {

    fun wrap(base: Context): Context {
        val tag = Store(base).language()
        val locale = if (tag == "en") Locale("en") else Locale("ar", "EG")
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
